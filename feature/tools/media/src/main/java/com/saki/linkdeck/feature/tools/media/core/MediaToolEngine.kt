// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ExportItem(
    val uri: Uri,
    val spec: EditSpec,
    val source: MediaSourceInfo?,
)

data class ExportRequest(
    val items: List<ExportItem>,
    val target: OutputTarget,
    val displayName: String,
    val mimeType: String,
)

@OptIn(markerClass = [UnstableApi::class])
data class ExportOutcome(
    val outputUri: Uri,
    val decision: ExportDecision,
    val videoConversionProcess: Int,
    val audioConversionProcess: Int,
    val optimizationResult: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val videoMimeType: String?,
    val audioMimeType: String?,
) {
    private fun isTranscoded(process: Int): Boolean =
        process == ExportResult.CONVERSION_PROCESS_TRANSCODED ||
            process == ExportResult.CONVERSION_PROCESS_TRANSMUXED_AND_TRANSCODED

    val actualPath: ExportPath
        get() = if (isTranscoded(videoConversionProcess) || isTranscoded(audioConversionProcess)) {
            ExportPath.REENCODE
        } else {
            ExportPath.REMUX
        }

    fun conversionSummary(): String {
        val planned = if (decision.isRemux) "无损转封装" else "重编码"
        val actual = if (actualPath == ExportPath.REMUX) "无损转封装" else "重编码"
        val base = "计划：" + planned + "；实际：" + actual +
            "；时长 " + durationMs + " ms；大小 " + fileSizeBytes + " B"
        return if (decision.reasons.isEmpty()) {
            base
        } else {
            base + "；原因：" + decision.reasons.joinToString("、")
        }
    }
}

/**
 * 统一引擎：封装 Transformer，暴露进度、取消与错误分类。
 * 导出路径由 ExportPathDecider 单点判定，这里只负责把结论落到配置上。
 */
@OptIn(markerClass = [UnstableApi::class])
class MediaToolEngine(private val appContext: Context) {

    companion object {
        const val PROGRESS_INTERVAL_MS = 200L
        const val MIN_FREE_BYTES = 8L * 1024L * 1024L
        const val MIN_OUTPUT_ESTIMATE_BYTES = 4L * 1024L * 1024L
        const val FALLBACK_OUTPUT_WIDTH = 1920
        const val FALLBACK_OUTPUT_HEIGHT = 1080
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var transformer: Transformer? = null

    @Volatile
    private var cancelRequested: Boolean = false

    fun isRunning(): Boolean = transformer != null

    fun cancel() {
        cancelRequested = true
        val current = transformer ?: return
        mainHandler.post {
            try {
                current.cancel()
            } catch (t: Throwable) {
                // 忽略
            }
        }
    }

    suspend fun export(request: ExportRequest, onProgress: (Int) -> Unit): ExportOutcome {
        if (request.items.isEmpty()) {
            throw MediaToolException(MediaToolError.InputCorrupted("没有选择输入文件"))
        }
        if (transformer != null) {
            throw MediaToolException(MediaToolError.Unknown("已有导出任务在运行"))
        }
        ensureDiskSpace(request)
        val decision = ExportPathDecider.decide(
            request.items.map { ExportItemInput(it.spec, it.source) },
            request.mimeType,
        )
        val suffix = if (request.mimeType == "audio/mp4") ".m4a" else ".mp4"
        val temp = OutputPublisher.createTempFile(appContext, suffix)
        try {
            val result = runTransformer(request, decision, temp, onProgress)
            val uri = OutputPublisher.publish(
                appContext,
                temp,
                request.target,
                request.displayName,
                request.mimeType,
            )
            return ExportOutcome(
                outputUri = uri,
                decision = decision,
                videoConversionProcess = result.videoConversionProcess,
                audioConversionProcess = result.audioConversionProcess,
                optimizationResult = result.optimizationResult,
                durationMs = result.durationMs,
                fileSizeBytes = result.fileSizeBytes,
                width = result.width,
                height = result.height,
                videoMimeType = result.videoMimeType,
                audioMimeType = result.audioMimeType,
            )
        } finally {
            transformer = null
            temp.delete()
        }
    }

    private fun ensureDiskSpace(request: ExportRequest) {
        val estimate = request.items.sumOf { it.source?.fileSizeBytes ?: 0L }
            .coerceAtLeast(MIN_OUTPUT_ESTIMATE_BYTES)
        val needed = MIN_FREE_BYTES + estimate
        val available = try {
            StatFs(appContext.cacheDir.absolutePath).availableBytes
        } catch (t: Throwable) {
            Long.MAX_VALUE
        }
        if (available < needed) {
            throw MediaToolException(
                MediaToolError.DiskFull("存储空间不足，需要约 " + (needed / (1024L * 1024L)) + " MB"),
            )
        }
    }

    private fun buildEditedItem(item: ExportItem): EditedMediaItem {
        val source = item.source
        val durationMs = source?.durationMs ?: 0L
        val range = TimeRangeMath.normalize(item.spec.timeRange, durationMs)
        val mediaItem = EffectFactory.buildMediaItem(item.uri, range)
        val outputWidth: Int
        val outputHeight: Int
        if (source != null && source.width > 0 && source.height > 0) {
            val size = GeometryMath.outputSize(source.width, source.height, item.spec)
            outputWidth = size.first
            outputHeight = size.second
        } else {
            outputWidth = FALLBACK_OUTPUT_WIDTH
            outputHeight = FALLBACK_OUTPUT_HEIGHT
        }
        val builder = EditedMediaItem.Builder(mediaItem)
        if (item.spec.mute || item.spec.removeAudio) {
            builder.setRemoveAudio(true)
        }
        if (item.spec.removeVideo) {
            builder.setRemoveVideo(true)
        }
        builder.setEffects(EffectFactory.buildEffects(item.spec, outputWidth, outputHeight))
        if (item.spec.hasSpeedChange) {
            builder.setSpeed(EffectFactory.speedParameters(item.spec.speed, true))
        }
        return builder.build()
    }

    private fun buildComposition(request: ExportRequest, decision: ExportDecision): Composition {
        val edited = request.items.map { buildEditedItem(it) }
        val allRemoveVideo = request.items.all { it.spec.removeVideo }
        val allRemoveAudio = request.items.all { it.spec.mute || it.spec.removeAudio }
        val sequence = when {
            allRemoveVideo -> EditedMediaItemSequence.withAudioFrom(edited)
            allRemoveAudio -> EditedMediaItemSequence.withVideoFrom(edited)
            else -> EditedMediaItemSequence.withAudioAndVideoFrom(edited)
        }
        val builder = Composition.Builder(sequence)
        if (request.items.size > 1) {
            builder.setTransmuxVideo(decision.isRemux && !allRemoveVideo)
            builder.setTransmuxAudio(decision.isRemux && !allRemoveAudio)
        }
        return builder.build()
    }

    private fun buildTransformer(
        request: ExportRequest,
        decision: ExportDecision,
        listener: Transformer.Listener,
    ): Transformer {
        val builder = Transformer.Builder(appContext).addListener(listener)
        val needsVideo = request.items.any { !it.spec.removeVideo }
        val needsAudio = request.items.any { !it.spec.mute && !it.spec.removeAudio }
        if (!decision.isRemux) {
            if (needsVideo) {
                builder.setVideoMimeType(MimeTypes.VIDEO_H264)
            }
            if (needsAudio) {
                builder.setAudioMimeType(MimeTypes.AUDIO_AAC)
            }
        }
        if (decision.trimLossless && request.items.size == 1) {
            builder.experimentalSetTrimOptimizationEnabled(true)
            builder.experimentalSetMp4EditListTrimEnabled(true)
        }
        return builder.build()
    }

    private suspend fun runTransformer(
        request: ExportRequest,
        decision: ExportDecision,
        temp: File,
        onProgress: (Int) -> Unit,
    ): ExportResult = suspendCancellableCoroutine { continuation ->
        val resumed = AtomicBoolean(false)
        cancelRequested = false
        var poller: Runnable? = null
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                poller?.let { mainHandler.removeCallbacks(it) }
                if (resumed.compareAndSet(false, true)) {
                    continuation.resume(exportResult)
                }
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException,
            ) {
                poller?.let { mainHandler.removeCallbacks(it) }
                if (resumed.compareAndSet(false, true)) {
                    continuation.resumeWithException(
                        MediaToolException(
                            MediaToolErrors.fromExportException(exportException, cancelRequested),
                        ),
                    )
                }
            }
        }
        val built = try {
            buildTransformer(request, decision, listener)
        } catch (t: Throwable) {
            if (resumed.compareAndSet(false, true)) {
                continuation.resumeWithException(MediaToolException(MediaToolErrors.fromThrowable(t)))
            }
            return@suspendCancellableCoroutine
        }
        transformer = built
        continuation.invokeOnCancellation { cancel() }
        val holder = ProgressHolder()
        val poll = object : Runnable {
            override fun run() {
                val current = transformer
                if (current == null) {
                    return
                }
                try {
                    val state = current.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress)
                    }
                } catch (t: Throwable) {
                    // 忽略轮询异常
                }
                mainHandler.postDelayed(this, PROGRESS_INTERVAL_MS)
            }
        }
        poller = poll
        mainHandler.post {
            try {
                built.start(buildComposition(request, decision), temp.absolutePath)
                mainHandler.post(poll)
            } catch (t: Throwable) {
                mainHandler.removeCallbacks(poll)
                if (resumed.compareAndSet(false, true)) {
                    continuation.resumeWithException(MediaToolException(MediaToolErrors.fromThrowable(t)))
                }
            }
        }
    }
}
