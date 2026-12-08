// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.update

import com.saki.linkdeck.data.update.FileDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class DownloadProgress(val downloaded: Long, val total: Long) {
    val fraction: Float = if (total > 0L) (downloaded.toDouble() / total.toDouble()).toFloat() else 0f
}

/**
 * 更新包下载：写 cacheDir/updates，支持 Range 断点续传与 sha256 校验。
 *
 * 匿名请求，不带任何 token；校验文件缺失时由调用方记录为待决问题。
 */
class UpdateDownloader(private val directory: File) {
    companion object {
        const val DIR_NAME = "updates"
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val BUFFER_SIZE = 64 * 1024

        fun sanitize(name: String): String =
            name.map { if (it.isLetterOrDigit() || it == '.' || it == '_' || it == '-') it else '_' }
                .joinToString("")
                .ifBlank { "update.apk" }
    }

    fun finalFile(assetName: String): File = File(directory, sanitize(assetName))

    fun partialFile(assetName: String): File = File(directory, sanitize(assetName) + ".part")

    suspend fun download(
        url: String,
        assetName: String,
        expectedSha256: String?,
        onProgress: (DownloadProgress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val target = finalFile(assetName)
        val partial = partialFile(assetName)
        val existing = if (partial.exists()) partial.length() else 0L
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "saki-LinkDeck")
            if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                throw IOException("HTTP $code")
            }
            val append = code == HttpURLConnection.HTTP_PARTIAL && existing > 0L
            if (!append) partial.delete()
            var downloaded = if (append) existing else 0L
            val declared = connection.contentLengthLong
            val total = if (declared > 0L) downloaded + declared else 0L
            onProgress(DownloadProgress(downloaded, total))
            connection.inputStream.use { input ->
                java.io.FileOutputStream(partial, append).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(DownloadProgress(downloaded, total))
                    }
                    output.flush()
                }
            }
            if (expectedSha256 != null && !FileDigest.matches(partial, expectedSha256)) {
                partial.delete()
                throw IOException("sha256 mismatch")
            }
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            target
        } finally {
            connection.disconnect()
        }
    }
}
