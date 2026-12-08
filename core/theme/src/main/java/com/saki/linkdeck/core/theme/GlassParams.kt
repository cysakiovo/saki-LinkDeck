// Modified by saki-LinkDeck, 2026-12-08: 新增（M0 占位）
package com.saki.linkdeck.core.theme

import androidx.compose.ui.unit.Dp

/**
 * 液态玻璃渲染参数（docs/ADR-theme-background.md §2.2）。
 * M0 不给默认值，GlassLevelResolver 由 M1 实现。
 */
data class GlassParams(
    val level: GlassLevel,
    val blurSigma: Dp,
    val refractionHeight: Dp,
    val refractionAmount: Dp,
    val chromaticAberration: Float,
    val depthEffect: Boolean,
    val vibrancy: Boolean,
    val innerShadowRadius: Dp,
    val surfaceTintAlpha: Float,
    val borderAlpha: Float,
    val downscaleFactor: Float,
    val blurSampleCount: Int,
)
