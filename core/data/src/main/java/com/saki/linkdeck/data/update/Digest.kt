// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

import java.io.File
import java.security.MessageDigest

/** APK 的 sha256 校验（release 若带 .sha256 资产才启用）。 */
object FileDigest {
    private const val HEX = "0123456789abcdef"

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return toHex(digest.digest())
    }

    fun sha256(text: String): String = toHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))

    /** 从 .sha256 文本里取出第一个 64 位十六进制摘要（忽略文件名与空白）。 */
    fun extractDigest(sha256Text: String): String? {
        val match = Regex("[0-9a-fA-F]{64}").find(sha256Text) ?: return null
        return match.value.lowercase()
    }

    fun matches(file: File, sha256Text: String): Boolean {
        val expected = extractDigest(sha256Text) ?: return false
        return sha256(file) == expected
    }

    private fun toHex(bytes: ByteArray): String {
        val builder = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            builder.append(HEX[value ushr 4])
            builder.append(HEX[value and 0x0F])
        }
        return builder.toString()
    }
}
