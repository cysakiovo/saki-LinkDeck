// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 零 ffmpeg 合并：Media3 Transformer）
package com.saki.linkdeck.video

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.saki.linkdeck.core.common.video.VideoError
import com.saki.linkdeck.core.common.video.VideoMerger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 不带 ffmpeg：音视频分离格式用两个 sequence 的 Composition 免重编码合并，
 * HLS/TS 用单 sequence 的 Composition 转封装成 MP4。
 * Transformer 只能在带 Looper 的线程上创建与启动，因此固定走 Dispatchers.Main。
 */
class Media3VideoMerger(private val appContext: Context) : VideoMerger {

    override suspend fun merge(videoPath: String, audioPath: String, outputPath: String): String =
        withContext(Dispatchers.Main) {
            val videoItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
                .setRemoveAudio(true)
                .build()
            val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(audioPath))))
                .setRemoveVideo(true)
                .build()
            val composition = Composition.Builder(
                EditedMediaItemSequence.Builder(videoItem).build(),
                EditedMediaItemSequence.Builder(audioItem).build(),
            )
                .setTransmuxAudio(true)
                .setTransmuxVideo(true)
                .build()
            runTransformer(outputPath) { transformer -> transformer.start(composition, outputPath) }
            outputPath
        }

    override suspend fun transmuxToMp4(inputPath: String, outputPath: String): String =
        withContext(Dispatchers.Main) {
            val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(inputPath)))).build()
            val composition = Composition.Builder(EditedMediaItemSequence.Builder(item).build())
                .setTransmuxAudio(true)
                .setTransmuxVideo(true)
                .build()
            runTransformer(outputPath) { transformer -> transformer.start(composition, outputPath) }
            outputPath
        }

    private suspend fun runTransformer(outputPath: String, start: (Transformer) -> Unit) {
        val outputFile = File(outputPath)
        if (outputFile.exists()) outputFile.delete()
        suspendCancellableCoroutine<Unit> { continuation ->
            val transformer = Transformer.Builder(appContext)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (continuation.isActive) continuation.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                VideoError.MergeFailed(
                                    exportException.message ?: "transformer failed",
                                    exportException,
                                )
                            )
                        }
                    }
                })
                .build()
            continuation.invokeOnCancellation { runCatching { transformer.cancel() } }
            try {
                start(transformer)
            } catch (error: Throwable) {
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        VideoError.MergeFailed(error.message ?: "transformer start failed", error)
                    )
                }
            }
        }
    }
}
