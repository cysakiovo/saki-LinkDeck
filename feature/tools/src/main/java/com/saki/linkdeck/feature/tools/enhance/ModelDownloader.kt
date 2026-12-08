// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.time.Duration
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class ModelDownloadException(
    message: String,
    cause: Throwable? = null,
    /** true 表示半成品不可续传（校验失败），重试前必须删掉 .part。 */
    val fatal: Boolean = false
) : Exception(message, cause)

data class DownloadProgress(
    val fileIndex: Int,
    val fileCount: Int,
    val fileName: String,
    val downloaded: Long,
    val total: Long
) {
    val fraction: Float
        get() = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * 模型下载：OkHttp 流式 + Range 断点续传 + sha256 校验 + 失败重试。
 * 半成品写 <name>.part，全部校验通过后才 rename 成正式文件名。
 */
object ModelDownloader {

    const val MAX_ATTEMPTS = 3

    private const val BUFFER_SIZE = 64 * 1024
    private const val RETRY_BASE_DELAY_MS = 1500L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(20))
            .readTimeout(Duration.ofSeconds(60))
            .build()
    }

    suspend fun download(
        model: ModelCatalog.Model,
        root: File,
        onProgress: (DownloadProgress) -> Unit
    ) = withContext(Dispatchers.IO) {
        val dir = ModelStore.modelDir(root, model.subdir)
        if (!dir.exists() && !dir.mkdirs()) {
            throw ModelDownloadException("无法创建模型目录：" + dir.absolutePath)
        }
        model.files.forEachIndexed { index, file ->
            val target = File(dir, file.name)
            val part = File(dir, file.name + ".part")
            if (isValid(target, file)) {
                onProgress(DownloadProgress(index, model.files.size, file.name, file.sizeBytes, file.sizeBytes))
                return@forEachIndexed
            }
            var lastError: Throwable? = null
            var ok = false
            var attempt = 1
            while (attempt <= MAX_ATTEMPTS && !ok) {
                try {
                    fetch(model, file, part) { downloaded ->
                        onProgress(DownloadProgress(index, model.files.size, file.name, downloaded, file.sizeBytes))
                    }
                    verify(part, file)
                    if (target.exists() && !target.delete()) {
                        throw ModelDownloadException("无法覆盖旧文件：" + target.absolutePath)
                    }
                    if (!part.renameTo(target)) {
                        throw ModelDownloadException("无法落盘模型文件：" + target.absolutePath)
                    }
                    ok = true
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    lastError = t
                    if (t is ModelDownloadException && t.fatal) part.delete()
                    attempt++
                    if (attempt <= MAX_ATTEMPTS) delay(RETRY_BASE_DELAY_MS * (attempt - 1))
                }
            }
            if (!ok) {
                throw ModelDownloadException(
                    "下载失败（" + file.name + "）：" + (lastError?.message ?: "未知错误"),
                    lastError
                )
            }
        }
        if (!ModelStore.modelFilesReady(root, model.subdir)) {
            throw ModelDownloadException("模型文件不完整：" + model.subdir)
        }
    }

    /** 已安装且校验通过的文件数（用于界面显示）。 */
    fun installedFileCount(root: File, model: ModelCatalog.Model): Int {
        val dir = ModelStore.modelDir(root, model.subdir)
        var count = 0
        for (file in model.files) {
            if (isValid(File(dir, file.name), file)) count++
        }
        return count
    }

    private suspend fun fetch(
        model: ModelCatalog.Model,
        file: ModelCatalog.ModelFile,
        part: File,
        onBytes: (Long) -> Unit
    ) {
        var lastError: Throwable? = null
        for (url in model.allUrls(file)) {
            try {
                downloadOnce(url, part, onBytes)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw ModelDownloadException("所有下载地址均失败：" + (lastError?.message ?: "未知错误"), lastError)
    }

    private suspend fun downloadOnce(url: String, part: File, onBytes: (Long) -> Unit) {
        val existing = if (part.isFile) part.length() else 0L
        val request = try {
            val builder = Request.Builder().url(url)
            if (existing > 0L) builder.header("Range", "bytes=" + existing + "-")
            builder.build()
        } catch (t: Throwable) {
            throw ModelDownloadException("下载地址不合法：" + url.substringBefore("?"), t)
        }
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ModelDownloadException("HTTP " + response.code + "（" + url.substringBefore("?") + "）")
            }
            val append = existing > 0L && response.code == 206
            if (existing > 0L && response.code != 206) {
                // 服务端不支持 Range：整包重下
                part.delete()
            }
            var written = if (append) existing else 0L
            FileOutputStream(part, append).use { out ->
                val input = response.body.byteStream()
                val buf = ByteArray(BUFFER_SIZE)
                while (true) {
                    coroutineContext.ensureActive()
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    written += n
                    onBytes(written)
                }
                out.flush()
            }
        }
    }

    private fun verify(part: File, file: ModelCatalog.ModelFile) {
        if (!part.isFile) throw ModelDownloadException("下载文件不存在：" + part.name, null, true)
        if (file.sizeBytes > 0L && part.length() != file.sizeBytes) {
            throw ModelDownloadException(
                "文件大小不符：" + part.name + "（期望 " + file.sizeBytes + "，实际 " + part.length() + "）",
                null,
                true
            )
        }
        if (!sha256(part).equals(file.sha256, ignoreCase = true)) {
            throw ModelDownloadException("sha256 校验失败：" + part.name, null, true)
        }
    }

    fun isValid(target: File, file: ModelCatalog.ModelFile): Boolean {
        if (!target.isFile) return false
        if (file.sizeBytes > 0L && target.length() != file.sizeBytes) return false
        return sha256(target).equals(file.sha256, ignoreCase = true)
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(BUFFER_SIZE)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
