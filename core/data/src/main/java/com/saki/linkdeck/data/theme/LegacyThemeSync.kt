// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.saki.linkdeck.core.theme.ColorSource
import com.saki.linkdeck.core.theme.ColorSpecVersion
import com.saki.linkdeck.core.theme.DarkMode
import com.saki.linkdeck.core.theme.GlassLevel
import com.saki.linkdeck.core.theme.GlassMode
import com.saki.linkdeck.core.theme.GlassSetting
import com.saki.linkdeck.core.theme.LegacyThemeMapping
import com.saki.linkdeck.core.theme.ThemeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 旧键桥接：M1 之后 ThemeState 是渲染真源，但旧「设置」「调色板」页仍读写
 * SharedPreferences("settings") 里的旧键，因此需要双向同步：
 *  - ThemeState 变化 → 回写旧键（值不同才写）；
 *  - 旧键变化 → 按 key 定向 update ThemeState（幂等，不整表覆盖，避免把「从背景取色」冲掉）。
 */
class LegacyThemeSync(
    private val repository: DataStoreThemeRepository,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val backgroundSeedProvider: () -> Color? = { null },
) {

    private var started = false

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != null) onLegacyKeyChanged(key)
    }

    fun start() {
        if (started) return
        started = true
        prefs.registerOnSharedPreferenceChangeListener(listener)
        scope.launch { repository.state.collect { state -> writeLegacy(state) } }
    }

    private fun writeLegacy(state: ThemeState) {
        val colorMode = LegacyThemeMapping.toLegacyColorMode(
            darkMode = state.darkMode,
            monet = state.color is ColorSource.SystemMonet,
        )
        val keyColor = LegacyThemeMapping.toLegacyKeyColor(state.color, backgroundSeedProvider())
        // 旧页用 PaletteStyle.valueOf 解析，写入前必须归一成合法枚举名。
        val styleName = PaletteStyle.entries
            .firstOrNull { it.name.equals(state.colorSchemeId, ignoreCase = true) }
            ?.name
            ?: PaletteStyle.TonalSpot.name
        val specName = if (state.colorSpec == ColorSpecVersion.SPEC_2025) "SPEC_2025" else "Default"
        val enableBlur = !(state.glass.mode == GlassMode.MANUAL && state.glass.manualLevel == GlassLevel.OFF)

        val editor = prefs.edit()
        var changed = false
        if (prefs.getInt(KEY_COLOR_MODE, Int.MIN_VALUE) != colorMode) {
            editor.putInt(KEY_COLOR_MODE, colorMode)
            changed = true
        }
        if (prefs.getInt(KEY_KEY_COLOR, 0) != keyColor) {
            editor.putInt(KEY_KEY_COLOR, keyColor)
            changed = true
        }
        if (prefs.getString(KEY_COLOR_STYLE, "") != styleName) {
            editor.putString(KEY_COLOR_STYLE, styleName)
            changed = true
        }
        if (prefs.getString(KEY_COLOR_SPEC, "") != specName) {
            editor.putString(KEY_COLOR_SPEC, specName)
            changed = true
        }
        if (prefs.getBoolean(KEY_ENABLE_BLUR, true) != enableBlur) {
            editor.putBoolean(KEY_ENABLE_BLUR, enableBlur)
            changed = true
        }
        if (changed) editor.apply()
    }

    private fun onLegacyKeyChanged(key: String) {
        when (key) {
            KEY_COLOR_MODE -> scope.launch {
                val value = prefs.getInt(KEY_COLOR_MODE, LegacyThemeMapping.MODE_SYSTEM)
                val keyColor = prefs.getInt(KEY_KEY_COLOR, 0)
                repository.update {
                    val darkMode = when (value) {
                        LegacyThemeMapping.MODE_LIGHT, LegacyThemeMapping.MODE_MONET_LIGHT -> DarkMode.LIGHT
                        LegacyThemeMapping.MODE_DARK, LegacyThemeMapping.MODE_MONET_DARK -> DarkMode.DARK
                        LegacyThemeMapping.MODE_DARK_AMOLED -> DarkMode.AMOLED
                        else -> DarkMode.FOLLOW_SYSTEM
                    }
                    val monet = value >= LegacyThemeMapping.MODE_MONET_SYSTEM
                    val nextColor = when {
                        monet -> ColorSource.SystemMonet
                        color is ColorSource.SystemMonet && keyColor != 0 -> ColorSource.Custom(Color(keyColor))
                        else -> color
                    }
                    copy(darkMode = darkMode, color = nextColor)
                }
            }
            KEY_KEY_COLOR -> scope.launch {
                val value = prefs.getInt(KEY_KEY_COLOR, 0)
                repository.update {
                    when {
                        value == 0 -> if (color is ColorSource.Custom) {
                            copy(color = ColorSource.SystemMonet)
                        } else {
                            this
                        }
                        color is ColorSource.Custom || color is ColorSource.SystemMonet ->
                            copy(color = ColorSource.Custom(Color(value)))
                        else -> this
                    }
                }
            }
            KEY_COLOR_STYLE -> scope.launch {
                val value = prefs.getString(KEY_COLOR_STYLE, "").orEmpty()
                repository.update {
                    copy(colorSchemeId = value.ifBlank { ThemeState.DEFAULT_COLOR_SCHEME_ID })
                }
            }
            KEY_COLOR_SPEC -> scope.launch {
                val value = prefs.getString(KEY_COLOR_SPEC, "").orEmpty()
                repository.update {
                    copy(
                        colorSpec = if (value.equals("SPEC_2025", ignoreCase = true)) {
                            ColorSpecVersion.SPEC_2025
                        } else {
                            ColorSpecVersion.DEFAULT
                        }
                    )
                }
            }
            KEY_ENABLE_BLUR -> scope.launch {
                val value = prefs.getBoolean(KEY_ENABLE_BLUR, true)
                repository.update {
                    when {
                        !value -> copy(glass = GlassSetting(GlassMode.MANUAL, GlassLevel.OFF))
                        glass.mode == GlassMode.MANUAL && glass.manualLevel == GlassLevel.OFF ->
                            copy(glass = GlassSetting(GlassMode.MANUAL, GlassLevel.MEDIUM))
                        else -> this
                    }
                }
            }
            KEY_MIUIX_MONET -> scope.launch {
                if (prefs.getString(KEY_UI_MODE, "") != UI_MODE_MIUIX) return@launch
                val value = prefs.getBoolean(KEY_MIUIX_MONET, false)
                val keyColor = prefs.getInt(KEY_KEY_COLOR, 0)
                repository.update {
                    when {
                        value -> copy(color = ColorSource.SystemMonet)
                        color is ColorSource.SystemMonet && keyColor != 0 ->
                            copy(color = ColorSource.Custom(Color(keyColor)))
                        else -> this
                    }
                }
            }
        }
    }

    private companion object {
        const val KEY_COLOR_MODE = "color_mode"
        const val KEY_KEY_COLOR = "key_color"
        const val KEY_COLOR_STYLE = "color_style"
        const val KEY_COLOR_SPEC = "color_spec"
        const val KEY_ENABLE_BLUR = "enable_blur"
        const val KEY_MIUIX_MONET = "miuix_monet"
        const val KEY_UI_MODE = "ui_mode"
        const val UI_MODE_MIUIX = "miuix"
    }
}
