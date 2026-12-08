// Modified by saki-LinkDeck, 2026-12-08: M3 落盘文件名解析（ADR-003 §3.6）
package com.saki.linkdeck.feature.files.data.fs

import android.content.ContentResolver
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.saki.linkdeck.feature.files.provider.direct.ContentDispositionParser

/** 落盘命名：非法字符替换、重名追加 " (1)"，绝不覆盖已有文件。 */
object FileNameResolver {

    fun sanitize(name: String): String = ContentDispositionParser.sanitize(name)

    /** 在扩展名前追加序号：a.txt -> a (1).txt */
    fun withSuffix(name: String, index: Int): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) return name + " (" + index + ")"
        return name.substring(0, dot) + " (" + index + ")" + name.substring(dot)
    }

    fun resolveUnique(resolver: ContentResolver, desired: String): String {
        val base = sanitize(desired)
        var candidate = base
        var index = 1
        while (exists(resolver, candidate) && index < 1000) {
            candidate = withSuffix(base, index)
            index++
        }
        return candidate
    }

    fun mimeOf(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun exists(resolver: ContentResolver, name: String): Boolean {
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = MediaStore.MediaColumns.DISPLAY_NAME + " = ? AND " +
            MediaStore.MediaColumns.RELATIVE_PATH + " = ?"
        val args = arrayOf(name, Environment.DIRECTORY_DOWNLOADS + "/")
        return try {
            val cursor = resolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, args, null)
            if (cursor == null) {
                false
            } else {
                cursor.use { it.moveToFirst() }
            }
        } catch (e: Exception) {
            false
        }
    }
}
