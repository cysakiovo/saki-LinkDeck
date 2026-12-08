// Modified by saki-LinkDeck, 2026-12-08: 新增（M0 占位）
package com.saki.linkdeck.core.theme

import androidx.compose.runtime.Immutable

/**
 * 主题状态（docs/ADR-theme-background.md §2.2）。
 * M0 只放 schemaVersion / glass / darkMode 三个字段作为占位，
 * M1 按 ADR 补全 background / color / colorSchemeId / colorSpec / font / fontScale / shape / autoMask。
 */
@Immutable
data class ThemeState(
    val schemaVersion: Int = SCHEMA_VERSION,
    val background: BackgroundSpec = BackgroundSpec.Solid(BackgroundSpec.DEFAULT_SOLID),
    val glass: GlassSetting = GlassSetting(),
    val color: ColorSource = ColorSource.SystemMonet,
    val colorSchemeId: String = DEFAULT_COLOR_SCHEME_ID,
    val colorSpec: ColorSpecVersion = ColorSpecVersion.DEFAULT,
    val darkMode: DarkMode = DarkMode.FOLLOW_SYSTEM,
    val font: FontSpec = FontSpec.System,
    val fontScale: FontScaleStep = FontScaleStep.DEFAULT,
    val shape: ShapeSpec = ShapeSpec(),
    val autoMask: Boolean = true,
) {
    companion object {
        const val SCHEMA_VERSION = 1
        // 取 materialKolor PaletteStyle 的枚举名（旧设置页用 PaletteStyle.valueOf 解析，写别的字符串会崩）
        const val DEFAULT_COLOR_SCHEME_ID = "TonalSpot"
    }
}

enum class GlassLevel { HIGH, MEDIUM, LOW, OFF }

enum class GlassMode { AUTO, MANUAL }

@Immutable
data class GlassSetting(
    val mode: GlassMode = GlassMode.AUTO,
    val manualLevel: GlassLevel = GlassLevel.MEDIUM,
)

enum class DarkMode { FOLLOW_SYSTEM, LIGHT, DARK, AMOLED }

/**
 * 配色规范版本。ThemeState 不直接持有 materialKolor 类型，
 * 由 :core:ui 的 ThemeBridge 映射为 ColorSpec.SpecVersion。
 */
enum class ColorSpecVersion { DEFAULT, SPEC_2025 }

enum class FontScaleStep(val scale: Float) {
    SMALL(0.9f),
    DEFAULT(1.0f),
    LARGE(1.15f),
    XLARGE(1.3f),
}

/** 字体来源。M1 只启用 System；BuiltIn / Imported 为后续里程碑预留。 */
sealed interface FontSpec {
    data object System : FontSpec
    data class BuiltIn(val id: String) : FontSpec
    data class Imported(val relativePath: String, val displayName: String) : FontSpec
}

@Immutable
data class ShapeSpec(
    val cornerScale: Float = 1f,
    val borderEnabled: Boolean = true,
    val shadowEnabled: Boolean = true,
)
