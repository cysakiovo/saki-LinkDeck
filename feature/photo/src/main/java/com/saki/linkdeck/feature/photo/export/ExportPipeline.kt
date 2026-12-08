// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.export

import android.content.Context
import android.net.Uri
import com.saki.linkdeck.feature.photo.decode.DecodeResult
import com.saki.linkdeck.feature.photo.decode.SafeBitmapDecoder
import com.saki.linkdeck.feature.photo.exif.ExifPolicy
import com.saki.linkdeck.feature.photo.exif.ExifTools
import com.saki.linkdeck.feature.photo.ops.BitmapOps
import com.saki.linkdeck.feature.photo.ops.FormatEncoder
import com.saki.linkdeck.feature.photo.ops.OutputFormat
import com.saki.linkdeck.feature.photo.save.MediaSaver
import com.saki.linkdeck.feature.photo.session.PhotoOp
import com.saki.linkdeck.feature.photo.session.Pipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class ExportRequest(
    val sourceUri: Uri,
    val ops: List<PhotoOp>,
    val format: OutputFormat,
    val quality: Int,
    val targetBytes: Long?,
    val exifPolicy: ExifPolicy,
    val exifOverrides: Map<String, String?>,
    val baseName: String,
    /** 最长边封顶（像素）；null = 不封顶。「设为 App 背景」用 4096。 */
    val maxLongEdgePx: Int? = null
)

data class ExportResult(
    val file: File,
    val width: Int,
    val height: Int,
    val bytes: Long,
    val qualityUsed: Int,
    val downsampled: Boolean,
    val exifCopied: Int,
    val exifError: String?
)

/**
 * 导出管线：安全解码 -> 重放 op 日志 -> 编码（可选二分求质量）-> EXIF 策略 -> 私有目录临时文件。
 *
 * 取消：解码步骤不可中断，其余步骤在分块之间检查协程取消；
 * 任何异常（含取消）都会删除临时文件。
 */
object ExportPipeline {

    suspend fun export(
        context: Context,
        request: ExportRequest,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): ExportResult = withContext(Dispatchers.Default) {
        onProgress(0.02f, "解码")
        val decoded: DecodeResult = SafeBitmapDecoder.decodeForExportDetailed(context, request.sourceUri)
        val target = MediaSaver.tempFile(
            context,
            MediaSaver.defaultName(request.baseName, request.format.extension)
        )
        try {
            onProgress(0.15f, "处理")
            var result = BitmapOps.applyAll(decoded.bitmap, Pipeline.renderable(request.ops), { p ->
                onProgress(0.15f + p * 0.45f, "处理")
            })
            val cap = request.maxLongEdgePx
            if (cap != null && cap > 0) {
                val longEdge = maxOf(result.width, result.height)
                if (longEdge > cap) {
                    val scale = cap.toFloat() / longEdge.toFloat()
                    val cappedW = (result.width * scale).roundToInt().coerceAtLeast(1)
                    val cappedH = (result.height * scale).roundToInt().coerceAtLeast(1)
                    onProgress(0.62f, "缩放")
                    val before = result
                    result = BitmapOps.resize(before, cappedW, cappedH) { p ->
                        onProgress(0.62f + p * 0.06f, "缩放")
                    }
                    if (before !== result && before !== decoded.bitmap) before.recycle()
                }
            }
            val width = result.width
            val height = result.height
            val quality = request.targetBytes?.takeIf { it > 0 }?.let { bytes ->
                FormatEncoder.findQualityForTarget(result, request.format, bytes) { p ->
                    onProgress(0.6f + p * 0.25f, "压缩")
                }
            } ?: request.quality
            onProgress(0.88f, "编码")
            target.outputStream().buffered().use { out ->
                FormatEncoder.encode(result, request.format, quality, out)
            }
            if (result !== decoded.bitmap) result.recycle()
            decoded.bitmap.recycle()

            var exifCopied = 0
            var exifError: String? = null
            onProgress(0.93f, "EXIF")
            if (request.exifPolicy != ExifPolicy.StripAll || request.exifOverrides.isNotEmpty()) {
                ExifTools.applyToFile(
                    context,
                    request.sourceUri,
                    target,
                    request.exifPolicy,
                    request.exifOverrides
                ).onSuccess { exifCopied = it }
                    .onFailure { exifError = it.message ?: "EXIF 写入失败" }
            }
            onProgress(1f, "完成")
            ExportResult(
                file = target,
                width = width,
                height = height,
                bytes = target.length(),
                qualityUsed = quality,
                downsampled = decoded.downsampled,
                exifCopied = exifCopied,
                exifError = exifError
            )
        } catch (t: Throwable) {
            target.delete()
            throw t
        }
    }
}
