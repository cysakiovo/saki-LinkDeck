// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频内核实现：Chaquopy + yt-dlp）
package com.saki.linkdeck.video

import android.content.Context
import androidx.annotation.Keep
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.saki.linkdeck.core.common.video.DownloadedPart
import com.saki.linkdeck.core.common.video.VideoDownloadRequest
import com.saki.linkdeck.core.common.video.VideoDownloadResult
import com.saki.linkdeck.core.common.video.VideoEngine
import com.saki.linkdeck.core.common.video.VideoError
import com.saki.linkdeck.core.common.video.VideoFormat
import com.saki.linkdeck.core.common.video.VideoInfo
import com.saki.linkdeck.core.common.video.VideoProgress
import com.saki.linkdeck.core.common.video.VideoStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Python 侧 progress hook 的回调对象；方法名与 app/src/main/python/linkdeck_video.py 约定一致。 */
class ProgressSink(private val onJson: (String) -> Unit) {
    @Keep
    fun onProgress(json: String) {
        onJson(json)
    }
}

/** VideoEngine 的 Chaquopy 实现：只在这里出现 Python，:feature:video 不感知。 */
class ChaquopyVideoEngine(private val appContext: Context) : VideoEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val python: Python? by lazy {
        runCatching {
            VideoPythonRuntime.start(appContext)
            Python.getInstance()
        }.getOrNull()
    }

    private val module: PyObject? by lazy {
        val py = python ?: return@lazy null
        runCatching { py.getModule("linkdeck_video") }.getOrNull()
    }

    override val isAvailable: Boolean get() = module != null

    override suspend fun probe(url: String): VideoInfo = withContext(Dispatchers.IO) {
        val pyModule = module ?: throw VideoError.EngineUnavailable()
        val raw = runCatching { pyModule.callAttr("probe", url).toString() }
            .getOrElse { throw VideoError.ParseFailed(it.message ?: "probe failed", it) }
        parseProbe(url, raw)
    }

    override suspend fun download(
        taskId: String,
        url: String,
        request: VideoDownloadRequest,
        destDir: File,
        onProgress: (VideoProgress) -> Unit,
    ): VideoDownloadResult = withContext(Dispatchers.IO) {
        val pyModule = module ?: throw VideoError.EngineUnavailable()
        val formatIds = request.formatIds
        if (formatIds.isEmpty()) throw VideoError.ParseFailed("no format selected")
        val sink = ProgressSink { json -> runCatching { onProgress(parseProgress(json)) } }
        val raw = runCatching {
            pyModule.callAttr(
                "download",
                taskId,
                url,
                JSONArray(formatIds).toString(),
                destDir.absolutePath,
                sink,
            ).toString()
        }.getOrElse { throw VideoError.ParseFailed(it.message ?: "download failed", it) }
        parseDownload(raw)
    }

    override fun cancel(taskId: String) {
        val pyModule = module ?: return
        scope.launch { runCatching { pyModule.callAttr("cancel", taskId) } }
    }

    /** 真机自检用：返回 Python / yt-dlp / 可选依赖的 JSON。 */
    suspend fun selfcheck(): String = withContext(Dispatchers.IO) {
        val pyModule = module ?: return@withContext "{\"ok\": false}"
        runCatching { pyModule.callAttr("selfcheck").toString() }.getOrElse { "{\"ok\": false}" }
    }

    private fun parseProbe(url: String, raw: String): VideoInfo {
        val root = runCatching { JSONObject(raw) }
            .getOrElse { throw VideoError.ParseFailed("invalid probe payload", it) }
        if (!root.optBoolean("ok", false)) throw errorFrom(root.optJSONObject("error"))
        val info = root.optJSONObject("info") ?: throw VideoError.ParseFailed("missing info")
        val formatsJson = info.optJSONArray("formats") ?: JSONArray()
        val formats = buildList {
            for (index in 0 until formatsJson.length()) {
                val item = formatsJson.optJSONObject(index) ?: continue
                add(parseFormat(item))
            }
        }
        if (formats.isEmpty()) throw VideoError.ParseFailed("no downloadable formats")
        return VideoInfo(
            url = url,
            title = info.optString("title", ""),
            durationSeconds = info.optLongOrNull("duration"),
            thumbnailUrl = info.optString("thumbnail", "").takeIf { it.isNotBlank() },
            extractor = info.optString("extractor", "").takeIf { it.isNotBlank() },
            uploader = info.optString("uploader", "").takeIf { it.isNotBlank() },
            playlistCount = info.optInt("playlist_count", 0),
            formats = formats,
        )
    }

    private fun parseDownload(raw: String): VideoDownloadResult {
        val root = runCatching { JSONObject(raw) }
            .getOrElse { throw VideoError.ParseFailed("invalid download payload", it) }
        if (!root.optBoolean("ok", false)) throw errorFrom(root.optJSONObject("error"))
        val filesJson = root.optJSONArray("files") ?: JSONArray()
        val parts = buildList {
            for (index in 0 until filesJson.length()) {
                val item = filesJson.optJSONObject(index) ?: continue
                add(
                    DownloadedPart(
                        path = item.optString("path", ""),
                        formatId = item.optString("format_id", ""),
                        ext = item.optString("ext", ""),
                        vcodec = item.optString("vcodec", "none"),
                        acodec = item.optString("acodec", "none"),
                        protocol = item.optString("protocol", ""),
                    )
                )
            }
        }
        if (parts.isEmpty()) throw VideoError.ParseFailed("no output files")
        return VideoDownloadResult(parts)
    }

    private fun parseFormat(item: JSONObject): VideoFormat = VideoFormat(
        formatId = item.optString("format_id", ""),
        ext = item.optString("ext", ""),
        note = item.optString("format_note", ""),
        width = item.optIntOrNull("width"),
        height = item.optIntOrNull("height"),
        fps = item.optDoubleOrNull("fps"),
        vcodec = item.optString("vcodec", "none"),
        acodec = item.optString("acodec", "none"),
        tbr = item.optDoubleOrNull("tbr"),
        approxSizeBytes = item.optLongOrNull("filesize_approx") ?: item.optLongOrNull("filesize"),
        protocol = item.optString("protocol", ""),
        isVideoOnly = item.optBoolean("is_video_only", false),
        isAudioOnly = item.optBoolean("is_audio_only", false),
        isProgressive = item.optBoolean("is_progressive", false),
        isHls = item.optBoolean("is_hls", false),
    )

    private fun parseProgress(raw: String): VideoProgress {
        val item = runCatching { JSONObject(raw) }.getOrNull() ?: return VideoProgress()
        val stage = if (item.optString("stage") == "merging") VideoStage.Merging else VideoStage.Downloading
        return VideoProgress(
            stage = stage,
            partIndex = item.optInt("index", 0),
            partCount = item.optInt("total", 1).coerceAtLeast(1),
            downloadedBytes = item.optLong("downloaded_bytes", 0L),
            totalBytes = item.optLongOrNull("total_bytes"),
            speedBytesPerSecond = item.optDoubleOrNull("speed"),
            etaSeconds = item.optLongOrNull("eta"),
        )
    }

    private fun errorFrom(error: JSONObject?): VideoError {
        val kind = error?.optString("kind", "") ?: ""
        val message = error?.optString("message", "") ?: ""
        return when (kind) {
            "unsupported_site" -> VideoError.UnsupportedSite()
            "drm" -> VideoError.DrmProtected()
            "no_network" -> VideoError.NoNetwork()
            "login_required" -> VideoError.LoginRequired()
            "cancelled" -> VideoError.Cancelled()
            else -> VideoError.ParseFailed(message.ifBlank { kind.ifBlank { "parse failed" } })
        }
    }

    private fun JSONObject.optLongOrNull(name: String): Long? =
        if (isNull(name)) null else optLong(name).takeIf { it > 0L }

    private fun JSONObject.optIntOrNull(name: String): Int? =
        if (isNull(name)) null else optInt(name).takeIf { it > 0 }

    private fun JSONObject.optDoubleOrNull(name: String): Double? =
        if (isNull(name)) null else optDouble(name).takeIf { it > 0.0 && !it.isNaN() }
}
