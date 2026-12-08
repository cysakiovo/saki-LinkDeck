// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频 Tab 状态与解析）
package com.saki.linkdeck.feature.video

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saki.linkdeck.core.common.video.VideoDownloadManager
import com.saki.linkdeck.core.common.video.VideoDownloadRequest
import com.saki.linkdeck.core.common.video.VideoEngineLocator
import com.saki.linkdeck.core.common.video.VideoError
import com.saki.linkdeck.core.common.video.VideoFormat
import com.saki.linkdeck.core.common.video.VideoInfo
import com.saki.linkdeck.core.common.video.VideoNetwork
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 列表里可选的一项：可能是单文件格式，也可能是「视频 + 音频」组合。 */
data class VideoFormatOption(
    val id: String,
    val quality: String,
    val codec: String,
    val container: String,
    val approxSizeBytes: Long?,
    val videoFormatId: String?,
    val audioFormatId: String?,
    val needsMerge: Boolean,
    val isHls: Boolean,
    val isAudioOnly: Boolean,
)

/** 等待用户确认的重复下载。 */
data class PendingDownload(
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val option: VideoFormatOption,
)

data class VideoUiState(
    val url: String = "",
    val isParsing: Boolean = false,
    val errorKind: String? = null,
    val errorDetail: String? = null,
    val info: VideoInfo? = null,
    val options: List<VideoFormatOption> = emptyList(),
    val selectedOptionId: String? = null,
    val pendingDuplicate: PendingDownload? = null,
)

/** 只依赖 VideoEngine 接口与队列，不直接接触 Python 或 Context。 */
class VideoViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(VideoUiState())
    val uiState: StateFlow<VideoUiState> = _uiState.asStateFlow()

    val tasks = VideoDownloadManager.tasks

    fun onUrlChange(value: String) {
        _uiState.update { it.copy(url = value) }
    }

    fun parse(context: Context) {
        val url = _uiState.value.url.trim()
        if (url.isBlank()) {
            _uiState.update { it.copy(errorKind = "empty_url", errorDetail = null) }
            return
        }
        if (!VideoNetwork.isConnected(context)) {
            _uiState.update {
                it.copy(errorKind = "no_network", errorDetail = null, info = null, options = emptyList(), selectedOptionId = null)
            }
            return
        }
        val engine = VideoEngineLocator.engine()
        if (engine == null || !engine.isAvailable) {
            _uiState.update { it.copy(errorKind = "engine_unavailable", errorDetail = null) }
            return
        }
        _uiState.update {
            it.copy(isParsing = true, errorKind = null, errorDetail = null, info = null, options = emptyList(), selectedOptionId = null)
        }
        viewModelScope.launch {
            try {
                val info = engine.probe(url)
                val options = buildOptions(info.formats)
                _uiState.update {
                    it.copy(isParsing = false, info = info, options = options, selectedOptionId = options.firstOrNull()?.id)
                }
            } catch (error: Throwable) {
                _uiState.update {
                    it.copy(
                        isParsing = false,
                        errorKind = kindOf(error),
                        errorDetail = detailOf(error),
                        info = null,
                        options = emptyList(),
                        selectedOptionId = null,
                    )
                }
            }
        }
    }

    fun selectOption(id: String) {
        _uiState.update { it.copy(selectedOptionId = id) }
    }

    fun downloadSelected() {
        val state = _uiState.value
        val info = state.info ?: return
        val option = state.options.firstOrNull { it.id == state.selectedOptionId } ?: return
        val pending = PendingDownload(
            url = info.url,
            title = info.title,
            thumbnailUrl = info.thumbnailUrl,
            option = option,
        )
        val duplicated = tasks.value.any { task ->
            task.url == pending.url &&
                task.state != VideoDownloadManager.TaskState.Cancelled &&
                task.state != VideoDownloadManager.TaskState.Failed
        }
        if (duplicated) {
            _uiState.update { it.copy(pendingDuplicate = pending) }
            return
        }
        enqueue(pending)
    }

    fun confirmDuplicate() {
        val pending = _uiState.value.pendingDuplicate
        _uiState.update { it.copy(pendingDuplicate = null) }
        if (pending != null) enqueue(pending)
    }

    fun dismissDuplicate() {
        _uiState.update { it.copy(pendingDuplicate = null) }
    }

    private fun enqueue(pending: PendingDownload) {
        val option = pending.option
        VideoDownloadManager.enqueue(
            url = pending.url,
            title = pending.title,
            thumbnailUrl = pending.thumbnailUrl,
            formatLabel = option.quality + " · " + option.container,
            request = VideoDownloadRequest(
                videoFormatId = option.videoFormatId,
                audioFormatId = option.audioFormatId,
            ),
            fallbackRequest = fallbackRequest(option),
        )
    }

    /** 选定格式失败时自动换同视频的其他格式：合并类选项退到单文件格式。 */
    private fun fallbackRequest(option: VideoFormatOption): VideoDownloadRequest? {
        if (!option.needsMerge) return null
        val progressive = _uiState.value.options.firstOrNull { !it.needsMerge && !it.isAudioOnly } ?: return null
        return VideoDownloadRequest(
            videoFormatId = progressive.videoFormatId,
            audioFormatId = progressive.audioFormatId,
        )
    }

    private fun buildOptions(formats: List<VideoFormat>): List<VideoFormatOption> {
        val videoOnly = formats.filter { it.isVideoOnly }
        val audioOnly = formats.filter { it.isAudioOnly }
        val progressive = formats.filter { it.isProgressive }
        val bestAudio = audioOnly
            .sortedWith(
                compareByDescending<VideoFormat> { if (it.acodec.startsWith("mp4a")) 1 else 0 }
                    .thenByDescending { it.tbr ?: 0.0 }
            )
            .firstOrNull()

        val options = mutableListOf<VideoFormatOption>()

        videoOnly
            .groupBy { listOf(it.height ?: 0, it.fps?.toInt() ?: 0, codecLabel(it.vcodec), it.ext.lowercase()) }
            .values
            .mapNotNull { group -> group.maxByOrNull { it.tbr ?: 0.0 } }
            .sortedWith(
                compareByDescending<VideoFormat> { it.height ?: 0 }
                    .thenByDescending { it.fps ?: 0.0 }
                    .thenByDescending { it.tbr ?: 0.0 }
            )
            .take(8)
            .forEach { video ->
                val audio = bestAudio
                options += VideoFormatOption(
                    id = "v:" + video.formatId + "+" + (audio?.formatId ?: ""),
                    quality = qualityLabel(video),
                    codec = codecLabel(video.vcodec),
                    container = video.ext.lowercase(),
                    approxSizeBytes = sumSize(video.approxSizeBytes, audio?.approxSizeBytes),
                    videoFormatId = video.formatId,
                    audioFormatId = audio?.formatId,
                    needsMerge = audio != null,
                    isHls = video.isHls || audio?.isHls == true,
                    isAudioOnly = false,
                )
            }

        progressive
            .sortedWith(
                compareByDescending<VideoFormat> { it.height ?: 0 }
                    .thenByDescending { it.fps ?: 0.0 }
                    .thenByDescending { it.tbr ?: 0.0 }
            )
            .take(6)
            .forEach { format ->
                options += VideoFormatOption(
                    id = "p:" + format.formatId,
                    quality = qualityLabel(format),
                    codec = codecLabel(format.vcodec) + " / " + codecLabel(format.acodec),
                    container = format.ext.lowercase(),
                    approxSizeBytes = format.approxSizeBytes,
                    videoFormatId = format.formatId,
                    audioFormatId = null,
                    needsMerge = false,
                    isHls = format.isHls,
                    isAudioOnly = false,
                )
            }

        audioOnly
            .sortedWith(compareByDescending<VideoFormat> { it.tbr ?: 0.0 })
            .take(2)
            .forEach { format ->
                options += VideoFormatOption(
                    id = "a:" + format.formatId,
                    quality = "audio",
                    codec = codecLabel(format.acodec),
                    container = format.ext.lowercase(),
                    approxSizeBytes = format.approxSizeBytes,
                    videoFormatId = null,
                    audioFormatId = format.formatId,
                    needsMerge = false,
                    isHls = format.isHls,
                    isAudioOnly = true,
                )
            }

        return options.distinctBy { it.id }
    }

    private fun qualityLabel(format: VideoFormat): String {
        val height = format.height ?: 0
        val fps = format.fps?.toInt() ?: 0
        return when {
            height > 0 && fps >= 50 -> height.toString() + "p" + fps
            height > 0 -> height.toString() + "p"
            else -> format.note.ifBlank { format.formatId }
        }
    }

    private fun codecLabel(codec: String): String = when {
        codec.isBlank() || codec == "none" -> "?"
        codec.startsWith("avc1") || codec.startsWith("h264") -> "H.264"
        codec.startsWith("vp9") || codec.startsWith("vp09") -> "VP9"
        codec.startsWith("av01") -> "AV1"
        codec.startsWith("hev1") || codec.startsWith("hvc1") -> "H.265"
        codec.startsWith("mp4a") -> "AAC"
        codec.startsWith("opus") -> "Opus"
        else -> codec.substringBefore('.').uppercase()
    }

    private fun sumSize(first: Long?, second: Long?): Long? {
        if (first == null && second == null) return null
        return (first ?: 0L) + (second ?: 0L)
    }

    private fun kindOf(error: Throwable): String = when (error) {
        is VideoError.NoNetwork -> "no_network"
        is VideoError.UnsupportedSite -> "unsupported_site"
        is VideoError.DrmProtected -> "drm"
        is VideoError.LoginRequired -> "login_required"
        is VideoError.EngineUnavailable -> "engine_unavailable"
        is VideoError.MergeFailed -> "merge_failed"
        is VideoError.Cancelled -> "cancelled"
        else -> "parse_failed"
    }

    private fun detailOf(error: Throwable): String? = when (error) {
        is VideoError.ParseFailed -> error.detail
        is VideoError.MergeFailed -> error.detail
        else -> error.message
    }
}
