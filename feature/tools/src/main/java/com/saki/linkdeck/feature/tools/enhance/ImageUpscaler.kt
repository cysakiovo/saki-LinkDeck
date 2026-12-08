// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.saki.linkdeck.enhance.EnhanceException
import com.saki.linkdeck.enhance.EnhanceNative
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A13 单张图片超分通路：解码（含 EXIF 旋转）→ 原生 Real-ESRGAN → Bitmap。
 * 原生接口收发 RGB 3 通道 packed 的 direct ByteBuffer，这里按 128 行 strip 读写压低峰值内存。
 */
object ImageUpscaler {

    /** 原生侧输入单边上限：kMaxUpscaleSide / kUpscaleFactor = 8192 / 4。 */
    const val MAX_INPUT_SIDE = 2048

    /** 原生侧输出单边上限（kMaxUpscaleSide）。 */
    const val MAX_OUTPUT_SIDE = 8192

    /** 与视频管线保持一致的放大倍数。 */
    val SUPPORTED_SCALES = listOf(1.5f, 2f)

    private const val STRIP_ROWS = 128

    data class Result(
        val bitmap: Bitmap,
        val srcWidth: Int,
        val srcHeight: Int,
        val outWidth: Int,
        val outHeight: Int,
        val elapsedMs: Long
    )

    suspend fun decode(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        } catch (t: Throwable) {
            throw EnhanceException("图片读取失败：" + (t.message ?: t.javaClass.simpleName), -1, t)
        }
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) throw EnhanceException("无法解析图片尺寸")
        var sample = 1
        while (max(rawW, rawH) / sample > MAX_INPUT_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = try {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (t: Throwable) {
            throw EnhanceException("图片解码失败：" + (t.message ?: t.javaClass.simpleName), -1, t)
        } ?: throw EnhanceException("图片解码失败")
        val degrees = readOrientation(resolver, uri)
        if (degrees != 0) {
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) {
                bitmap.recycle()
                bitmap = rotated
            }
        }
        val longest = max(bitmap.width, bitmap.height)
        if (longest > MAX_INPUT_SIDE) {
            val k = MAX_INPUT_SIDE.toFloat() / longest.toFloat()
            val w = (bitmap.width * k).roundToInt().coerceAtLeast(1)
            val h = (bitmap.height * k).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
            if (scaled !== bitmap) {
                bitmap.recycle()
                bitmap = scaled
            }
        }
        bitmap
    }

    suspend fun upscale(context: Context, source: Bitmap, scale: Float): Result = withContext(Dispatchers.Default) {
        if (!SUPPORTED_SCALES.contains(scale)) throw EnhanceException("不支持的放大倍数：" + scale)
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) throw EnhanceException("输入图片为空")
        if (max(w, h) > MAX_INPUT_SIDE) throw EnhanceException("输入单边超过 " + MAX_INPUT_SIDE + " 像素上限")
        val outW = (w * scale).roundToInt().coerceAtLeast(1)
        val outH = (h * scale).roundToInt().coerceAtLeast(1)
        if (max(outW, outH) > MAX_OUTPUT_SIDE) throw EnhanceException("输出单边超过 " + MAX_OUTPUT_SIDE + " 像素上限")
        if (!fitsUpscaleBudget(w, h, scale, EnhanceBudget.current(context))) {
            val peakMb = upscalePeakBytes(w, h, scale) / (1024L * 1024L)
            throw EnhanceException("图片过大，超出当前内存预算（预计峰值 " + peakMb + " MB）")
        }

        if (!EnhanceNative.init()) throw EnhanceException(EnhanceNative.lastError() ?: "原生增强库不可用")
        EnhanceSettings.applyToNative(context)
        val root = ModelStore.root(context)
        val subdir = EnhanceNative.UPSCALE_SUBDIR
        if (!ModelStore.modelFilesReady(root, subdir)) throw EnhanceException("需要先下载模型")
        val attempts = EnhanceNative.loadModelAttempts(
            ModelStore.nativeModelDirCandidates(root, subdir),
            EnhanceNative.vulkanCompiledSafe()
        )
        var loaded = false
        for (attempt in attempts) {
            EnhanceNative.releaseSafe(EnhanceNative.KIND_UPSCALE)
            if (EnhanceNative.loadModelSafe(EnhanceNative.KIND_UPSCALE, attempt.modelDir, attempt.useVulkan)) {
                loaded = true
                break
            }
        }
        if (!loaded) throw EnhanceException("超分模型加载失败：" + (EnhanceNative.lastError() ?: "未知错误"))

        val started = System.currentTimeMillis()
        try {
            val src = ByteBuffer.allocateDirect(w * h * 3)
            fillRgb(source, src, w, h)
            val out = ByteBuffer.allocateDirect(outW * outH * 3)
            val ok = EnhanceNative.upscaleSafe(src, w, h, scale, out)
            if (!ok) throw EnhanceException("超分失败：" + (EnhanceNative.lastError() ?: "原生层返回 false"))
            val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            out.rewind()
            var y = 0
            while (y < outH) {
                val rows = min(STRIP_ROWS, outH - y)
                val strip = IntArray(rows * outW)
                var i = 0
                for (r in 0 until rows) {
                    for (x in 0 until outW) {
                        val rr = out.get().toInt() and 0xFF
                        val gg = out.get().toInt() and 0xFF
                        val bb = out.get().toInt() and 0xFF
                        strip[i++] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
                    }
                }
                result.setPixels(strip, 0, outW, 0, y, outW, rows)
                y += rows
            }
            Result(result, w, h, outW, outH, System.currentTimeMillis() - started)
        } finally {
            EnhanceNative.releaseSafe(EnhanceNative.KIND_UPSCALE)
        }
    }

    /** 写一张限长边的 JPEG 预览，供界面显示结果。 */
    fun writePreview(bitmap: Bitmap, target: File, maxSide: Int = 1024, quality: Int = 90) {
        val longest = max(bitmap.width, bitmap.height)
        val scaled = if (longest > maxSide) {
            val k = maxSide.toFloat() / longest.toFloat()
            val w = (bitmap.width * k).roundToInt().coerceAtLeast(1)
            val h = (bitmap.height * k).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        } else {
            bitmap
        }
        target.parentFile?.mkdirs()
        target.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        if (scaled !== bitmap) scaled.recycle()
    }

    private fun fillRgb(bitmap: Bitmap, dst: ByteBuffer, w: Int, h: Int) {
        var y = 0
        while (y < h) {
            val rows = min(STRIP_ROWS, h - y)
            val strip = IntArray(rows * w)
            bitmap.getPixels(strip, 0, w, 0, y, w, rows)
            var i = 0
            for (r in 0 until rows) {
                for (x in 0 until w) {
                    val px = strip[i++]
                    dst.put(((px shr 16) and 0xFF).toByte())
                    dst.put(((px shr 8) and 0xFF).toByte())
                    dst.put((px and 0xFF).toByte())
                }
            }
            y += rows
        }
        dst.rewind()
    }

    private fun readOrientation(resolver: android.content.ContentResolver, uri: Uri): Int {
        return try {
            resolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (t: Throwable) {
            0
        }
    }
}
