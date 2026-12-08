#!/usr/bin/env bash
# 校验第三方许可证文件头与来源注释是否保留。
# 依据：GPL-3.0 第 5/7 条、Apache-2.0 第 4 条、MIT/BSD 保留版权声明的要求。
# 用法：bash scripts/check-license-headers.sh
set -uo pipefail

fail=0
warn=0
err() {
  echo "::error::$1"
  fail=1
}
note() {
  echo "::warning::$1"
  warn=$((warn + 1))
}

# 1) 根 LICENSE 必须是 GPL-3.0 全文
if [ ! -f LICENSE ]; then
  err "缺少根 LICENSE"
else
  grep -q "GNU GENERAL PUBLIC LICENSE" LICENSE || err "LICENSE 不是 GPL 文本"
  grep -q "Version 3" LICENSE || err "LICENSE 不是 GPL-3.0"
fi

# 2) 第三方许可汇总与取用登记必须存在
for f in THIRD_PARTY_NOTICES.md docs/PROVENANCE.md; do
  [ -f "$f" ] || err "缺少 $f"
done

# 3) kit 内 5 个 Apache-2.0 文件：必须保留上游来源注释 + 许可标识 + 本项目修改说明
APACHE_FILES=(
  "core/ui/src/main/java/com/saki/linkdeck/ui/component/FloatingBottomBar.kt"
  "core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/CombinedBackdrop.kt"
  "core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/InnerShadow.kt"
  "core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/Lens.kt"
  "core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/Vibrancy.kt"
)
for f in "${APACHE_FILES[@]}"; do
  if [ ! -f "$f" ]; then
    err "缺少 Apache-2.0 文件：$f"
    continue
  fi
  head -n 5 "$f" | grep -q "Apache 2.0" || err "$f 文件头缺少 Apache 2.0 许可标识"
  head -n 5 "$f" | grep -q "Adapted from" || err "$f 文件头缺少上游来源注释"
  head -n 5 "$f" | grep -q "Modified by saki-LinkDeck" || err "$f 文件头缺少本项目修改说明"
done

# 4) 通用扫描
#    4a 硬性：声明 SPDX-License-Identifier 的文件，标识值不得为空
#    4b 提示：声明上游来源（Adapted from / Mirrored from）但未写许可标识的文件只告警，
#       上游许可未核清时不得由本项目代为声明，登记到 docs/OPEN_QUESTIONS.md
while IFS= read -r f; do
  head -n 5 "$f" | grep -q "SPDX-License-Identifier:" || continue
  if ! head -n 5 "$f" | grep -Eq "SPDX-License-Identifier:[[:space:]]*[^[:space:]]+"; then
    err "$f 的 SPDX-License-Identifier 为空"
  fi
done < <(find . -path ./.git -prune -o -type f \( -name '*.kt' -o -name '*.kts' -o -name '*.java' -o -name '*.css' -o -name '*.js' -o -name '*.html' -o -name '*.xml' -o -name '*.sh' -o -name '*.properties' \) -print)

while IFS= read -r f; do
  head -n 5 "$f" | grep -Eq "Adapted from|Mirrored from" || continue
  if ! head -n 5 "$f" | grep -Eiq "Apache|MIT|BSD|GPL"; then
    note "$f 声明了上游来源但未写许可标识（上游许可待核清，见 docs/OPEN_QUESTIONS.md）"
  fi
done < <(find . -path ./.git -prune -o -type f \( -name '*.kt' -o -name '*.kts' -o -name '*.java' -o -name '*.css' -o -name '*.js' -o -name '*.html' -o -name '*.xml' \) -print)

# 5) 取自 kit 的源文件必须保留本项目修改说明行（阶段 1 已统一加）
kit_marked=0
while IFS= read -r f; do
  kit_marked=$((kit_marked + 1))
done < <(grep -rl "Modified by saki-LinkDeck" --include='*.kt' . 2>/dev/null | grep -v '^./.git/')
if [ "$kit_marked" -lt 90 ]; then
  err "带 Modified by saki-LinkDeck 标记的源文件只剩 $kit_marked 个（预期 >= 90），疑似文件头被批量删除"
fi

if [ "$fail" -ne 0 ]; then
  echo "许可证文件头检查失败"
  exit 1
fi
echo "许可证文件头检查通过（Apache-2.0 文件 5 个，带修改说明的源文件 $kit_marked 个，待核清来源 $warn 处）"