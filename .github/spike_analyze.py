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
        r"^lib/[^/]+/(libpython3\.\d+\.so|libchaquopy_java\.so|libc\+\+_shared\.so)$"
        r"|^assets/chaquopy/"
    )
    attr = [(i.filename, i.compress_size, i.file_size) for i in infos if attr_re.match(i.filename)]
    ytdlp = find_member(zf, r"yt_dlp/version\.py$", r"__version__\s*=\s*['\"]([^'\"]+)['\"]")
    ejs = find_member(zf, r"yt_dlp_ejs", r"__version__\s*=\s*['\"]([^'\"]+)['\"]")
    return {
        "path": path,
        "total": total,
        "abis": abis,
        "so_checked": so_checked,
        "offenders": offenders,
        "attr": attr,
        "ytdlp": ytdlp,
        "ejs": ejs,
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
        w("- Chaquopy 相关条目（assets/chaquopy/**、lib/*/libpython3.x.so、libchaquopy_java.so、libc++_shared.so）: "
          "%d 个，压缩后 %d bytes（%s），未压缩 %d bytes（%s）"
          % (len(apk["attr"]), comp, human(comp), uncomp, human(uncomp)))
        w("```")
        for name, csize, usize in sorted(apk["attr"], key=lambda x: -x[1])[:15]:
            w("%12d  %12d  %s" % (csize, usize, name))
        w("```")
        if apk["ytdlp"][0]:
            w("- APK 内 yt-dlp: 版本 %s（成员 %s）" % (apk["ytdlp"][1] or "未解析到", apk["ytdlp"][0]))
        else:
            w("- APK 内未找到 yt_dlp/version.py")
        if apk["ejs"][0]:
            w("- APK 内 yt-dlp-ejs: 成员 %s，版本 %s" % (apk["ejs"][0], apk["ejs"][1] or "未解析到"))
        else:
            w("- APK 内未找到 yt_dlp_ejs 成员")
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
