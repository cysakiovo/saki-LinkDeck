#!/usr/bin/env python3
# Modified by saki-LinkDeck, 2026-12-08: M3 fixtures 结构与脱敏自检（ADR-003 §7）
"""校验 feature/files/src/test/resources/fixtures 下的 M3 测试 fixtures。

检查项：
1. 5 个必需 fixture 都在，fixtures 目录下只有这些 .json 文件；
2. 每个文件是合法 JSON，schema / kind / dependsOnExternalResource 正确，
   顶层字段必须在白名单内且必需字段齐全；
3. 键名与取值不得出现 Cookie / token / 签名串 / 真实账号等敏感痕迹；
4. *Base64 字段是合法 base64url 且长度自洽，向量内部自洽（明文长度、sha256、linkKey 拼接）；
5. 句柄字段格式合法；URL 主机必须在白名单内，或为内网 / 回环 / 非 http 协议。

用法：python3 scripts/files-fixtures-check.py
"""

import base64
import hashlib
import json
import os
import re
import sys
from urllib.parse import urlsplit

SCHEMA = "saki-linkdeck/m3-fixture/1"
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
FIXTURES = os.path.join(ROOT, "feature", "files", "src", "test", "resources", "fixtures")

EXPECTED_FILES = {
    "mega/crypto-vector.json": "mega-crypto-vector",
    "mega/folder-nodes.json": "mega-folder-nodes",
    "mega/error-codes.json": "mega-error-codes",
    "direct/probe-headers.json": "direct-probe-headers",
    "direct/url-normalize.json": "direct-url-normalize",
}

SPEC = {
    "mega-crypto-vector": {
        "required": {"schema", "kind", "dependsOnExternalResource", "note", "seed", "cases", "nodeKeyWrap"},
        "optional": set(),
    },
    "mega-folder-nodes": {
        "required": {"schema", "kind", "dependsOnExternalResource", "note", "seed",
                     "rootHandle", "shareKeyBase64", "nodes", "expect"},
        "optional": set(),
    },
    "mega-error-codes": {
        "required": {"schema", "kind", "dependsOnExternalResource", "note", "cases"},
        "optional": set(),
    },
    "direct-probe-headers": {
        "required": {"schema", "kind", "dependsOnExternalResource", "note",
                     "dispositionCases", "sanitizeCases", "urlNameCases"},
        "optional": set(),
    },
    "direct-url-normalize": {
        "required": {"schema", "kind", "dependsOnExternalResource", "note", "cases"},
        "optional": set(),
    },
}

KEY_BLACKLIST = (
    "cookie", "token", "secret", "passw", "session", "signature", "sign", "auth",
    "credential", "account", "user", "email", "phone", "apikey", "bearer",
)
VALUE_MARKERS = (
    "bearer ", "token=", "session=", "signature=", "access_token", "api_key",
    "apikey", "cookie", "authorization", "set-cookie", "x-auth", "password=",
)
EMAIL_RE = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
PHONE_RE = re.compile(r"^\+?\d[\d\s\-]{7,}$")
B64URL_RE = re.compile(r"^[A-Za-z0-9_-]*$")
HANDLE_RE = re.compile(r"^[A-Z0-9]{8,12}$")
NODE_KEY_RE = re.compile(r"^[A-Z0-9]{8,12}:[A-Za-z0-9_-]+$")
URL_RE = re.compile(r"^[A-Za-z][A-Za-z0-9+.\-]*://")

HANDLE_KEYS = {"h", "p", "handle", "parentHandle", "rootHandle", "wrappedKeyHandle"}
HOST_WHITELIST = {"example.com", "example.org", "example.net", "mega.nz", "mega.co.nz"}
B64_LENGTHS = {
    "aesKeyBase64": (16,),
    "nonceBase64": (8,),
    "metaMacBase64": (8,),
    "linkKeyBase64": (32,),
    "parentKeyBase64": (16,),
    "nodeKeyBase64": (16, 32),
    "shareKeyBase64": (16,),
    "keyBase64": (16, 32),
}

errors = []
stats = {"files": 0, "items": 0}


def err(where, message):
    errors.append(where + ": " + message)


def b64_decode(value):
    raw = value + "=" * (-len(value) % 4)
    return base64.urlsafe_b64decode(raw)


def is_private_host(host):
    h = host.lower()
    if h == "localhost" or h.endswith(".localhost") or h.endswith(".local") or h.endswith(".internal"):
        return True
    if h in ("::1", "0:0:0:0:0:0:0:1"):
        return True
    if ":" in h:
        return h.startswith(("fc", "fd", "fe8", "fe9", "fea", "feb"))
    parts = h.split(".")
    if len(parts) != 4:
        return False
    nums = []
    for part in parts:
        if not part.isdigit():
            return False
        nums.append(int(part))
    if any(n < 0 or n > 255 for n in nums):
        return False
    a, b = nums[0], nums[1]
    if a in (0, 10, 127):
        return True
    if a == 169 and b == 254:
        return True
    if a == 172 and 16 <= b <= 31:
        return True
    if a == 192 and b == 168:
        return True
    if a == 100 and 64 <= b <= 127:
        return True
    return a >= 224


def walk_sensitive(where, node):
    """递归检查键名黑名单、取值敏感标记、base64url 合法性、句柄格式与 URL 主机。"""
    if isinstance(node, dict):
        for key, value in node.items():
            low = str(key).lower()
            for bad in KEY_BLACKLIST:
                if bad in low:
                    err(where, "敏感键名: " + str(key))
                    break
            if key in HANDLE_KEYS and value is not None:
                if not isinstance(value, str) or not HANDLE_RE.match(value):
                    err(where, "句柄格式非法: " + str(key) + "=" + str(value))
            if key.endswith("Base64") and value is not None:
                if not isinstance(value, str) or not B64URL_RE.match(value):
                    err(where, "非 base64url: " + str(key))
                elif key in B64_LENGTHS:
                    try:
                        size = len(b64_decode(value))
                    except Exception:
                        err(where, "base64url 解码失败: " + str(key))
                        size = -1
                    if size >= 0 and size not in B64_LENGTHS[key]:
                        err(where, "长度不符 " + str(key) + "=" + str(size))
            walk_sensitive(where + "/" + str(key), value)
    elif isinstance(node, list):
        for index, value in enumerate(node):
            walk_sensitive(where + "[" + str(index) + "]", value)
    elif isinstance(node, str):
        low = node.lower()
        for marker in VALUE_MARKERS:
            if marker in low:
                err(where, "敏感取值标记: " + marker)
                break
        if EMAIL_RE.match(node):
            err(where, "疑似邮箱取值")
        if PHONE_RE.match(node):
            err(where, "疑似手机号取值")
        if URL_RE.match(node):
            parts = urlsplit(node)
            scheme = parts.scheme.lower()
            if scheme not in ("http", "https"):
                return
            host = (parts.hostname or "").lower()
            if host in HOST_WHITELIST or is_private_host(host):
                return
            err(where, "URL 主机不在白名单: " + host)


def require_keys(where, obj, required, optional=()):
    if not isinstance(obj, dict):
        err(where, "应为对象")
        return False
    keys = set(obj.keys())
    missing = set(required) - keys
    extra = keys - set(required) - set(optional)
    for key in sorted(missing):
        err(where, "缺少必需字段: " + key)
    for key in sorted(extra):
        err(where, "字段不在白名单: " + key)
    return not missing and not extra


def check_crypto_vector(where, data):
    cases = data.get("cases")
    if not isinstance(cases, list) or not cases:
        err(where, "cases 应为非空数组")
        return
    for index, case in enumerate(cases):
        w = where + "/cases[" + str(index) + "]"
        if not require_keys(w, case, {
            "name", "plaintextLength", "linkKeyBase64", "aesKeyBase64", "nonceBase64",
            "metaMacBase64", "plaintextBase64", "ciphertextBase64", "plaintextSha256",
            "attrJson", "attrsBase64",
        }):
            continue
        stats["items"] += 1
        try:
            plain = b64_decode(case["plaintextBase64"])
            cipher = b64_decode(case["ciphertextBase64"])
            aes_key = b64_decode(case["aesKeyBase64"])
            nonce = b64_decode(case["nonceBase64"])
            mac = b64_decode(case["metaMacBase64"])
            link_key = b64_decode(case["linkKeyBase64"])
            attrs = b64_decode(case["attrsBase64"])
        except Exception as exc:
            err(w, "向量解码失败: " + str(exc))
            continue
        if len(plain) != case["plaintextLength"]:
            err(w, "plaintextLength 与明文长度不一致")
        if len(cipher) != len(plain):
            err(w, "密文长度与明文长度不一致")
        if hashlib.sha256(plain).hexdigest() != case["plaintextSha256"]:
            err(w, "plaintextSha256 不匹配")
        if link_key != aes_key + nonce + mac:
            err(w, "linkKey 不是 aesKey||nonce||metaMac")
        if len(attrs) == 0 or len(attrs) % 16 != 0:
            err(w, "attrsBase64 长度应为 16 的正整数倍")
        attr_json = case["attrJson"]
        if not (attr_json.startswith("{") and attr_json.endswith("}")):
            err(w, "attrJson 应为 JSON 对象文本")
    wraps = data.get("nodeKeyWrap")
    if not isinstance(wraps, list) or not wraps:
        err(where, "nodeKeyWrap 应为非空数组")
        return
    for index, wrap in enumerate(wraps):
        w = where + "/nodeKeyWrap[" + str(index) + "]"
        if require_keys(w, wrap, {
            "name", "parentKeyBase64", "nodeKeyBase64", "wrappedKeyHandle", "wrappedKeyBase64",
        }):
            stats["items"] += 1


def check_folder_nodes(where, data):
    nodes = data.get("nodes")
    expect = data.get("expect")
    if not isinstance(nodes, list) or not nodes:
        err(where, "nodes 应为非空数组")
        return
    if not isinstance(expect, list) or not expect:
        err(where, "expect 应为非空数组")
        return
    handles = set()
    for index, node in enumerate(nodes):
        w = where + "/nodes[" + str(index) + "]"
        if not require_keys(w, node, {"h", "t", "a", "s", "ts"}, {"p", "k"}):
            continue
        stats["items"] += 1
        handles.add(node["h"])
        if node["t"] not in (0, 1):
            err(w, "t 只能是 0 或 1")
        if not isinstance(node["s"], int) or node["s"] < 0:
            err(w, "s 应为非负整数")
        if not isinstance(node["ts"], int):
            err(w, "ts 应为整数")
        key_field = node.get("k")
        if key_field is not None and not NODE_KEY_RE.match(str(key_field)):
            err(w, "k 应为 HANDLE:base64url")
    if data.get("rootHandle") not in handles:
        err(where, "rootHandle 未出现在 nodes 中")
    for index, item in enumerate(expect):
        w = where + "/expect[" + str(index) + "]"
        if not require_keys(w, item, {"handle", "parentHandle", "type", "name", "size", "mtime", "keyBase64"}):
            continue
        stats["items"] += 1
        if item["handle"] not in handles:
            err(w, "expect 句柄不在 nodes 中")
        if item["type"] not in (0, 1):
            err(w, "type 只能是 0 或 1")
        if not isinstance(item["size"], int) or not isinstance(item["mtime"], int):
            err(w, "size / mtime 应为整数")
        if item["name"] is not None and not isinstance(item["name"], str):
            err(w, "name 应为字符串或 null")
    if len(expect) != len(nodes):
        err(where, "expect 与 nodes 数量不一致")


def check_error_codes(where, data):
    cases = data.get("cases")
    if not isinstance(cases, list) or not cases:
        err(where, "cases 应为非空数组")
        return
    for index, case in enumerate(cases):
        w = where + "/cases[" + str(index) + "]"
        if not require_keys(w, case, {"code", "expectKind", "expectCode", "expectRetryable"}):
            continue
        stats["items"] += 1
        if not isinstance(case["code"], int):
            err(w, "code 应为整数")
            continue
        kind = case["expectKind"]
        if kind not in ("Failure", "Expired", "NeedsLogin", "RateLimited"):
            err(w, "expectKind 非法: " + str(kind))
            continue
        code = case["expectCode"]
        if kind == "Failure" and not isinstance(code, str):
            err(w, "Failure 必须带 expectCode")
        if kind != "Failure" and code is not None:
            err(w, "非 Failure 不应带 expectCode")
        retryable = case["expectRetryable"]
        if not isinstance(retryable, bool):
            err(w, "expectRetryable 应为布尔")
            continue
        expected_retry = kind == "RateLimited" or (
            kind == "Failure" and isinstance(code, str) and code.startswith("MEGA_RETRY_")
        )
        if retryable != expected_retry:
            err(w, "expectRetryable 与分类不自洽")


def check_probe_headers(where, data):
    for group in ("dispositionCases", "sanitizeCases", "urlNameCases"):
        items = data.get(group)
        if not isinstance(items, list) or not items:
            err(where, group + " 应为非空数组")
            continue
        for index, item in enumerate(items):
            w = where + "/" + group + "[" + str(index) + "]"
            if not require_keys(w, item, {"name", "input", "expect"}):
                continue
            stats["items"] += 1
            if item["input"] is not None and not isinstance(item["input"], str):
                err(w, "input 应为字符串或 null")
            if item["expect"] is not None and not isinstance(item["expect"], str):
                err(w, "expect 应为字符串或 null")


def check_url_normalize(where, data):
    cases = data.get("cases")
    if not isinstance(cases, list) or not cases:
        err(where, "cases 应为非空数组")
        return
    for index, case in enumerate(cases):
        w = where + "/cases[" + str(index) + "]"
        if not require_keys(w, case, {"name", "input", "expectAccepted", "expectNormalized"}):
            continue
        stats["items"] += 1
        if not isinstance(case["input"], str):
            err(w, "input 应为字符串")
        if not isinstance(case["expectAccepted"], bool):
            err(w, "expectAccepted 应为布尔")
            continue
        if case["expectAccepted"] != (case["expectNormalized"] is not None):
            err(w, "expectAccepted 与 expectNormalized 不自洽")


CHECKERS = {
    "mega-crypto-vector": check_crypto_vector,
    "mega-folder-nodes": check_folder_nodes,
    "mega-error-codes": check_error_codes,
    "direct-probe-headers": check_probe_headers,
    "direct-url-normalize": check_url_normalize,
}


def main():
    if not os.path.isdir(FIXTURES):
        print("fixtures 目录不存在: " + FIXTURES)
        return 1

    found = set()
    for dirpath, _dirnames, filenames in os.walk(FIXTURES):
        for name in filenames:
            rel = os.path.relpath(os.path.join(dirpath, name), FIXTURES).replace(os.sep, "/")
            found.add(rel)
            if not name.endswith(".json"):
                err(rel, "fixtures 目录只允许 .json 文件")
            elif rel not in EXPECTED_FILES:
                err(rel, "未登记的 fixture 文件")

    for rel in sorted(EXPECTED_FILES):
        if rel not in found:
            err(rel, "缺少必需的 fixture 文件")

    for rel in sorted(EXPECTED_FILES):
        path = os.path.join(FIXTURES, rel)
        if not os.path.isfile(path):
            continue
        stats["files"] += 1
        try:
            with open(path, "r", encoding="utf-8") as handle:
                data = json.load(handle)
        except Exception as exc:
            err(rel, "JSON 解析失败: " + str(exc))
            continue
        if not isinstance(data, dict):
            err(rel, "顶层应为对象")
            continue
        kind = data.get("kind")
        if kind != EXPECTED_FILES[rel]:
            err(rel, "kind 与文件名不匹配: " + str(kind))
            continue
        spec = SPEC[kind]
        require_keys(rel, data, spec["required"], spec["optional"])
        if data.get("schema") != SCHEMA:
            err(rel, "schema 必须为 " + SCHEMA)
        if data.get("dependsOnExternalResource") is not False:
            err(rel, "dependsOnExternalResource 必须为 false")
        if not isinstance(data.get("note"), str) or not data["note"].strip():
            err(rel, "note 必须为非空字符串")
        walk_sensitive(rel, data)
        CHECKERS[kind](rel, data)

    if errors:
        print("fixtures check FAILED (" + str(len(errors)) + " 项)")
        for line in errors:
            print("  - " + line)
        return 1

    print("fixtures check OK: " + str(stats["files"]) + " 个文件, " + str(stats["items"]) + " 个用例条目")
    return 0


if __name__ == "__main__":
    sys.exit(main())
