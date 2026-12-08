// Modified by saki-LinkDeck, 2026-12-08: 新增（M0 占位）
package com.saki.linkdeck.core.theme

import androidx.compose.runtime.Immutable

/**
 * 主题状态。M0 只放 schemaVersion / glass / darkMode 三个字段作为占位，
 * M1 按 docs/ADR-theme-background.md §2.2 补全 background / color / font / fontScale / shape。
 */
@Immutable
data class ThemeState(
    val schemaVersion: Int = SCHEMA_VERSION,
    val glass: GlassSetting = GlassSetting(),
    val darkMode: DarkMode = DarkMode.FOLLOW_SYSTEM,
) {
    companion object {
        const val SCHEMA_VERSION = 1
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
