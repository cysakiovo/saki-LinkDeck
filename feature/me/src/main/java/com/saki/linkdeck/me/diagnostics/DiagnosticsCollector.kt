// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.StatFs
import com.saki.linkdeck.core.common.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 诊断信息收集：设备信息 + 版本 + 最近错误日志，全部脱敏，不含任何令牌。
 *
 * 分享走 ACTION_SEND 纯文本或 SAF 保存，不依赖任何额外 FileProvider 路径配置。
 */
object DiagnosticsCollector {
    private const val LOG_LINES = 400
    private val REDACTIONS: List<Pair<Regex, String>> = listOf(
        // 整段抹掉 URL 查询串，只保留 scheme://host/path：签名、wbi、ttwid、wsSecret 等都藏在查询串里
        Regex("(?i)(https?://[^\\s?#]+)\\?[^\\s\"'<>]+") to "$1?<redacted>",
        Regex("(?i)\\b(authorization|token|api[_-]?key|secret|password|passwd|cookie|bearer|sign|signature|a_bogus|x_bogus|wbi|wssecret|wsauth|ttwid|key)[\"']?\\s*[:=]\\s*\\S+") to "$1=<redacted>",
        Regex("gh[pousr]_[A-Za-z0-9]{16,}") to "<redacted>",
        Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-]{16,}") to "Bearer <redacted>",
        Regex("[A-Za-z0-9_\\-]{24,}") to "<redacted>",
    )

    fun redact(text: String): String {
        var result = text
        for ((pattern, replacement) in REDACTIONS) {
            result = pattern.replace(result, replacement)
        }
        return result
    }

    suspend fun buildReport(context: Context): String = withContext(Dispatchers.IO) {
        val builder = StringBuilder()
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        builder.appendLine("saki-LinkDeck diagnostics")
        builder.appendLine("generated: $stamp")
        builder.appendLine()
        builder.appendLine("[app]")
        builder.appendLine("package: ${BuildConfig.APP_APPLICATION_ID}")
        builder.appendLine("versionName: ${BuildConfig.APP_VERSION_NAME}")
        builder.appendLine("versionCode: ${BuildConfig.APP_VERSION_CODE}")
        builder.appendLine()
        builder.appendLine("[device]")
        builder.appendLine("brand: ${Build.BRAND}")
        builder.appendLine("model: ${Build.MODEL}")
        builder.appendLine("product: ${Build.PRODUCT}")
        builder.appendLine("manufacturer: ${Build.MANUFACTURER}")
        builder.appendLine("device: ${Build.DEVICE}")
        builder.appendLine("sdk: ${Build.VERSION.SDK_INT} (preview ${Build.VERSION.PREVIEW_SDK_INT})")
        builder.appendLine("abi: ${Build.SUPPORTED_ABIS.joinToString()}")
        builder.appendLine("locale: ${Locale.getDefault()}")
        val memory = runCatching {
            val manager = context.getSystemService(ActivityManager::class.java)
            val info = ActivityManager.MemoryInfo()
            manager?.getMemoryInfo(info)
            info
        }.getOrNull()
        if (memory != null) {
            builder.appendLine("memTotalMB: ${memory.totalMem / 1024 / 1024}")
            builder.appendLine("memAvailMB: ${memory.availMem / 1024 / 1024}")
            builder.appendLine("memLow: ${memory.lowMemory}")
        }
        runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            builder.appendLine("storageFreeMB: ${stat.availableBytes / 1024 / 1024}")
        }
        builder.appendLine()
        builder.appendLine("[recent-errors]")
        builder.appendLine(readRecentErrors())
        redact(builder.toString())
    }

    private fun readRecentErrors(): String {
        val process = runCatching {
            ProcessBuilder(
                "logcat", "-d", "-v", "time", "--pid=${Process.myPid()}", "-t", LOG_LINES.toString()
            )
                .redirectErrorStream(true)
                .start()
        }.getOrNull() ?: return "(logcat unavailable)"
        val output = runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("")
        process.waitFor()
        val interesting = output.lineSequence()
            .filter { line ->
                line.contains(" E ") || line.contains("AndroidRuntime") ||
                    line.contains("linkdeck", ignoreCase = true) || line.contains("FATAL")
            }
            .take(200)
            .toList()
        return if (interesting.isEmpty()) "(none)" else interesting.joinToString("\n")
    }

    suspend fun writeReport(context: Context): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "saki-LinkDeck_diag_$stamp.txt")
        file.writeText(buildReport(context))
        file
    }
}
