#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (c) 2026 saki-LinkDeck contributors
"""Provenance / file-header gate for vendored third-party sources.

Implements the six checks from docs/ADR-photo-toolbox.md section 7.1:
  1. every project file registered in docs/PROVENANCE.md exists;
  2. its first 30 lines keep the upstream Apache-2.0 header and copyright line;
  3. files registered as modified carry a dated "Modified by saki-LinkDeck" line;
  4. every .kt under feature/photo that carries an Apache header or "T8RIN"
     is registered (anti-omission reverse check);
  5. the Apache-2.0 license text exists and matches the recorded sha256;
  6. the upstream product name never leaks into user-visible resources or into
     Kotlin sources outside the preserved file header, and PROVENANCE records a
     NOTICE check date.

Deviations from the ADR skeleton (see docs/ADR-photo-implementation.md):
  * the license lives in third_party/licenses/Apache-2.0.txt (this task's write
    scope); LICENSES/Apache-2.0.txt is accepted as an alternative path;
  * registration rows are read from the project-file column of each table, so
    the upstream path column is not mistaken for a project file;
  * the strict upstream header (full Apache phrase + copyright line) is required
    for every registered .kt under feature/photo/; legacy M0 rows only need an
    Apache marker plus an attribution marker (Adapted from / Mirrored from /
    Copyright (c)), because the kit headers are already validated by
    scripts/check-license-headers.sh;
  * check 6 skips docs/**, third_party/**, THIRD_PARTY_NOTICES.md and dependency
    coordinate files (gradle/libs.versions.toml, *.gradle.kts), which are not
    shipped as user-visible text.
"""
import hashlib
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
APACHE_SHA256 = "c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4"
LICENSE_PATHS = ("third_party/licenses/Apache-2.0.txt", "LICENSES/Apache-2.0.txt")
HEADER = "Licensed under the Apache License, Version 2.0"
MOD = re.compile(r"^//\s*Modified by saki-LinkDeck,\s*\d{4}-\d{2}-\d{2}:")
APACHE_MARK = re.compile(r"Apache License, Version 2\.0|Apache-2\.0|Apache 2\.0")
ATTRIB_MARK = re.compile(r"Copyright \(c\)|Adapted from|Mirrored from")
REPO_DIRS = {"app", "core", "feature", "gradle", "scripts", "third_party", "docs"}
SKIP_DIRS = {".git", ".gradle", "build", "third_party", "docs"}
TEXT_SUFFIXES = {".kt", ".kts", ".xml", ".json", ".txt", ".md", ".pro", ".properties"}
NAME_ALLOW = {"THIRD_PARTY_NOTICES.md", "gradle/libs.versions.toml"}
BT = chr(96)

errors = []


def cells_of(line):
    return [c.strip() for c in line.strip().strip("|").split("|")]


def is_separator(cells):
    return all(set(c) <= set("-: ") for c in cells if c)


def parse_registrations(text):
    registered = {}
    idx_target = None
    idx_mod = None
    idx_lic = None
    for line in text.splitlines():
        if not line.startswith("|"):
            idx_target = None
            idx_mod = None
            idx_lic = None
            continue
        cells = cells_of(line)
        if "本项目文件" in cells:
            idx_target = cells.index("本项目文件")
            idx_mod = cells.index("是否修改") if "是否修改" in cells else None
            idx_lic = cells.index("许可") if "许可" in cells else None
            continue
        if is_separator(cells):
            continue
        if idx_target is None or idx_target >= len(cells):
            continue
        cell = cells[idx_target].strip(BT).strip()
        if not (cell.endswith(".kt") and "/" in cell):
            continue
        if idx_mod is not None and idx_mod < len(cells):
            modified = cells[idx_mod].strip(BT).strip() == "是"
        else:
            modified = "是" in line
        if idx_lic is not None and idx_lic < len(cells):
            apache = "Apache" in cells[idx_lic]
        else:
            apache = False
        registered[cell] = (modified, apache)
    return registered


prov_path = ROOT / "docs/PROVENANCE.md"
if not prov_path.exists():
    print("[PROVENANCE] docs/PROVENANCE.md 缺失")
    sys.exit(1)
prov_text = prov_path.read_text("utf-8")
registered = parse_registrations(prov_text)

for rel, (modified, apache) in sorted(registered.items()):
    p = ROOT / rel
    if not p.exists():
        errors.append("[MISSING] " + rel)
        continue
    head_lines = p.read_text("utf-8").splitlines()[:30]
    head = "\n".join(head_lines)
    if rel.startswith("feature/photo/"):
        if HEADER not in head or "Copyright (c)" not in head:
            errors.append("[NO-HEADER] " + rel)
    elif apache:
        if not APACHE_MARK.search(head) or not ATTRIB_MARK.search(head):
            errors.append("[NO-HEADER] " + rel)
    if modified and not any(MOD.match(l) for l in head_lines):
        errors.append("[NO-MODIFICATION-NOTICE] " + rel)

for p in sorted((ROOT / "feature/photo").rglob("*.kt")):
    rel = str(p.relative_to(ROOT))
    text = p.read_text("utf-8")
    if (HEADER in text or "T8RIN" in text) and rel not in registered:
        errors.append("[UNREGISTERED] " + rel)

lic = None
for cand in LICENSE_PATHS:
    c = ROOT / cand
    if c.exists():
        lic = c
        break
if lic is None:
    errors.append("[LICENSE] 缺少 " + " 或 ".join(LICENSE_PATHS))
elif hashlib.sha256(lic.read_bytes()).hexdigest() != APACHE_SHA256:
    errors.append("[LICENSE] sha256 不匹配：" + str(lic.relative_to(ROOT)))

if "NOTICE 检查日期" not in prov_text:
    errors.append("[NOTICE-DATE] docs/PROVENANCE.md 缺少 NOTICE 检查日期 字段")

for p in sorted(ROOT.rglob("*")):
    if not p.is_file():
        continue
    rel = str(p.relative_to(ROOT))
    parts = set(p.relative_to(ROOT).parts)
    if parts & SKIP_DIRS or rel in NAME_ALLOW or p.suffix not in TEXT_SUFFIXES:
        continue
    if rel == "scripts/check-provenance.py":
        continue
    try:
        text = p.read_text("utf-8")
    except (UnicodeDecodeError, OSError):
        continue
    if "ImageToolbox" not in text:
        continue
    if p.suffix == ".kt":
        if any("ImageToolbox" in l for l in text.splitlines()[30:]):
            errors.append("[NAME-LEAK] " + rel + "（文件头之外出现上游产品名）")
    elif "/res/" in "/" + rel or p.name == "AndroidManifest.xml":
        errors.append("[NAME-LEAK] " + rel + "（用户可见资源/清单出现上游产品名）")

if errors:
    print("\n".join(errors))
    sys.exit(1)
print("check-provenance: OK（登记 %d 个 .kt，许可 %s 已校验）" % (len(registered), lic.relative_to(ROOT)))
