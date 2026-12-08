// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.saki.linkdeck.core.theme.BackgroundSpec
import com.saki.linkdeck.core.theme.ColorSource
import com.saki.linkdeck.core.theme.ColorSpecVersion
import com.saki.linkdeck.core.theme.DarkMode
import com.saki.linkdeck.core.theme.FontScaleStep
import com.saki.linkdeck.core.theme.FontSpec
import com.saki.linkdeck.core.theme.GlassLevel
import com.saki.linkdeck.core.theme.GlassMode
import com.saki.linkdeck.core.theme.GlassSetting
import com.saki.linkdeck.core.theme.ImageSource
import com.saki.linkdeck.core.theme.ShapeSpec
import com.saki.linkdeck.core.theme.ThemeState
import java.util.Locale

/**
 * DataStore 键与 ThemeState 的读写（docs/ADR-theme-background.md §2.4）。
 *
 * 写入只覆盖「当前背景类型」自己的键：切换背景类型时另一类型上次设置仍留在存储里（§6）。
 * device_capability 由 [DataStoreThemeRepository] 单独维护，不随 ThemeState 写。
 */
/** 三种背景类型各自上次保存的设置（docs/ADR-theme-background.md §6：切换类型保留另一类型上次设置）。 */
data class StoredBackgrounds(
    val solid: BackgroundSpec.Solid,
    val gradient: BackgroundSpec.Gradient,
    val image: BackgroundSpec.Image?,
)

internal object ThemeKeys {

    const val TYPE_SOLID = "solid"
    const val TYPE_GRADIENT = "gradient"
    const val TYPE_IMAGE = "image"

    const val KIND_LOCAL = "local"
    const val KIND_SAF = "saf"
    const val KIND_BUILTIN = "builtin"

    const val SOURCE_SYSTEM_MONET = "system_monet"
    const val SOURCE_FROM_BACKGROUND = "from_background"
    const val SOURCE_CUSTOM = "custom"
    const val SOURCE_BUILTIN = "builtin"

    const val FONT_SYSTEM = "system"
    const val FONT_BUILTIN = "builtin"
    const val FONT_IMPORTED = "imported"

    const val SPEC_DEFAULT = "default"
    const val SPEC_2025 = "spec_2025"

    const val DEFAULT_SOLID_ARGB = 0xFF101418.toInt()
    const val DEFAULT_SEED_ARGB = 0xFF6750A4.toInt()
    const val DEFAULT_GRADIENT_ANGLE = 135f

    val SCHEMA_VERSION = intPreferencesKey("schema_version")

    val BG_TYPE = stringPreferencesKey("bg_type")
    val BG_SOLID_COLOR = intPreferencesKey("bg_solid_color")
    val BG_GRADIENT_COLORS = stringPreferencesKey("bg_gradient_colors")
    val BG_GRADIENT_ANGLE = floatPreferencesKey("bg_gradient_angle")
    val BG_IMAGE_KIND = stringPreferencesKey("bg_image_kind")
    val BG_IMAGE_VALUE = stringPreferencesKey("bg_image_value")
    val BG_BLUR_RADIUS = floatPreferencesKey("bg_blur_radius")
    val BG_DIM = floatPreferencesKey("bg_dim")
    val BG_BRIGHTNESS = floatPreferencesKey("bg_brightness")
    val BG_SATURATION = floatPreferencesKey("bg_saturation")
    val BG_SCALE = floatPreferencesKey("bg_scale")
    val BG_FOCUS_X = floatPreferencesKey("bg_focus_x")
    val BG_FOCUS_Y = floatPreferencesKey("bg_focus_y")
    val BG_AUTO_MASK = booleanPreferencesKey("bg_auto_mask")

    val GLASS_MODE = stringPreferencesKey("glass_mode")
    val GLASS_LEVEL = stringPreferencesKey("glass_level")

    val COLOR_SOURCE = stringPreferencesKey("color_source")
    val COLOR_SEED = intPreferencesKey("color_seed")
    val COLOR_BUILTIN_ID = stringPreferencesKey("color_builtin_id")
    val COLOR_SCHEME_ID = stringPreferencesKey("color_scheme_id")
    val COLOR_SPEC = stringPreferencesKey("color_spec")

    val DARK_MODE = stringPreferencesKey("dark_mode")

    val FONT_KIND = stringPreferencesKey("font_kind")
    val FONT_VALUE = stringPreferencesKey("font_value")
    val FONT_SCALE_STEP = stringPreferencesKey("font_scale_step")

    val SHAPE_CORNER_SCALE = floatPreferencesKey("shape_corner_scale")
    val SHAPE_BORDER = booleanPreferencesKey("shape_border")
    val SHAPE_SHADOW = booleanPreferencesKey("shape_shadow")

    val DEVICE_CAPABILITY = stringPreferencesKey("device_capability")

    fun read(prefs: Preferences): ThemeState = ThemeState(
        schemaVersion = prefs[SCHEMA_VERSION] ?: ThemeState.SCHEMA_VERSION,
        background = readBackground(prefs),
        glass = GlassSetting(
            mode = enumOrDefault(prefs[GLASS_MODE], GlassMode.AUTO),
            manualLevel = enumOrDefault(prefs[GLASS_LEVEL], GlassLevel.MEDIUM),
        ),
        color = readColorSource(prefs),
        colorSchemeId = prefs[COLOR_SCHEME_ID]?.takeIf { it.isNotBlank() } ?: ThemeState.DEFAULT_COLOR_SCHEME_ID,
        colorSpec = enumOrDefault(prefs[COLOR_SPEC], ColorSpecVersion.DEFAULT),
        darkMode = enumOrDefault(prefs[DARK_MODE], DarkMode.FOLLOW_SYSTEM),
        font = readFont(prefs),
        fontScale = enumOrDefault(prefs[FONT_SCALE_STEP], FontScaleStep.DEFAULT),
        shape = ShapeSpec(
            cornerScale = (prefs[SHAPE_CORNER_SCALE] ?: 1f).coerceIn(0.5f, 2f),
            borderEnabled = prefs[SHAPE_BORDER] ?: true,
            shadowEnabled = prefs[SHAPE_SHADOW] ?: true,
        ),
        autoMask = prefs[BG_AUTO_MASK] ?: true,
    )

    fun write(prefs: MutablePreferences, state: ThemeState) {
        prefs[SCHEMA_VERSION] = ThemeState.SCHEMA_VERSION
        when (val background = state.background) {
            is BackgroundSpec.Solid -> {
                prefs[BG_TYPE] = TYPE_SOLID
                prefs[BG_SOLID_COLOR] = background.color.toArgbInt()
            }
            is BackgroundSpec.Gradient -> {
                prefs[BG_TYPE] = TYPE_GRADIENT
                prefs[BG_GRADIENT_COLORS] = background.colors.joinToString(",") { toHex(it) }
                prefs[BG_GRADIENT_ANGLE] = background.angleDeg
            }
            is BackgroundSpec.Image -> {
                prefs[BG_TYPE] = TYPE_IMAGE
                when (val source = background.source) {
                    is ImageSource.LocalFile -> {
                        prefs[BG_IMAGE_KIND] = KIND_LOCAL
                        prefs[BG_IMAGE_VALUE] = source.relativePath
                    }
                    is ImageSource.SafUri -> {
                        prefs[BG_IMAGE_KIND] = KIND_SAF
                        prefs[BG_IMAGE_VALUE] = source.uri
                    }
                    is ImageSource.BuiltIn -> {
                        prefs[BG_IMAGE_KIND] = KIND_BUILTIN
                        prefs[BG_IMAGE_VALUE] = source.assetName
                    }
                }
                prefs[BG_BLUR_RADIUS] = background.blurRadius.value
                prefs[BG_DIM] = background.dim
                prefs[BG_BRIGHTNESS] = background.brightness
                prefs[BG_SATURATION] = background.saturation
                prefs[BG_SCALE] = background.scale
                prefs[BG_FOCUS_X] = background.focusX
                prefs[BG_FOCUS_Y] = background.focusY
            }
        }
        prefs[GLASS_MODE] = state.glass.mode.name.lowercase(Locale.US)
        prefs[GLASS_LEVEL] = state.glass.manualLevel.name.lowercase(Locale.US)
        when (val color = state.color) {
            ColorSource.SystemMonet -> prefs[COLOR_SOURCE] = SOURCE_SYSTEM_MONET
            ColorSource.FromBackground -> prefs[COLOR_SOURCE] = SOURCE_FROM_BACKGROUND
            is ColorSource.Custom -> {
                prefs[COLOR_SOURCE] = SOURCE_CUSTOM
                prefs[COLOR_SEED] = color.seed.toArgbInt()
            }
            is ColorSource.BuiltIn -> {
                prefs[COLOR_SOURCE] = SOURCE_BUILTIN
                prefs[COLOR_BUILTIN_ID] = color.schemeId
            }
        }
        prefs[COLOR_SCHEME_ID] = state.colorSchemeId
        prefs[COLOR_SPEC] = if (state.colorSpec == ColorSpecVersion.SPEC_2025) SPEC_2025 else SPEC_DEFAULT
        prefs[DARK_MODE] = state.darkMode.name.lowercase(Locale.US)
        when (val font = state.font) {
            FontSpec.System -> prefs[FONT_KIND] = FONT_SYSTEM
            is FontSpec.BuiltIn -> {
                prefs[FONT_KIND] = FONT_BUILTIN
                prefs[FONT_VALUE] = font.id
            }
            is FontSpec.Imported -> {
                prefs[FONT_KIND] = FONT_IMPORTED
                prefs[FONT_VALUE] = font.relativePath
            }
        }
        prefs[FONT_SCALE_STEP] = state.fontScale.name.lowercase(Locale.US)
        prefs[SHAPE_CORNER_SCALE] = state.shape.cornerScale
        prefs[SHAPE_BORDER] = state.shape.borderEnabled
        prefs[SHAPE_SHADOW] = state.shape.shadowEnabled
        prefs[BG_AUTO_MASK] = state.autoMask
    }

    /** 三种背景类型各自上次保存的设置（与当前 bg_type 无关），供个性化页切换类型时恢复。 */
    fun readStoredBackgrounds(prefs: Preferences): StoredBackgrounds = StoredBackgrounds(
        solid = BackgroundSpec.Solid(readSolidColor(prefs)),
        gradient = readStoredGradient(prefs),
        image = readStoredImage(prefs),
    )

    private fun readBackground(prefs: Preferences): BackgroundSpec = when (prefs[BG_TYPE]) {
        TYPE_GRADIENT -> readStoredGradient(prefs)
        TYPE_IMAGE -> readStoredImage(prefs) ?: BackgroundSpec.Solid(readSolidColor(prefs))
        else -> BackgroundSpec.Solid(readSolidColor(prefs))
    }

    private fun readStoredGradient(prefs: Preferences): BackgroundSpec.Gradient = BackgroundSpec.Gradient(
        colors = parseColors(prefs[BG_GRADIENT_COLORS]) ?: BackgroundSpec.PRESETS.first().colors,
        angleDeg = prefs[BG_GRADIENT_ANGLE] ?: DEFAULT_GRADIENT_ANGLE,
    )

    private fun readStoredImage(prefs: Preferences): BackgroundSpec.Image? {
        val value = prefs[BG_IMAGE_VALUE].orEmpty()
        val source = when (prefs[BG_IMAGE_KIND]) {
            KIND_LOCAL -> value.takeIf { it.isNotBlank() }?.let { ImageSource.LocalFile(it) }
            KIND_SAF -> value.takeIf { it.isNotBlank() }?.let { ImageSource.SafUri(it) }
            KIND_BUILTIN -> value.takeIf { it.isNotBlank() }?.let { ImageSource.BuiltIn(it) }
            else -> null
        } ?: return null
        return BackgroundSpec.Image(
            source = source,
            blurRadius = (prefs[BG_BLUR_RADIUS] ?: 0f).coerceIn(0f, 40f).dp,
            dim = (prefs[BG_DIM] ?: 0f).coerceIn(0f, 1f),
            brightness = (prefs[BG_BRIGHTNESS] ?: 0f).coerceIn(-0.5f, 0.5f),
            saturation = (prefs[BG_SATURATION] ?: 0f).coerceIn(-0.5f, 0.5f),
            scale = (prefs[BG_SCALE] ?: 1f).coerceIn(1f, 3f),
            focusX = (prefs[BG_FOCUS_X] ?: 0.5f).coerceIn(0f, 1f),
            focusY = (prefs[BG_FOCUS_Y] ?: 0.5f).coerceIn(0f, 1f),
        )
    }

    /** 纯 Kotlin 的 ARGB 转换（不依赖 android.graphics，JVM 单测可直接运行）。 */
    private fun Color.toArgbInt(): Int {
        val a = (alpha * 255f + 0.5f).toInt() and 0xFF
        val r = (red * 255f + 0.5f).toInt() and 0xFF
        val g = (green * 255f + 0.5f).toInt() and 0xFF
        val b = (blue * 255f + 0.5f).toInt() and 0xFF
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun readSolidColor(prefs: Preferences): Color =
        Color(prefs[BG_SOLID_COLOR] ?: DEFAULT_SOLID_ARGB)

    private fun readColorSource(prefs: Preferences): ColorSource = when (prefs[COLOR_SOURCE]) {
        SOURCE_FROM_BACKGROUND -> ColorSource.FromBackground
        SOURCE_CUSTOM -> ColorSource.Custom(Color(prefs[COLOR_SEED] ?: DEFAULT_SEED_ARGB))
        SOURCE_BUILTIN -> ColorSource.BuiltIn(
            prefs[COLOR_BUILTIN_ID]?.takeIf { it.isNotBlank() } ?: com.saki.linkdeck.core.theme.BuiltInSchemes.DEFAULT_ID
        )
        else -> ColorSource.SystemMonet
    }

    private fun readFont(prefs: Preferences): FontSpec = when (prefs[FONT_KIND]) {
        FONT_BUILTIN -> prefs[FONT_VALUE]?.takeIf { it.isNotBlank() }?.let { FontSpec.BuiltIn(it) } ?: FontSpec.System
        FONT_IMPORTED -> prefs[FONT_VALUE]?.takeIf { it.isNotBlank() }?.let {
            FontSpec.Imported(relativePath = it, displayName = it.substringAfterLast('/'))
        } ?: FontSpec.System
        else -> FontSpec.System
    }

    private inline fun <reified E : Enum<E>> enumOrDefault(raw: String?, fallback: E): E {
        if (raw.isNullOrBlank()) return fallback
        return enumValues<E>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }

    private fun toHex(color: Color): String = String.format(Locale.US, "0x%08X", color.toArgbInt())

    private fun parseColors(raw: String?): List<Color>? {
        if (raw.isNullOrBlank()) return null
        val colors = raw.split(",").mapNotNull { token ->
            val text = token.trim().removePrefix("0x").removePrefix("0X").removePrefix("#")
            text.toLongOrNull(16)?.toInt()?.let { Color(it) }
        }
        return colors.takeIf { it.isNotEmpty() }
    }
}
