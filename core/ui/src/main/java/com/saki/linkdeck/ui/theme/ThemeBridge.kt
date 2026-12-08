// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.theme

import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.saki.linkdeck.core.theme.BgPalette
import com.saki.linkdeck.core.theme.ColorSource
import com.saki.linkdeck.core.theme.ColorSpecVersion
import com.saki.linkdeck.core.theme.LegacyThemeMapping
import com.saki.linkdeck.core.theme.ThemeState

/**
 * ThemeState → 旧 AppSettings 桥接（M1）。
 *
 * M1 起 ThemeState 是主题真源，但 MaterialTemplateTheme / MiuixTemplateTheme 仍吃旧 AppSettings。
 * 这里把新状态派生为旧结构，两套主题实现不需要改动。
 */
object ThemeBridge {

    fun appSettings(state: ThemeState, palette: BgPalette): AppSettings {
        val monet = when (state.color) {
            ColorSource.SystemMonet, ColorSource.FromBackground -> true
            is ColorSource.Custom, is ColorSource.BuiltIn -> false
        }
        val keyColor = LegacyThemeMapping.toLegacyKeyColor(
            color = state.color,
            backgroundSeed = if (palette.isSpecified) palette.seed else null,
        )
        val colorMode = ColorMode.fromValue(LegacyThemeMapping.toLegacyColorMode(state.darkMode, monet))
        val paletteStyle = runCatching { PaletteStyle.valueOf(state.colorSchemeId) }
            .getOrDefault(PaletteStyle.TonalSpot)
        val colorSpec = if (state.colorSpec == ColorSpecVersion.SPEC_2025) {
            ColorSpec.SpecVersion.SPEC_2025
        } else {
            ColorSpec.SpecVersion.Default
        }
        return AppSettings(
            colorMode = colorMode,
            keyColor = keyColor,
            paletteStyle = paletteStyle,
            colorSpec = colorSpec,
        )
    }
}
