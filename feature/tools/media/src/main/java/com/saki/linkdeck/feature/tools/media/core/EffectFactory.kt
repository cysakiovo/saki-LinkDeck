// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import android.graphics.Color
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.SpeedParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.DefaultGainProvider
import androidx.media3.common.audio.GainProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.GlMatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.Effects

/** EditSpec → Media3 MediaItem / Effects 的唯一翻译点。 */
@OptIn(markerClass = [UnstableApi::class])
object EffectFactory {

    const val WATERMARK_BACKGROUND_ALPHA = 110

    fun buildMediaItem(uri: Uri, range: TimeRange): MediaItem {
        val builder = MediaItem.Builder().setUri(uri)
        if (!range.isFull) {
            val clipping = MediaItem.ClippingConfiguration.Builder()
            if (range.startMs > 0L) {
                clipping.setStartPositionMs(range.startMs)
            }
            if (range.endMs > 0L) {
                clipping.setEndPositionMs(range.endMs)
            }
            builder.setClippingConfiguration(clipping.build())
        }
        return builder.build()
    }

    fun constantSpeedProvider(speed: Float): SpeedProvider = object : SpeedProvider {
        override fun getSpeed(timeUs: Long): Float = speed
        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
    }

    fun speedParameters(speed: Float, maintainPitch: Boolean = true): SpeedParameters =
        SpeedParameters(constantSpeedProvider(speed), maintainPitch)

    fun audioProcessors(spec: EditSpec): List<AudioProcessor> {
        if (spec.mute || spec.removeAudio) {
            return emptyList()
        }
        if (spec.volume == 1f) {
            return emptyList()
        }
        val gain = DefaultGainProvider.Builder(spec.volume.coerceIn(0f, 4f)).build()
        return listOf(GainProcessor(gain))
    }

    fun videoEffects(spec: EditSpec, outputWidth: Int, outputHeight: Int): List<Effect> {
        val effects = ArrayList<Effect>()
        if (!spec.crop.isFull) {
            val ndc = GeometryMath.cropToNdc(spec.crop)
            effects.add(Crop(ndc[0], ndc[1], ndc[2], ndc[3]))
        }
        if (spec.rotationQuarterTurns != 0 || spec.flipHorizontal || spec.flipVertical) {
            val scaleX = if (spec.flipHorizontal) -1f else 1f
            val scaleY = if (spec.flipVertical) -1f else 1f
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(scaleX, scaleY)
                    .setRotationDegrees(GeometryMath.rotationDegrees(spec.rotationQuarterTurns))
                    .build(),
            )
        }
        if (spec.targetHeight > 0) {
            effects.add(Presentation.createForHeight(GeometryMath.even(spec.targetHeight)))
        }
        if (!spec.color.isIdentity) {
            effects.add(ColorMatrixTransformation(ColorMatrix.build(spec.color)))
        }
        if (spec.watermark.enabled) {
            val overlay = buildWatermark(spec.watermark, outputWidth, outputHeight)
            if (overlay != null) {
                effects.add(OverlayEffect(listOf(overlay)))
            }
        }
        return effects
    }

    fun buildEffects(spec: EditSpec, outputWidth: Int, outputHeight: Int): Effects =
        Effects(audioProcessors(spec), videoEffects(spec, outputWidth, outputHeight))

    private fun buildWatermark(
        spec: WatermarkSpec,
        outputWidth: Int,
        outputHeight: Int,
    ): TextOverlay? {
        if (!spec.enabled) {
            return null
        }
        val text = SpannableString(spec.text)
        text.setSpan(
            ForegroundColorSpan(Color.WHITE),
            0,
            text.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        text.setSpan(
            BackgroundColorSpan(Color.argb(WATERMARK_BACKGROUND_ALPHA, 0, 0, 0)),
            0,
            text.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        val naturalWidth = approximateTextWidth(spec.text)
        val scale = WatermarkLayout.scale(spec.sizeFraction, outputHeight, naturalWidth, outputWidth)
        val anchors = WatermarkLayout.anchors(spec.position)
        val settings = StaticOverlaySettings.Builder()
            .setScale(scale, scale)
            .setAlphaScale(spec.opacity.coerceIn(0.05f, 1f))
            .setBackgroundFrameAnchor(anchors[0], anchors[1])
            .setOverlayFrameAnchor(anchors[2], anchors[3])
            .build()
        return TextOverlay.createStaticTextOverlay(text, settings)
    }

    /** 按 TextOverlay 的 100px 字号估算自然宽度，用于把水印夹在输出宽度以内。 */
    private fun approximateTextWidth(text: String): Float {
        val painter = TextPaint()
        painter.textSize = WatermarkLayout.TEXT_SIZE_PIXELS
        return painter.measureText(text)
    }

    /** 自定义调色效果：直接给出列主序 4x4 矩阵。 */
    class ColorMatrixTransformation(private val matrix: FloatArray) : GlMatrixTransformation {
        override fun getGlMatrixArray(presentationTimeUs: Long): FloatArray = matrix
    }
}
