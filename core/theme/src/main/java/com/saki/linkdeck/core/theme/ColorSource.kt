// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * 配色来源（docs/ADR-theme-background.md §2.2）。
 */
@Immutable
sealed interface ColorSource {

    /** 系统动态色（Material You / Miuix Monet）。 */
    @Immutable
    data object SystemMonet : ColorSource

    /** 从背景图取色作为种子。 */
    @Immutable
    data object FromBackground : ColorSource

    /** 用户自选主色。 */
    @Immutable
    data class Custom(val seed: Color) : ColorSource

    /** 内置配色方案。 */
    @Immutable
    data class BuiltIn(val schemeId: String) : ColorSource
}

/**
 * 内置配色方案表（15 个种子色，与 :core:ui 的 keyColorOptions 一致）。
 */
object BuiltInSchemes {

    data class Scheme(val id: String, val seed: Color)

    val DEFAULT_SEED = Color(0xFF6750A4)

    val ALL: List<Scheme> = listOf(
        Scheme("red", Color(0xFFF44336)),
        Scheme("pink", Color(0xFFE91E63)),
        Scheme("purple", Color(0xFF9C27B0)),
        Scheme("deep_purple", Color(0xFF673AB7)),
        Scheme("indigo", Color(0xFF3F51B5)),
        Scheme("blue", Color(0xFF2196F3)),
        Scheme("cyan", Color(0xFF00BCD4)),
        Scheme("teal", Color(0xFF009688)),
        Scheme("green", Color(0xFF4FAF50)),
        Scheme("yellow", Color(0xFFFFEB3B)),
        Scheme("amber", Color(0xFFFFC107)),
        Scheme("orange", Color(0xFFFF9800)),
        Scheme("brown", Color(0xFF795548)),
        Scheme("blue_grey", Color(0xFF607D8B)),
        Scheme("sakura", Color(0xFFFF9CA8)),
    )

    val DEFAULT_ID: String = ALL.first().id

    fun seedOf(id: String): Color = ALL.firstOrNull { it.id == id }?.seed ?: DEFAULT_SEED
}
