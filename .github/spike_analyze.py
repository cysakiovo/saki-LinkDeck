#!/usr/bin/env python3
"""Chaquopy V1 spike 产物分析（仅用标准库）。

用法:
    python3 spike_analyze.py --apk <apk> --baseline <apk> --build-log <log> --out <md>

所有参数都可缺失：构建失败时只有 --build-log 有效，报告仍会生成。
"""
import argparse
import io
import os
import re
import struct
import sys
import time
import zipfile

PT_LOAD = 1
PAGE_16K = 0x4000


def elf_max_palign(data):
    """返回 ELF 所有 PT_LOAD 段中最大的 p_align；非 ELF 返回 None。"""
    if len(data) < 64 or data[:4] != b"\x7fELF":
        return None
    if data[4] == 2:
        e_phoff = struct.unpack_from("<Q", data, 0x20)[0]
        e_phentsize = struct.unpack_from("<H", data, 0x36)[0]
        e_phnum = struct.unpack_from("<H", data, 0x38)[0]
        align_off, align_fmt = 0x30, "<Q"
    else:
        e_phoff = struct.unpack_from("<I", data, 0x1C)[0]
        e_phentsize = struct.unpack_from("<H", data, 0x2A)[0]
        e_phnum = struct.unpack_from("<H", data, 0x2C)[0]
        align_off, align_fmt = 0x1C, "<I"
    best = 0
    width = struct.calcsize(align_fmt)
    for i in range(e_phnum):
        base = e_phoff + i * e_phentsize
        if base + align_off + width > len(data):
            break
        if struct.unpack_from("<I", data, base)[0] != PT_LOAD:
            continue
        best = max(best, struct.unpack_from(align_fmt, data, base + align_off)[0])
    return best


def walk_so(zf, prefix=""):
    """产出 (展示名, ELF 字节)，包含嵌套 zip / imy 里的 .so。"""
    for info in zf.infolist():
        name = info.filename
        if name.endswith(".so"):
            try:
                yield prefix + name, zf.read(name)
            except Exception:
                continue
        elif name.endswith((".zip", ".imy")):
            try:
                nested = zipfile.ZipFile(io.BytesIO(zf.read(name)))
            except Exception:
                continue
            for sub_name, data in walk_so(nested, prefix=name + "!"):
                yield sub_name, data


def find_member(zf, name_pattern, version_regex=None):
    """返回 (成员路径, 版本号或 None)。会递归进嵌套 zip / imy。"""
    pat = re.compile(name_pattern)
    for info in zf.infolist():
        name = info.filename
        if pat.search(name):
            version = None
            if version_regex:
                try:
                    text = zf.read(name).decode("utf-8", "replace")
                    m = re.search(version_regex, text)
                    if m:
                        version = m.group(1)
                except Exception:
                    pass
            return name, version
        if name.endswith((".zip", ".imy")):
            try:
                nested = zipfile.ZipFile(io.BytesIO(zf.read(name)))
            except Exception:
                continue
            sub, version = find_member(nested, name_pattern, version_regex)
            if sub:
                return name + "!" + sub, version
    return None, None


def dist_info_version(zf, pkg):
    """从 <pkg>-<ver>.dist-info/METADATA 读 Version 字段，返回 (成员路径, 版本)。"""
    pat = re.compile(r"^" + re.escape(pkg) + r"-[^/]+\.dist-info/METADATA$")
    for info in zf.infolist():
        name = info.filename
        if pat.match(name):
            try:
                text = zf.read(name).decode("utf-8", "replace")
                m = re.search(r"^Version:\s*(\S+)", text, re.M)
                return name, (m.group(1) if m else None)
            except Exception:
                return name, None
        if name.endswith((".zip", ".imy")):
            try:
                nested = zipfile.ZipFile(io.BytesIO(zf.read(name)))
            except Exception:
                continue
            sub, version = dist_info_version(nested, pkg)
            if sub:
                return name + "!" + sub, version
    return None, None


def container_summary(zf, top_limit=30, sample_limit=6):
    """列出 APK 内 .imy / assets 下 .zip 容器的成员构成。"""
    rows = []
    for info in zf.infolist():
        name = info.filename
        if not (name.endswith(".imy") or (name.startswith("assets/") and name.endswith(".zip"))):
            continue
        try:
            nested = zipfile.ZipFile(io.BytesIO(zf.read(name)))
        except Exception as exc:
            rows.append({"name": name, "error": str(exc)})
            continue
        names = nested.namelist()
        tops = sorted({n.split("/")[0] for n in names if "/" in n})
        rows.append({
            "name": name,
            "members": len(names),
            "py": sum(1 for n in names if n.endswith(".py")),
            "pyc": sum(1 for n in names if n.endswith(".pyc")),
            "tops": tops[:top_limit],
            "top_total": len(tops),
            "yt_dlp_hits": sum(1 for n in names if "yt_dlp" in n),
            "yt_dlp_samples": [n for n in names if "yt_dlp" in n][:sample_limit],
            "has_probe": any("spike_probe" in n for n in names),
        })
    return rows


def human(n):
    return "%.2f MB" % (n / 1048576.0)


def analyze_apk(path):
    zf = zipfile.ZipFile(path)
    infos = zf.infolist()
    total = os.path.getsize(path)
    abis = sorted({i.filename.split("/")[1] for i in infos
                   if i.filename.startswith("lib/") and i.filename.count("/") >= 2})
    so_checked = 0
    offenders = []
    for name, data in walk_so(zf):
        palign = elf_max_palign(data)
        if palign is None:
            continue
        so_checked += 1
        if palign < PAGE_16K:
            offenders.append((name, palign))
    attr_re = re.compile(
        r"^lib/[^/]+/(libpython3\.\d+\.so|libchaquopy_java\.so|libc\+\+_shared\.so"
        r"|libcrypto_python\.so|libssl_python\.so|libsqlite3_python\.so)$"
        r"|^assets/chaquopy/"
    )
    attr = [(i.filename, i.compress_size, i.file_size) for i in infos if attr_re.match(i.filename)]
    ytdlp_src = find_member(zf, r"yt_dlp/version\.pyc?$",
                            r"__version__\s*=\s*['\"]([^'\"]+)['\"]")
    ytdlp_meta = dist_info_version(zf, "yt_dlp")
    ejs_meta = dist_info_version(zf, "yt_dlp_ejs")
    return {
        "path": path,
        "total": total,
        "abis": abis,
        "so_checked": so_checked,
        "offenders": offenders,
        "attr": attr,
        "ytdlp_src": ytdlp_src,
        "ytdlp_meta": ytdlp_meta,
        "ejs_meta": ejs_meta,
        "containers": container_summary(zf),
        "names": {i.filename: i.compress_size for i in infos},
    }


def failure_excerpt(text, max_lines=60):
    lines = text.splitlines()
    start = None
    for idx, line in enumerate(lines):
        if line.startswith("FAILURE:") or "What went wrong" in line:
            start = idx
            break
    if start is None:
        start = max(0, len(lines) - max_lines)
    return lines[start:start + max_lines]


def chaquopy_log_lines(text, limit=40):
    pat = re.compile(r"(?i)(chaquo|yt[-_]dlp|pip install|requirement|app\.imy|python3\.13)")
    hits = [ln.rstrip() for ln in text.splitlines() if pat.search(ln)]
    return hits[:limit]


def build_report(apk_path, baseline_path, build_log_path):
    out = []
    w = out.append
    w("# Chaquopy V1 spike 构建报告（CI 自动生成）")
    w("")
    w("- 生成时间（UTC）: " + time.strftime("%Y-%m-%d %H:%M:%S", time.gmtime()))
    w("- 工具链: AGP 9.4.1 / Gradle 9.7.1 / Kotlin 2.4.20 / JDK 21 / compileSdk 37.0 / minSdk 31")
    w("- Chaquopy 17.2.0 + Python 3.13 + pip: yt-dlp==2026.12.06, yt-dlp-ejs==0.9.0")
    w("")

    w("## 1. 构建结果")
    log_text = ""
    if build_log_path and os.path.exists(build_log_path):
        with open(build_log_path, "r", encoding="utf-8", errors="replace") as fh:
            log_text = fh.read()
    if "BUILD SUCCESSFUL" in log_text:
        verdict = "BUILD SUCCESSFUL"
    elif "BUILD FAILED" in log_text:
        verdict = "BUILD FAILED"
    elif log_text:
        verdict = "未发现 Gradle 结论行"
    else:
        verdict = "无构建日志"
    w("- Gradle 结论: " + verdict)
    if "BUILD SUCCESSFUL" not in log_text and log_text:
        w("")
        w("### 关键报错（节选）")
        w("```")
        for line in failure_excerpt(log_text):
            w(line)
        w("```")
        w("")
        w("### 日志末尾 20 行")
        w("```")
        for line in log_text.splitlines()[-20:]:
            w(line)
        w("```")
    hits = chaquopy_log_lines(log_text)
    if hits:
        w("")
        w("### 构建日志中 Chaquopy / pip / yt-dlp 相关行（前 %d 条）" % len(hits))
        w("```")
        for line in hits:
            w(line)
        w("```")
    w("")

    apk = analyze_apk(apk_path) if apk_path and os.path.exists(apk_path) else None
    base = analyze_apk(baseline_path) if baseline_path and os.path.exists(baseline_path) else None

    w("## 2. 产物体积")
    if apk is None:
        w("- 未生成 APK（构建失败或路径为空）")
    else:
        w("- spike APK: %s，总大小 %d bytes（%s）" % (apk["path"], apk["total"], human(apk["total"])))
        if base is not None:
            raw = apk["total"] - base["total"]
            w("- 基线 APK（probe/kit-toolchain，无 Chaquopy、未过滤 ABI）: %s，总大小 %d bytes（%s）"
              % (base["path"], base["total"], human(base["total"])))
            w("- 原始差值: %+d bytes（%s）" % (raw, human(raw)))
            only_spike = {k: v for k, v in apk["names"].items() if k not in base["names"]}
            only_base = {k: v for k, v in base["names"].items() if k not in apk["names"]}
            add = sum(only_spike.values())
            rem = sum(only_base.values())
            w("- 仅 spike 存在的条目合计（压缩后）: %d bytes（%s）" % (add, human(add)))
            w("- 仅基线存在的条目合计（压缩后，多为 abiFilters 过滤掉的其他 ABI）: %d bytes（%s）"
              % (rem, human(rem)))
            w("- **估算 Chaquopy 净增量 ≈ 原始差值 + 被过滤 ABI 体积 = %d bytes（%s）**"
              % (raw + rem, human(raw + rem)))
            w("")
            w("仅 spike 存在的前 12 个条目（压缩后字节）:")
            w("```")
            for name, size in sorted(only_spike.items(), key=lambda kv: -kv[1])[:12]:
                w("%12d  %s" % (size, name))
            w("```")
            w("仅基线存在的前 8 个条目:")
            w("```")
            for name, size in sorted(only_base.items(), key=lambda kv: -kv[1])[:8]:
                w("%12d  %s" % (size, name))
            w("```")
        else:
            w("- 未取得基线 APK，无法计算差值")
    w("")

    w("## 3. ABI 与 16 KB 页对齐")
    if apk is None:
        w("- 无 APK，跳过")
    else:
        w("- lib/ 下 ABI: " + (", ".join(apk["abis"]) if apk["abis"] else "（无）"))
        w("- 检查 .so 数量（含嵌套 zip/imy 内的 .so）: %d" % apk["so_checked"])
        if apk["offenders"]:
            w("- **p_align < 0x4000 的 .so（16 KB 设备会加载失败）:**")
            w("```")
            for name, palign in apk["offenders"]:
                w("0x%x  %s" % (palign, name))
            w("```")
        else:
            w("- 全部 .so 的 PT_LOAD p_align >= 0x4000（16 KB 就绪）")
    w("")

    w("## 4. Chaquopy 打包内容")
    if apk is None:
        w("- 无 APK，跳过")
    else:
        comp = sum(x[1] for x in apk["attr"])
        uncomp = sum(x[2] for x in apk["attr"])
        w("- Chaquopy 相关条目（assets/chaquopy/**、lib/*/libpython3.x.so、libchaquopy_java.so、"
          "libc++_shared.so、libcrypto_python.so、libssl_python.so、libsqlite3_python.so）: "
          "%d 个，压缩后 %d bytes（%s），未压缩 %d bytes（%s）"
          % (len(apk["attr"]), comp, human(comp), uncomp, human(uncomp)))
        w("```")
        for name, csize, usize in sorted(apk["attr"], key=lambda x: -x[1])[:15]:
            w("%12d  %12d  %s" % (csize, usize, name))
        w("```")
        if apk["ytdlp_meta"][0]:
            w("- APK 内 yt-dlp（dist-info）: 版本 %s（成员 %s）"
              % (apk["ytdlp_meta"][1] or "未解析到", apk["ytdlp_meta"][0]))
        else:
            w("- APK 内未找到 yt_dlp-*.dist-info/METADATA")
        if apk["ytdlp_src"][0]:
            w("- APK 内 yt_dlp/version.py(c): 成员 %s，__version__ = %s"
              % (apk["ytdlp_src"][0], apk["ytdlp_src"][1] or "未解析到"))
        else:
            w("- APK 内未找到 yt_dlp/version.py 或 .pyc")
        if apk["ejs_meta"][0]:
            w("- APK 内 yt-dlp-ejs（dist-info）: 版本 %s（成员 %s）"
              % (apk["ejs_meta"][1] or "未解析到", apk["ejs_meta"][0]))
        else:
            w("- APK 内未找到 yt_dlp_ejs-*.dist-info/METADATA")
        w("")
        w("### 容器明细（.imy / assets 下的 .zip）")
        for row in apk["containers"]:
            if "error" in row:
                w("- %s: 打开失败 %s" % (row["name"], row["error"]))
                continue
            w("- %s: 成员 %d，.py %d，.pyc %d，含 yt_dlp 的成员 %d，含 spike_probe: %s"
              % (row["name"], row["members"], row["py"], row["pyc"],
                 row["yt_dlp_hits"], "是" if row["has_probe"] else "否"))
            w("  - 顶层目录（共 %d，显示前 %d）: %s"
              % (row["top_total"], len(row["tops"]), ", ".join(row["tops"])))
            if row["yt_dlp_samples"]:
                w("  - yt_dlp 成员样例: " + ", ".join(row["yt_dlp_samples"]))
    w("")

    w("## 5. 说明")
    w("- 本报告只覆盖构建与打包；运行时 import（Python.start + yt_dlp）需真机/模拟器验证，CI 无设备。")
    return "\n".join(out) + "\n"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", default="")
    parser.add_argument("--baseline", default="")
    parser.add_argument("--build-log", default="")
    parser.add_argument("--out", default="")
    args = parser.parse_args()
    report = build_report(args.apk, args.baseline, args.build_log)
    if args.out:
        with open(args.out, "w", encoding="utf-8") as fh:
            fh.write(report)
    sys.stdout.write(report)


if __name__ == "__main__":
    main()
