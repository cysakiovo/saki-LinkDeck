// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * v0 SharedPreferences("settings") 里的主题相关旧键快照（docs/ADR-theme-background.md §2.4）。
 */
data class LegacyThemeValues(
    val colorModeValue: Int = LegacyThemeMapping.MODE_SYSTEM,
    val keyColor: Int = 0,
    val colorStyle: String = "",
    val colorSpec: String = "",
    val enableBlur: Boolean = true,
)

/**
 * 旧键 ↔ ThemeState 映射。
 *
 * color_mode 取值：SYSTEM 0 / LIGHT 1 / DARK 2 / MONET_SYSTEM 3 / MONET_LIGHT 4 / MONET_DARK 5 / DARK_AMOLED 6。
 */
object LegacyThemeMapping {

    const val MODE_SYSTEM = 0
    const val MODE_LIGHT = 1
    const val MODE_DARK = 2
    const val MODE_MONET_SYSTEM = 3
    const val MODE_MONET_LIGHT = 4
    const val MODE_MONET_DARK = 5
    const val MODE_DARK_AMOLED = 6

    /** v0 → v1 迁移：只改主题相关字段，其余保持 ThemeState 默认。 */
    fun fromLegacy(values: LegacyThemeValues): ThemeState {
        val monet = values.colorModeValue >= MODE_MONET_SYSTEM
        val darkMode = when (values.colorModeValue) {
            MODE_LIGHT, MODE_MONET_LIGHT -> DarkMode.LIGHT
            MODE_DARK, MODE_MONET_DARK -> DarkMode.DARK
            MODE_DARK_AMOLED -> DarkMode.AMOLED
            else -> DarkMode.FOLLOW_SYSTEM
        }
        // 旧版非 Monet 且 key_color == 0 时 Material 实际渲染系统动态色，故仍映射为 SystemMonet。
        val color = when {
            monet -> ColorSource.SystemMonet
            values.keyColor != 0 -> ColorSource.Custom(Color(values.keyColor))
            else -> ColorSource.SystemMonet
        }
        val schemeId = values.colorStyle.ifBlank { ThemeState.DEFAULT_COLOR_SCHEME_ID }
        val spec = if (values.colorSpec.equals("SPEC_2025", ignoreCase = true)) {
            ColorSpecVersion.SPEC_2025
        } else {
            ColorSpecVersion.DEFAULT
        }
        val glass = if (!values.enableBlur) {
            GlassSetting(mode = GlassMode.MANUAL, manualLevel = GlassLevel.OFF)
        } else {
            GlassSetting()
        }
        return ThemeState(
            color = color,
            colorSchemeId = schemeId,
            colorSpec = spec,
            darkMode = darkMode,
            glass = glass,
        )
    }

    /** ThemeState → 旧 color_mode（供旧设置页与 ThemeBridge 使用）。 */
    fun toLegacyColorMode(darkMode: DarkMode, monet: Boolean): Int = when (darkMode) {
        DarkMode.FOLLOW_SYSTEM -> if (monet) MODE_MONET_SYSTEM else MODE_SYSTEM
        DarkMode.LIGHT -> if (monet) MODE_MONET_LIGHT else MODE_LIGHT
        DarkMode.DARK -> if (monet) MODE_MONET_DARK else MODE_DARK
        DarkMode.AMOLED -> if (monet) MODE_MONET_DARK else MODE_DARK_AMOLED
    }

    /** ThemeState → 旧 key_color（0 表示系统动态色）。backgroundSeed 为空表示尚未取色。 */
    fun toLegacyKeyColor(color: ColorSource, backgroundSeed: Color?): Int = when (color) {
        ColorSource.SystemMonet -> 0
        ColorSource.FromBackground -> backgroundSeed?.toArgb() ?: 0
        is ColorSource.Custom -> color.seed.toArgb()
        is ColorSource.BuiltIn -> BuiltInSchemes.seedOf(color.schemeId).toArgb()
    }
}
