// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.settings

import com.saki.linkdeck.core.common.templateApp
import com.saki.linkdeck.core.common.video.VideoDownloadManager
import java.io.File

/**
 * 下载历史清理：历史条目是 VideoDownloadManager 从 filesDir/video 扫描恢复出来的，
 * 只删内存条目会在下次启动时重新出现，所以必须连文件一起删。
 */
object HistoryCleaner {
    private const val HISTORY_PREFIX = "history-"
    private val MEDIA_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "mov", "m4a", "mp3", "opus", "aac", "flac", "wav", "ogg",
    )

    fun count(): Int = runCatching {
        VideoDownloadManager.tasks.value.count { it.id.startsWith(HISTORY_PREFIX) }
    }.getOrDefault(0)

    /** 返回删除的条目数（历史条目 + 无引用的孤立媒体文件）。 */
    fun clear(): Int = runCatching {
        val tasks = VideoDownloadManager.tasks.value
        val history = tasks.filter { it.id.startsWith(HISTORY_PREFIX) }
        val referenced = tasks.mapNotNull { it.outputPath }.filter { it.isNotBlank() }.toSet()
        history.forEach { VideoDownloadManager.remove(it.id, deleteFile = true) }
        var orphan = 0
        val dir = File(templateApp.filesDir, "video")
        dir.listFiles()?.forEach { file ->
            if (!file.isFile || file.length() <= 0L) return@forEach
            val ext = file.name.substringAfterLast('.', "").lowercase()
            if (ext !in MEDIA_EXTENSIONS) return@forEach
            if (file.absolutePath in referenced) return@forEach
            if (file.delete()) orphan++
        }
        history.size + orphan
    }.getOrDefault(0)
}
