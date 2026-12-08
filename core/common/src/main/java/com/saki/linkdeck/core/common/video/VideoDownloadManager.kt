// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频下载队列与状态）
package com.saki.linkdeck.core.common.video

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * 下载队列：单线程 worker 顺序执行，状态通过 [tasks] 暴露给 UI 与前台服务。
 * 暂停 = 通知内核取消并保留 .part 分片，继续时由 yt-dlp 断点续传。
 * 队列本身只在内存里；已完成列表在 install 时扫描 filesDir/video 恢复。
 */
object VideoDownloadManager {

    enum class TaskState { Queued, Downloading, Merging, Paused, Completed, Failed, Cancelled }

    data class Task(
        val id: String,
        val url: String,
        val title: String,
        val thumbnailUrl: String?,
        val formatLabel: String,
        val request: VideoDownloadRequest,
        val fallbackRequest: VideoDownloadRequest? = null,
        val usedFallback: Boolean = false,
        val state: TaskState = TaskState.Queued,
        val progress: VideoProgress? = null,
        val outputPath: String? = null,
        val outputSizeBytes: Long? = null,
        val errorKind: String? = null,
        val errorMessage: String? = null,
        val createdAt: Long = System.currentTimeMillis(),
    )

    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "linkdeck-video").apply { isDaemon = true }
    }
    private val scope = CoroutineScope(SupervisorJob() + worker.asCoroutineDispatcher())
    private val tokens = ConcurrentHashMap<String, Int>()

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    private val mediaExtensions = setOf(
        "mp4", "mkv", "webm", "mov", "m4a", "mp3", "opus", "aac", "flac", "wav", "ogg",
    )
    private val directContainers = setOf("mp4", "mkv", "webm", "mov")

    fun install(context: Context) {
        appContext = context.applicationContext
        restoreHistory()
    }

    fun enqueue(
        url: String,
        title: String,
        thumbnailUrl: String?,
        formatLabel: String,
        request: VideoDownloadRequest,
        fallbackRequest: VideoDownloadRequest? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val task = Task(
            id = id,
            url = url,
            title = title,
            thumbnailUrl = thumbnailUrl,
            formatLabel = formatLabel,
            request = request,
            fallbackRequest = fallbackRequest,
        )
        _tasks.update { it + task }
        VideoEngineLocator.serviceHost()?.start()
        launchTask(id)
        return id
    }

    fun pause(id: String) {
        val task = current(id) ?: return
        if (task.state != TaskState.Queued && task.state != TaskState.Downloading && task.state != TaskState.Merging) return
        mutate(id) { it.copy(state = TaskState.Paused) }
        VideoEngineLocator.engine()?.cancel(id)
    }

    fun resume(id: String) {
        val task = current(id) ?: return
        if (task.state != TaskState.Paused && task.state != TaskState.Failed && task.state != TaskState.Cancelled) return
        mutate(id) { it.copy(state = TaskState.Queued, errorKind = null, errorMessage = null) }
        VideoEngineLocator.serviceHost()?.start()
        launchTask(id)
    }

    fun cancel(id: String) {
        val task = current(id) ?: return
        if (task.state == TaskState.Completed) return
        mutate(id) { it.copy(state = TaskState.Cancelled) }
        VideoEngineLocator.engine()?.cancel(id)
        maybeStopService()
    }

    fun remove(id: String, deleteFile: Boolean = false) {
        val task = current(id) ?: return
        if (task.state == TaskState.Downloading || task.state == TaskState.Merging || task.state == TaskState.Queued) {
            VideoEngineLocator.engine()?.cancel(id)
        }
        _tasks.update { list -> list.filterNot { it.id == id } }
        tokens.remove(id)
        if (deleteFile) {
            task.outputPath?.let { path -> runCatching { File(path).delete() } }
        }
        maybeStopService()
    }

    private fun launchTask(id: String) {
        val token = (tokens[id] ?: 0) + 1
        tokens[id] = token
        scope.launch { runTask(id, token) }
    }

    private suspend fun runTask(id: String, token: Int) {
        if (tokens[id] != token) return
        val task = current(id) ?: return
        if (task.state != TaskState.Queued) return
        val engine = VideoEngineLocator.engine()
        if (engine == null || !engine.isAvailable) {
            fail(id, "engine_unavailable", null)
            return
        }
        val context = appContext ?: return
        val destDir = File(context.filesDir, "video").apply { mkdirs() }

        var request = task.request
        var attempt = 0
        var result: VideoDownloadResult? = null
        var lastError: Throwable? = null
        while (attempt < 2 && result == null) {
            attempt++
            mutate(id) {
                it.copy(
                    state = TaskState.Downloading,
                    progress = VideoProgress(partCount = request.formatIds.size.coerceAtLeast(1)),
                    errorKind = null,
                    errorMessage = null,
                )
            }
            try {
                result = engine.download(id, task.url, request, destDir) { progress ->
                    mutate(id) { current -> current.copy(progress = progress) }
                }
                lastError = null
            } catch (cancelled: VideoError.Cancelled) {
                val state = current(id)?.state
                if (state == TaskState.Paused || state == TaskState.Cancelled) return
                mutate(id) { it.copy(state = TaskState.Cancelled) }
                maybeStopService()
                return
            } catch (error: Throwable) {
                val state = current(id)?.state
                if (state == TaskState.Paused || state == TaskState.Cancelled) return
                lastError = error
                val fresh = current(id)
                val fallback = fresh?.fallbackRequest
                if (attempt == 1 && fresh != null && !fresh.usedFallback && fallback != null && canFallback(error)) {
                    request = fallback
                    mutate(id) { it.copy(usedFallback = true) }
                    continue
                }
                break
            }
        }
        val downloaded = result
        if (downloaded == null) {
            failWith(id, lastError)
            return
        }
        finalize(id, downloaded, destDir)
    }

    private suspend fun finalize(id: String, result: VideoDownloadResult, destDir: File) {
        val parts = result.parts
        val videoPart = parts.firstOrNull { it.hasVideo }
        val audioPart = parts.firstOrNull { it.hasAudio && !it.hasVideo }
        val merger = VideoEngineLocator.merger()
        var finalPath: String? = null
        try {
            when {
                videoPart != null && audioPart != null -> {
                    if (merger == null) throw VideoError.MergeFailed("merger unavailable")
                    mutate(id) { it.copy(state = TaskState.Merging, progress = VideoProgress(stage = VideoStage.Merging)) }
                    val output = uniqueFile(destDir, File(videoPart.path).nameWithoutExtension + ".mp4")
                    finalPath = merger.merge(videoPart.path, audioPart.path, output)
                }

                videoPart != null -> {
                    val needsTransmux = videoPart.isHls || videoPart.ext.lowercase() !in directContainers
                    if (needsTransmux && merger != null) {
                        mutate(id) { it.copy(state = TaskState.Merging, progress = VideoProgress(stage = VideoStage.Merging)) }
                        val output = uniqueFile(destDir, File(videoPart.path).nameWithoutExtension + ".mp4")
                        finalPath = merger.transmuxToMp4(videoPart.path, output)
                    } else {
                        finalPath = videoPart.path
                    }
                }

                audioPart != null -> {
                    if (audioPart.isHls && merger != null) {
                        mutate(id) { it.copy(state = TaskState.Merging, progress = VideoProgress(stage = VideoStage.Merging)) }
                        val output = uniqueFile(destDir, File(audioPart.path).nameWithoutExtension + ".m4a")
                        finalPath = merger.transmuxToMp4(audioPart.path, output)
                    } else {
                        finalPath = audioPart.path
                    }
                }
            }
        } catch (error: Throwable) {
            if (current(id)?.state == TaskState.Cancelled) return
            failWith(id, error)
            return
        }
        val path = finalPath
        if (path == null) {
            fail(id, "merge_failed", "no usable output")
            return
        }
        if (parts.none { it.path == path }) {
            parts.forEach { part -> runCatching { File(part.path).delete() } }
        }
        val file = File(path)
        mutate(id) {
            it.copy(
                state = TaskState.Completed,
                progress = null,
                outputPath = path,
                outputSizeBytes = file.length(),
                errorKind = null,
                errorMessage = null,
            )
        }
        maybeStopService()
    }

    private fun canFallback(error: Throwable): Boolean = when (error) {
        is VideoError.NoNetwork, is VideoError.DrmProtected, is VideoError.LoginRequired,
        is VideoError.Cancelled, is VideoError.EngineUnavailable
        -> false

        else -> true
    }

    private fun failWith(id: String, error: Throwable?) {
        if (error is VideoError.Cancelled) {
            mutate(id) { it.copy(state = TaskState.Cancelled, progress = null) }
            maybeStopService()
            return
        }
        val kind = when (error) {
            is VideoError.NoNetwork -> "no_network"
            is VideoError.UnsupportedSite -> "unsupported_site"
            is VideoError.DrmProtected -> "drm"
            is VideoError.LoginRequired -> "login_required"
            is VideoError.EngineUnavailable -> "engine_unavailable"
            is VideoError.MergeFailed -> "merge_failed"
            else -> "parse_failed"
        }
        val message = when (error) {
            is VideoError.ParseFailed -> error.detail
            is VideoError.MergeFailed -> error.detail
            is Throwable -> error.message
            else -> null
        }
        fail(id, kind, message)
    }

    private fun fail(id: String, kind: String, message: String?) {
        mutate(id) { it.copy(state = TaskState.Failed, errorKind = kind, errorMessage = message, progress = null) }
        maybeStopService()
    }

    private fun maybeStopService() {
        val active = _tasks.value.any { it.state in activeStates }
        if (!active) VideoEngineLocator.serviceHost()?.stop()
    }

    private fun current(id: String): Task? = _tasks.value.firstOrNull { it.id == id }

    private fun mutate(id: String, transform: (Task) -> Task) {
        _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun uniqueFile(dir: File, name: String): String {
        var candidate = File(dir, name)
        var index = 1
        val base = File(name).nameWithoutExtension
        val ext = File(name).extension
        while (candidate.exists()) {
            val suffix = if (ext.isBlank()) "" else ".$ext"
            candidate = File(dir, "$base ($index)$suffix")
            index++
        }
        return candidate.absolutePath
    }

    private fun restoreHistory() {
        val context = appContext ?: return
        val dir = File(context.filesDir, "video")
        if (!dir.isDirectory) return
        val files = dir.listFiles()?.filter { file ->
            file.isFile && file.length() > 0L && file.extension.lowercase() in mediaExtensions
        } ?: return
        if (files.isEmpty()) return
        val restored = files.sortedByDescending { it.lastModified() }.take(50).map { file ->
            Task(
                id = "history-" + file.name.hashCode() + "-" + file.lastModified(),
                url = "",
                title = file.nameWithoutExtension,
                thumbnailUrl = null,
                formatLabel = file.extension.uppercase(),
                request = VideoDownloadRequest(null, null),
                state = TaskState.Completed,
                outputPath = file.absolutePath,
                outputSizeBytes = file.length(),
                createdAt = file.lastModified(),
            )
        }
        _tasks.update { list ->
            val known = list.mapNotNull { it.outputPath }.toSet()
            list + restored.filter { it.outputPath !in known }
        }
    }

    private val activeStates = setOf(
        TaskState.Queued,
        TaskState.Downloading,
        TaskState.Merging,
        TaskState.Paused,
    )
}
