// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.ExportException
import java.io.FileNotFoundException
import java.io.IOException

/** 引擎错误分类：UI 只展示 userMessage，不展示底层堆栈。 */
sealed class MediaToolError(val userMessage: String, val cause: Throwable? = null) {
    class UnsupportedCodec(userMessage: String, cause: Throwable? = null) : MediaToolError(userMessage, cause)
    class InputCorrupted(userMessage: String, cause: Throwable? = null) : MediaToolError(userMessage, cause)
    class DiskFull(userMessage: String, cause: Throwable? = null) : MediaToolError(userMessage, cause)
    class Cancelled(userMessage: String, cause: Throwable? = null) : MediaToolError(userMessage, cause)
    class Unknown(userMessage: String, cause: Throwable? = null) : MediaToolError(userMessage, cause)
}

class MediaToolException(val error: MediaToolError) : Exception(error.userMessage, error.cause)

object MediaToolErrors {

    private val DISK_MARKERS = listOf("no space left", "enospc", "disk full", "空间不足", "磁盘已满")

    fun looksLikeDiskFull(text: String?): Boolean {
        if (text == null) {
            return false
        }
        val lower = text.lowercase()
        return DISK_MARKERS.any { lower.contains(it) }
    }

    @OptIn(markerClass = [UnstableApi::class])
    fun fromExportException(exception: ExportException, cancelledByUser: Boolean): MediaToolError {
        if (cancelledByUser) {
            return MediaToolError.Cancelled("已取消导出")
        }
        if (looksLikeDiskFull(exception.message)) {
            return MediaToolError.DiskFull("存储空间不足，无法写入输出文件", exception)
        }
        val name = try {
            exception.errorCodeName
        } catch (t: Throwable) {
            "UNKNOWN"
        }
        return when (exception.errorCode) {
            ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED,
            ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
            ExportException.ERROR_CODE_DECODER_INIT_FAILED ->
                MediaToolError.UnsupportedCodec("设备不支持该编码（" + name + "）", exception)

            ExportException.ERROR_CODE_DECODING_FAILED,
            ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
            ExportException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            ExportException.ERROR_CODE_IO_UNSPECIFIED ->
                MediaToolError.InputCorrupted("输入文件损坏或无法读取（" + name + "）", exception)

            else -> MediaToolError.Unknown("导出失败（" + name + "）", exception)
        }
    }

    fun fromThrowable(t: Throwable): MediaToolError {
        if (t is MediaToolException) {
            return t.error
        }
        val text = t.message
        if (looksLikeDiskFull(text)) {
            return MediaToolError.DiskFull("存储空间不足", t)
        }
        if (t is FileNotFoundException) {
            return MediaToolError.InputCorrupted("找不到输入文件", t)
        }
        if (t is IOException) {
            return MediaToolError.InputCorrupted("读写失败：" + (text ?: "未知错误"), t)
        }
        return MediaToolError.Unknown(text ?: "未知错误", t)
    }
}
