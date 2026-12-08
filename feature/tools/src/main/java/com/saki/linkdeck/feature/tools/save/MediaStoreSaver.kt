// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.save

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 相册落盘接口：工具 Tab 与修图 Tab 共用同一套实现（修图 Tab 通过这个接口复用）。
 */
interface GallerySaver {
    suspend fun saveImage(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        mimeType: String = MIME_PNG
    ): Uri?

    suspend fun saveVideo(
        context: Context,
        source: File,
        displayName: String,
        mimeType: String = MIME_MP4
    ): Uri?

    /** 用户通过 SAF 选了目标位置时，直接写回该 uri。 */
    suspend fun writeImageToUri(
        context: Context,
        target: Uri,
        bitmap: Bitmap,
        mimeType: String = MIME_PNG
    ): Boolean

    companion object {
        const val MIME_PNG = "image/png"
        const val MIME_JPEG = "image/jpeg"
        const val MIME_MP4 = "video/mp4"
    }
}

/**
 * MediaStore 实现：图片落 Pictures/LinkDeck，视频落 Movies/LinkDeck，写完才清 IS_PENDING。
 */
object MediaStoreSaver : GallerySaver {

    const val ALBUM = "LinkDeck"

    override suspend fun saveImage(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        mimeType: String
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + File.separator + ALBUM)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = try {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (t: Throwable) {
            null
        } ?: return@withContext null
        val ok = try {
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(compressFormat(mimeType), 100, out)) {
                    throw IllegalStateException("compress failed")
                }
            } ?: throw IllegalStateException("openOutputStream returned null")
            true
        } catch (t: Throwable) {
            false
        }
        if (ok) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            try {
                resolver.update(uri, done, null, null)
            } catch (t: Throwable) {
                // 置位失败不影响文件本身
            }
            uri
        } else {
            try {
                resolver.delete(uri, null, null)
            } catch (t: Throwable) {
                // 清理失败只留一条空记录
            }
            null
        }
    }

    override suspend fun saveVideo(
        context: Context,
        source: File,
        displayName: String,
        mimeType: String
    ): Uri? = withContext(Dispatchers.IO) {
        if (!source.isFile) return@withContext null
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + File.separator + ALBUM)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = try {
            resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        } catch (t: Throwable) {
            null
        } ?: return@withContext null
        val ok = try {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
            } ?: throw IllegalStateException("openOutputStream returned null")
            true
        } catch (t: Throwable) {
            false
        }
        if (ok) {
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            try {
                resolver.update(uri, done, null, null)
            } catch (t: Throwable) {
                // 同上
            }
            uri
        } else {
            try {
                resolver.delete(uri, null, null)
            } catch (t: Throwable) {
                // 同上
            }
            null
        }
    }

    override suspend fun writeImageToUri(
        context: Context,
        target: Uri,
        bitmap: Bitmap,
        mimeType: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(target)?.use { out ->
                bitmap.compress(compressFormat(mimeType), 100, out)
            } ?: return@withContext false
            true
        } catch (t: Throwable) {
            false
        }
    }

    private fun compressFormat(mimeType: String): Bitmap.CompressFormat =
        if (mimeType == GallerySaver.MIME_JPEG) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
}
