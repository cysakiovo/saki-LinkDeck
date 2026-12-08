// Modified by saki-LinkDeck, 2026-12-08: M3 Content-Disposition 文件名解析
package com.saki.linkdeck.feature.files.provider.direct

import java.net.URI
import java.net.URLDecoder

/** 解析 Content-Disposition 文件名并做落盘安全化。 */
object ContentDispositionParser {

    private val STAR_REGEX = Regex("filename\\*\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE)
    private val PLAIN_REGEX = Regex("filename\\s*=\\s*(\"([^\"]*)\"|[^;]+)", RegexOption.IGNORE_CASE)

    fun fileName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        STAR_REGEX.find(raw)?.let { m ->
            val decoded = decodeExtended(m.groupValues[1].trim().trim('"'))
            if (!decoded.isNullOrBlank()) return sanitize(decoded)
        }
        PLAIN_REGEX.find(raw)?.let { m ->
            val quoted = m.groupValues[2]
            val value = (if (quoted.isNotEmpty()) quoted else m.groupValues[1]).trim().trim('"')
            if (value.isNotBlank()) return sanitize(value)
        }
        return null
    }

    private fun decodeExtended(value: String): String? {
        val parts = value.split("'")
        if (parts.size >= 3) {
            val charset = parts[0].ifBlank { "UTF-8" }
            val encoded = parts.subList(2, parts.size).joinToString("'")
            return try {
                URLDecoder.decode(encoded, charset)
            } catch (e: Exception) {
                null
            }
        }
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (e: Exception) {
            null
        }
    }

    /** 从 URL 路径末段取文件名。 */
    fun fromUrl(url: String): String? {
        val path = try {
            URI(url).path
        } catch (e: Exception) {
            null
        }
        if (path.isNullOrBlank() || path == "/") return null
        val segment = path.substringAfterLast('/')
        if (segment.isBlank()) return null
        val decoded = try {
            URLDecoder.decode(segment, "UTF-8")
        } catch (e: Exception) {
            segment
        }
        return sanitize(decoded)
    }

    /** 去掉路径分隔符、控制字符与保留字符，限制长度。 */
    fun sanitize(name: String): String {
        val cleaned = name.map { c ->
            if (c.isISOControl() || c == '/' || c == '\\' || c == ':' || c == '*' ||
                c == '?' || c == '"' || c == '<' || c == '>' || c == '|'
            ) '_' else c
        }.joinToString("").trim().trim('.')
        return when {
            cleaned.isEmpty() -> "download.bin"
            cleaned.length > 120 -> cleaned.substring(0, 120)
            else -> cleaned
        }
    }
}
