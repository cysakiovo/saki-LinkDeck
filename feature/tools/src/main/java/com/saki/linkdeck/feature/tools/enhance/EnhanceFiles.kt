// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.content.Context
import java.io.File

/**
 * 增强功能的私有文件目录：全部落在 context.filesDir 下，不进 APK，也不占外部存储。
 */
object EnhanceFiles {

    private const val FALLBACK_PREFIX = "linkdeck_"
    private const val MAX_BASE_LENGTH = 60

    fun dir(context: Context, name: String): File {
        val dir = File(context.filesDir, name)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun temp(context: Context): File = dir(context, "temp")

    fun exports(context: Context): File = dir(context, "exports")

    /** 把任意名字收敛成安全文件名：只保留字母数字（含 Unicode）、. _ - 与空格，最长 60 字符。 */
    fun safeName(raw: String, ext: String): String {
        val sb = StringBuilder()
        for (ch in raw) {
            if (ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-' || ch == ' ') {
                sb.append(ch)
            } else {
                sb.append('_')
            }
        }
        val base = sb.toString().trim().take(MAX_BASE_LENGTH)
        val finalBase = if (base.isEmpty()) FALLBACK_PREFIX + System.currentTimeMillis() else base
        return finalBase + "." + ext
    }

    /** 目标目录里不重名：已存在则追加 _1、_2…… */
    fun uniqueFile(dir: File, name: String): File {
        val first = File(dir, name)
        if (!first.exists()) return first
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = File(dir, base + "_" + i + ext)
            if (!candidate.exists()) return candidate
            i++
        }
    }
}
