// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

/**
 * 共享编辑参数模型：所有媒体工具（A01–A11）共用同一份规格，
 * 由 MediaToolEngine 统一翻译成 Media3 的 EditedMediaItem / Effects。
 */
data class TimeRange(
    val startMs: Long = 0L,
    val endMs: Long = END_UNSET,
) {
    val isFull: Boolean get() = startMs <= 0L && endMs <= 0L

    companion object {
        const val END_UNSET: Long = -1L
        val FULL = TimeRange(0L, END_UNSET)
    }
}

/** 归一化裁切矩形（0..1，左上为原点）。 */
data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val isFull: Boolean get() = left <= 0f && top <= 0f && right >= 1f && bottom >= 1f
    val widthFraction: Float get() = (right - left).coerceAtLeast(0f)
    val heightFraction: Float get() = (bottom - top).coerceAtLeast(0f)
}

enum class WatermarkPosition { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER }

data class WatermarkSpec(
    val text: String = "",
    val position: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
    val sizeFraction: Float = 0.06f,
    val opacity: Float = 0.8f,
) {
    val enabled: Boolean get() = text.isNotBlank()
}

data class ColorSpec(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val hueDegrees: Float = 0f,
) {
    val isIdentity: Boolean
        get() = brightness == 0f && contrast == 1f && saturation == 1f && hueDegrees == 0f
}

data class EditSpec(
    val timeRange: TimeRange = TimeRange.FULL,
    val crop: CropRect = CropRect(),
    val rotationQuarterTurns: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val targetHeight: Int = 0,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val mute: Boolean = false,
    val watermark: WatermarkSpec = WatermarkSpec(),
    val color: ColorSpec = ColorSpec(),
    val removeVideo: Boolean = false,
    val removeAudio: Boolean = false,
    val exactTrim: Boolean = false,
) {
    val hasVideoEffect: Boolean
        get() = !crop.isFull || rotationQuarterTurns != 0 || flipHorizontal || flipVertical ||
            targetHeight > 0 || watermark.enabled || !color.isIdentity

    val hasAudioEffect: Boolean
        get() = mute || removeAudio || volume != 1f || speed != 1f

    val hasSpeedChange: Boolean get() = speed != 1f

    companion object {
        val DEFAULT = EditSpec()
    }
}
