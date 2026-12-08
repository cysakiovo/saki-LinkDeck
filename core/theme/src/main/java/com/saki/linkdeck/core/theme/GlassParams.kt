// Modified by saki-LinkDeck, 2026-12-08: 新增（M0 占位）
package com.saki.linkdeck.core.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 液态玻璃渲染参数（docs/ADR-theme-background.md §2.2 / §4.1）。
 * M0 不给默认值，GlassLevelResolver 由 M1 实现；四档常量见 companion。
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
) {
    /** 仅高/中档走 layerBackdrop；低/关档退化为纯色（§4.1「是否走 layerBackdrop」）。 */
    val usesBackdrop: Boolean
        get() = level == GlassLevel.HIGH || level == GlassLevel.MEDIUM

    companion object {
        /** 高：折射 + 模糊（即 M0 现状参数）。 */
        val HIGH = GlassParams(
            level = GlassLevel.HIGH,
            blurSigma = 4.dp,
            refractionHeight = 24.dp,
            refractionAmount = 24.dp,
            chromaticAberration = 0.5f,
            depthEffect = true,
            vibrancy = true,
            innerShadowRadius = 8.dp,
            surfaceTintAlpha = 0.10f,
            borderAlpha = 0f,
            downscaleFactor = 1f,
            blurSampleCount = 0,
        )

        /** 中：仅模糊。 */
        val MEDIUM = GlassParams(
            level = GlassLevel.MEDIUM,
            blurSigma = 8.dp,
            refractionHeight = 0.dp,
            refractionAmount = 0.dp,
            chromaticAberration = 0f,
            depthEffect = false,
            vibrancy = true,
            innerShadowRadius = 4.dp,
            surfaceTintAlpha = 0.35f,
            borderAlpha = 0f,
            downscaleFactor = 1f,
            blurSampleCount = 0,
        )

        /** 低：半透明纯色 + 1dp 描边。 */
        val LOW = GlassParams(
            level = GlassLevel.LOW,
            blurSigma = 0.dp,
            refractionHeight = 0.dp,
            refractionAmount = 0.dp,
            chromaticAberration = 0f,
            depthEffect = false,
            vibrancy = false,
            innerShadowRadius = 0.dp,
            surfaceTintAlpha = 0.72f,
            borderAlpha = 0.18f,
            downscaleFactor = 1f,
            blurSampleCount = 0,
        )

        /** 关：不透明纯色，无任何模糊/透镜效果。 */
        val OFF = GlassParams(
            level = GlassLevel.OFF,
            blurSigma = 0.dp,
            refractionHeight = 0.dp,
            refractionAmount = 0.dp,
            chromaticAberration = 0f,
            depthEffect = false,
            vibrancy = false,
            innerShadowRadius = 0.dp,
            surfaceTintAlpha = 1.0f,
            borderAlpha = 0f,
            downscaleFactor = 1f,
            blurSampleCount = 0,
        )

        fun of(level: GlassLevel): GlassParams = when (level) {
            GlassLevel.HIGH -> HIGH
            GlassLevel.MEDIUM -> MEDIUM
            GlassLevel.LOW -> LOW
            GlassLevel.OFF -> OFF
        }
    }
}
