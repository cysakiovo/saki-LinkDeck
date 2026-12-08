// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频下载内核接口，与 Python 无关）
package com.saki.linkdeck.core.common.video

import java.io.File

/** 内核解析出的单个可下载格式。 */
data class VideoFormat(
    val formatId: String,
    val ext: String,
    val note: String,
    val width: Int?,
    val height: Int?,
    val fps: Double?,
    val vcodec: String,
    val acodec: String,
    val tbr: Double?,
    val approxSizeBytes: Long?,
    val protocol: String,
    val isVideoOnly: Boolean,
    val isAudioOnly: Boolean,
    val isProgressive: Boolean,
    val isHls: Boolean,
)

/** 一次解析的结果。 */
data class VideoInfo(
    val url: String,
    val title: String,
    val durationSeconds: Long?,
    val thumbnailUrl: String?,
    val extractor: String?,
    val uploader: String?,
    val playlistCount: Int,
    val formats: List<VideoFormat>,
)

/** 一次下载要取的格式：音视频分离时两个 id 都有，单文件时只有 videoFormatId。 */
data class VideoDownloadRequest(
    val videoFormatId: String?,
    val audioFormatId: String?,
) {
    val formatIds: List<String>
        get() = listOfNotNull(
            videoFormatId?.takeIf { it.isNotBlank() },
            audioFormatId?.takeIf { it.isNotBlank() },
        )
}

enum class VideoStage { Downloading, Merging }

data class VideoProgress(
    val stage: VideoStage = VideoStage.Downloading,
    val partIndex: Int = 0,
    val partCount: Int = 1,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val speedBytesPerSecond: Double? = null,
    val etaSeconds: Long? = null,
) {
    val fraction: Float?
        get() {
            val total = totalBytes ?: return null
            if (total <= 0L) return null
            return (downloadedBytes.toDouble() / total.toDouble()).coerceIn(0.0, 1.0).toFloat()
        }
}

/** 下载到私有目录的一个分片（视频或音频）。 */
data class DownloadedPart(
    val path: String,
    val formatId: String,
    val ext: String,
    val vcodec: String,
    val acodec: String,
    val protocol: String,
) {
    val hasVideo: Boolean get() = vcodec.isNotBlank() && vcodec != "none"
    val hasAudio: Boolean get() = acodec.isNotBlank() && acodec != "none"
    val isHls: Boolean get() = protocol.startsWith("m3u8")
}

data class VideoDownloadResult(val parts: List<DownloadedPart>)

/** 内核对外抛出的错误类型，UI 按类型出文案。 */
sealed class VideoError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NoNetwork(cause: Throwable? = null) : VideoError("no network", cause)
    class UnsupportedSite(cause: Throwable? = null) : VideoError("unsupported site", cause)
    class ParseFailed(val detail: String, cause: Throwable? = null) : VideoError(detail, cause)
    class DrmProtected : VideoError("drm protected")
    class LoginRequired : VideoError("login required")
    class Cancelled : VideoError("cancelled")
    class EngineUnavailable : VideoError("engine unavailable")
    class MergeFailed(val detail: String, cause: Throwable? = null) : VideoError(detail, cause)
}

/** 解析与下载内核。实现放在 :app（Chaquopy + yt-dlp），:feature:video 只认这个接口。 */
interface VideoEngine {
    val isAvailable: Boolean
    suspend fun probe(url: String): VideoInfo
    suspend fun download(
        taskId: String,
        url: String,
        request: VideoDownloadRequest,
        destDir: File,
        onProgress: (VideoProgress) -> Unit,
    ): VideoDownloadResult

    fun cancel(taskId: String)
}

/** 零 ffmpeg 合并：音视频分离格式合并、HLS 转 MP4。实现放在 :app（Media3 Transformer）。 */
interface VideoMerger {
    suspend fun merge(videoPath: String, audioPath: String, outputPath: String): String
    suspend fun transmuxToMp4(inputPath: String, outputPath: String): String
}
