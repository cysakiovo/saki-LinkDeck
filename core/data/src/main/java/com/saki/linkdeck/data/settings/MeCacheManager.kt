// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.settings

import com.saki.linkdeck.core.common.templateApp
import com.saki.linkdeck.core.common.video.VideoDownloadManager
import com.saki.linkdeck.data.theme.ThemeModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * 缓存统计与清理：先统计大小再清。
 *
 * 口径：
 * - 图片缓存 = cacheDir/theme_bg（Coil 磁盘缓存目录）+ 内存缓存（内存部分只能清、无法统计）；
 * - 下载缓存 = cacheDir/updates + cacheDir/okhttp + cacheDir/temp；
 * - 视频临时分片 = filesDir/video 下扩展名 part / ytdl / temp 的文件，
 *   仅在没有排队 / 下载中 / 合并中任务时才清。
 */
object MeCacheManager {
    data class CacheStats(
        val imageBytes: Long,
        val downloadBytes: Long,
        val videoTempBytes: Long,
    ) {
        val totalBytes: Long get() = imageBytes + downloadBytes + videoTempBytes
    }

    const val IMAGE_CACHE_DIR = "theme_bg"
    val DOWNLOAD_CACHE_DIRS = listOf("updates", "okhttp", "temp")
    val VIDEO_TEMP_EXTENSIONS = setOf("part", "ytdl", "temp")

    fun directorySize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        return runCatching {
            file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    fun deleteContents(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) {
            val size = file.length()
            return if (runCatching { file.delete() }.getOrDefault(false)) size else 0L
        }
        var freed = 0L
        file.listFiles()?.forEach { freed += deleteContents(it) }
        return freed
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return bytes.toString() + " B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024.0
        var index = 0
        while (value >= 1024.0 && index < units.size - 1) {
            value /= 1024.0
            index++
        }
        return String.format(Locale.US, "%.1f %s", value, units[index])
    }

    suspend fun stats(): CacheStats = withContext(Dispatchers.IO) { collect() }

    /** 返回清理前统计到的字节数（界面用于提示「已释放」）。 */
    suspend fun clear(): CacheStats = withContext(Dispatchers.IO) {
        val before = collect()
        runCatching { ThemeModule.imageLoader.memoryCache?.clear() }
        deleteContents(File(templateApp.cacheDir, IMAGE_CACHE_DIR))
        DOWNLOAD_CACHE_DIRS.forEach { deleteContents(File(templateApp.cacheDir, it)) }
        if (!hasActiveVideoTask()) {
            videoTempFiles().forEach { runCatching { it.delete() } }
        }
        before
    }

    private fun collect(): CacheStats {
        val cacheDir = templateApp.cacheDir
        val imageBytes = directorySize(File(cacheDir, IMAGE_CACHE_DIR))
        val downloadBytes = DOWNLOAD_CACHE_DIRS.sumOf { directorySize(File(cacheDir, it)) }
        val videoTempBytes = videoTempFiles().sumOf { it.length() }
        return CacheStats(imageBytes, downloadBytes, videoTempBytes)
    }

    private fun videoTempFiles(): List<File> =
        File(templateApp.filesDir, "video").listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in VIDEO_TEMP_EXTENSIONS }
            .orEmpty()

    private fun hasActiveVideoTask(): Boolean = VideoDownloadManager.tasks.value.any { task ->
        task.state == VideoDownloadManager.TaskState.Queued ||
            task.state == VideoDownloadManager.TaskState.Downloading ||
            task.state == VideoDownloadManager.TaskState.Merging
    }
}
