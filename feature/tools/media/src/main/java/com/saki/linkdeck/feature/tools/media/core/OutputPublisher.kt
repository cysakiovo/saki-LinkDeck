// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

enum class MediaCollection(val relativePath: String, val mimeTypePrefix: String) {
    MOVIES("Movies/LinkDeck", "video/"),
    PICTURES("Pictures/LinkDeck", "image/"),
    AUDIO("Music/LinkDeck", "audio/"),
}

sealed class OutputTarget {
    data class MediaStoreTarget(val collection: MediaCollection) : OutputTarget()
    data class SafTarget(val uri: Uri) : OutputTarget()
}

/** 输出落地：cacheDir 临时文件 → MediaStore（IS_PENDING）或 SAF，结束后删除临时文件。 */
object OutputPublisher {

    private const val TEMP_PREFIX = "m5media-"
    private const val TEMP_DIR = "media-tools"

    fun createTempFile(context: Context, suffix: String): File {
        val dir = File(context.cacheDir, TEMP_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return File.createTempFile(TEMP_PREFIX, suffix, dir)
    }

    suspend fun publish(
        context: Context,
        temp: File,
        target: OutputTarget,
        displayName: String,
        mimeType: String,
    ): Uri = withContext(Dispatchers.IO) {
        when (target) {
            is OutputTarget.SafTarget -> copyToSaf(context, temp, target.uri)
            is OutputTarget.MediaStoreTarget ->
                copyToMediaStore(context, temp, target.collection, displayName, mimeType)
        }
    }

    private fun copyToMediaStore(
        context: Context,
        temp: File,
        collection: MediaCollection,
        displayName: String,
        mimeType: String,
    ): Uri {
        val resolver = context.contentResolver
        val base = when (collection) {
            MediaCollection.MOVIES -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            MediaCollection.PICTURES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            MediaCollection.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, collection.relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(base, values)
            ?: throw MediaToolException(MediaToolError.DiskFull("无法创建输出文件（存储不可用）"))
        try {
            val output = resolver.openOutputStream(uri)
                ?: throw MediaToolException(MediaToolError.DiskFull("无法打开输出文件"))
            output.use { stream ->
                FileInputStream(temp).use { input -> input.copyTo(stream) }
            }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri
        } catch (t: Throwable) {
            try {
                resolver.delete(uri, null, null)
            } catch (ignored: Throwable) {
                // 忽略
            }
            throw if (t is MediaToolException) t else MediaToolException(MediaToolErrors.fromThrowable(t))
        }
    }

    private fun copyToSaf(context: Context, temp: File, uri: Uri): Uri {
        try {
            val output = context.contentResolver.openOutputStream(uri)
                ?: throw MediaToolException(MediaToolError.DiskFull("无法打开输出文件"))
            output.use { stream ->
                FileInputStream(temp).use { input -> input.copyTo(stream) }
            }
            return uri
        } catch (t: Throwable) {
            throw if (t is MediaToolException) t else MediaToolException(MediaToolErrors.fromThrowable(t))
        }
    }
}
