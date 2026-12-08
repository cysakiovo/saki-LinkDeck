// Modified by saki-LinkDeck, 2026-12-08: M3 落盘网关（ADR-003 §3.6）
package com.saki.linkdeck.feature.files.data.fs

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.saki.linkdeck.feature.files.data.FilesDirs
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/** 落盘结果：MediaStore content Uri 与最终展示名。 */
data class PublishedFile(val uri: Uri, val displayName: String)

/**
 * 落盘网关：私有目录 .part（支持随机写与预分配）→ 校验通过 → MediaStore Downloads。
 * MediaStore OutputStream 不支持随机写，所以分片阶段一律写私有 .part。
 */
class FileSystemGateway(private val context: Context) {

    fun partFile(name: String): File = File(FilesDirs.partsDir(context), FileNameResolver.sanitize(name) + ".part")

    /** 空间检查：需要 size + max(5%, 64 MB)；未知大小按 64 MB 预留。 */
    fun ensureSpace(required: Long): Boolean {
        val dir = FilesDirs.partsDir(context)
        val stat = StatFs(dir.absolutePath)
        val need = if (required > 0L) required else 0L
        val reserve = maxOf(need / 20L, 64L * 1024L * 1024L)
        return stat.availableBytes >= need + reserve
    }

    /** 预分配并返回可随机写的 .part。 */
    fun openPart(file: File, totalSize: Long): RandomAccessFile {
        val parent = file.parentFile
        if (parent != null && !parent.isDirectory) parent.mkdirs()
        val raf = RandomAccessFile(file, "rw")
        if (totalSize > 0L && raf.length() < totalSize) raf.setLength(totalSize)
        return raf
    }

    fun deletePart(path: String) {
        if (path.isBlank()) return
        val f = File(path)
        if (f.isFile) f.delete()
    }

    /** .part → MediaStore Downloads（IS_PENDING 流程），重名追加序号，不覆盖。 */
    fun publish(part: File, desiredName: String): PublishedFile {
        val resolver = context.contentResolver
        val finalName = FileNameResolver.resolveUnique(resolver, desiredName)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
            put(MediaStore.MediaColumns.MIME_TYPE, FileNameResolver.mimeOf(finalName))
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore insert failed")
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("MediaStore openOutputStream failed")
            out.use { sink ->
                part.inputStream().use { source -> source.copyTo(sink, 1 shl 16) }
            }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        return PublishedFile(uri, finalName)
    }

    /** 删除已发布的 MediaStore 条目（仅在用户显式删除任务时调用）。 */
    fun deletePublished(uriString: String) {
        if (uriString.isBlank()) return
        runCatching { context.contentResolver.delete(Uri.parse(uriString), null, null) }
    }
}
