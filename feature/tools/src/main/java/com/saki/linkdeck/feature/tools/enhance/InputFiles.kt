// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Photo Picker / SAF 选中的输入落成应用内临时文件，并提供预览解码与导出回写。 */
object InputFiles {

    private const val BUFFER_SIZE = 64 * 1024

    suspend fun copyToTemp(context: Context, uri: Uri, prefix: String): File = withContext(Dispatchers.IO) {
        val raw = displayName(context, uri) ?: (prefix + "_" + System.currentTimeMillis())
        val dot = raw.lastIndexOf('.')
        val base = if (dot > 0) raw.substring(0, dot) else raw
        val ext = if (dot > 0) raw.substring(dot + 1) else ""
        val name = EnhanceFiles.safeName(prefix + "_" + base, if (ext.isEmpty()) "bin" else ext)
        val target = EnhanceFiles.uniqueFile(EnhanceFiles.temp(context), name)
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法读取所选文件")
        input.use { stream ->
            target.outputStream().use { out ->
                val buf = ByteArray(BUFFER_SIZE)
                while (true) {
                    val n = stream.read(buf)
                    if (n <= 0) {
                        break
                    }
                    out.write(buf, 0, n)
                }
            }
        }
        target
    }

    suspend fun decodePreview(context: Context, uri: Uri, maxSide: Int = 512): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val w = bounds.outWidth
                val h = bounds.outHeight
                if (w <= 0 || h <= 0) {
                    return@withContext null
                }
                var sample = 1
                while (w / sample > maxSide || h / sample > maxSide) {
                    sample = sample * 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            } catch (t: Throwable) {
                null
            }
        }

    suspend fun decodeFile(path: String?, maxSide: Int = 1024): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrEmpty()) {
            return@withContext null
        }
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) {
                return@withContext null
            }
            var sample = 1
            while (w / sample > maxSide || h / sample > maxSide) {
                sample = sample * 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (t: Throwable) {
            null
        }
    }

    suspend fun copyFileToUri(context: Context, source: File, target: Uri): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val out = context.contentResolver.openOutputStream(target) ?: return@withContext false
                out.use { output ->
                    source.inputStream().use { input ->
                        val buf = ByteArray(BUFFER_SIZE)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) {
                                break
                            }
                            output.write(buf, 0, n)
                        }
                    }
                }
                true
            } catch (t: Throwable) {
                false
            }
        }

    private fun displayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (t: Throwable) {
            null
        }
    }
}
