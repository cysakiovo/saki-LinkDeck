#!/usr/bin/env bash
# Modified by saki-LinkDeck, 2026-12-08: 新增模块
# SPDX-License-Identifier: GPL-3.0-only
# 校验 libenhance.so 的所有 LOAD 段是否 16 KB 页对齐（p_align >= 0x4000）。
# 背景：Android 15+（targetSdk 37）要求 16 KB 页设备可加载，链接时用
#       -Wl,-z,max-page-size=16384 保证段对齐。
# 用法：
#   bash scripts/verify-so-alignment.sh                # 自动搜索构建产物
#   bash scripts/verify-so-alignment.sh path/to/libenhance.so [more.so ...]
#   NDK_HOME=/path/to/ndk bash scripts/verify-so-alignment.sh
set -uo pipefail

MIN_ALIGN=$((0x4000))
fail=0

find_readelf() {
  local cand
  if [ -n "${NDK_HOME:-}" ]; then
    for cand in "${NDK_HOME}"/toolchains/llvm/prebuilt/*/bin/llvm-readelf; do
      [ -x "$cand" ] && { echo "$cand"; return 0; }
    done
  fi
  if [ -n "${ANDROID_NDK_HOME:-}" ]; then
    for cand in "${ANDROID_NDK_HOME}"/toolchains/llvm/prebuilt/*/bin/llvm-readelf; do
      [ -x "$cand" ] && { echo "$cand"; return 0; }
    done
  fi
  if [ -n "${ANDROID_HOME:-}" ] || [ -n "${ANDROID_SDK_ROOT:-}" ]; then
    local sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT}}"
    for cand in "${sdk}"/ndk/*/toolchains/llvm/prebuilt/*/bin/llvm-readelf; do
      [ -x "$cand" ] && { echo "$cand"; return 0; }
    done
  fi
  for cand in llvm-readelf readelf; do
    if command -v "$cand" >/dev/null 2>&1; then command -v "$cand"; return 0; fi
  done
  return 1
}

READELF=$(find_readelf) || {
  echo "::error::找不到 llvm-readelf / readelf，请设置 NDK_HOME 或 ANDROID_NDK_HOME"
  exit 2
}
echo "readelf: $READELF"

targets=("$@")
if [ "${#targets[@]}" -eq 0 ]; then
  while IFS= read -r line; do
    targets+=("$line")
  done < <(find . -type f -name 'libenhance.so' -not -path './.git/*' 2>/dev/null | sort)
fi

if [ "${#targets[@]}" -eq 0 ]; then
  echo "::error::没有找到 libenhance.so；先构建 :native:enhance 或显式传入路径"
  exit 2
fi

for so in "${targets[@]}"; do
  if [ ! -f "$so" ]; then
    echo "::error::文件不存在: $so"
    fail=1
    continue
  fi
  echo "== $so"
  aligns=$("$READELF" -l "$so" | awk '$1=="LOAD" {print $NF}')
  if [ -z "$aligns" ]; then
    echo "::error::$so 没有 LOAD 段（不是 ELF 共享库？）"
    fail=1
    continue
  fi
  while IFS= read -r a; do
    [ -z "$a" ] && continue
    v=$((a))
    if [ "$v" -lt "$MIN_ALIGN" ]; then
      echo "::error::$so LOAD 段 Align=$a 小于 0x4000（未 16 KB 对齐）"
      fail=1
    else
      echo "ok   LOAD Align=$a"
    fi
  done <<< "$aligns"
done

if [ "$fail" -ne 0 ]; then
  echo "FAIL: 存在未 16 KB 对齐的 libenhance.so"
  exit 1
fi
echo "PASS: 所有 libenhance.so 的 LOAD 段 Align >= 0x4000"
