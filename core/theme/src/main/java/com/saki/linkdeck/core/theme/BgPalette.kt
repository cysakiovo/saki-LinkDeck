// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * 背景图取色结果（docs/ADR-theme-background.md §2.3 / §3.5）。
 * luminance < 0 表示未取色（Unspecified）。
 */
@Immutable
data class BgPalette(
    val dominant: Color,
    val seed: Color,
    val luminance: Float,
    val isDark: Boolean,
) {
    val isSpecified: Boolean
        get() = luminance >= 0f

    companion object {
        val Unspecified = BgPalette(
            dominant = Color.Transparent,
            seed = Color(0xFF6750A4),
            luminance = -1f,
            isDark = true,
        )
    }
}
