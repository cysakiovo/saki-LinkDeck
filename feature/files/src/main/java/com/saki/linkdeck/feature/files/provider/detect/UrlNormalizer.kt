// Modified by saki-LinkDeck, 2026-12-08: M3 链接规范化与主机判定
package com.saki.linkdeck.feature.files.provider.detect

import java.net.URI

/** 纯本地 URL 判定与规范化，不发任何请求。 */
object UrlNormalizer {

    private val SCHEME_REGEX = Regex("^([A-Za-z][A-Za-z0-9+.\\-]*):")
    private val TLD_REGEX = Regex("^[A-Za-z]{2,}$")

    fun schemeOf(raw: String): String? = SCHEME_REGEX.find(raw.trim())?.groupValues?.get(1)?.lowercase()

    /** 取主机名（去 scheme、userinfo、端口、路径、query、fragment）。 */
    fun hostOf(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        val scheme = SCHEME_REGEX.find(s)
        if (scheme != null) s = s.substring(scheme.value.length)
        if (s.startsWith("//")) s = s.substring(2)
        val at = s.lastIndexOf('@')
        if (at >= 0) s = s.substring(at + 1)
        val cut = s.indexOfFirst { it == '/' || it == '?' || it == '#' }
        if (cut >= 0) s = s.substring(0, cut)
        if (s.isEmpty()) return null
        if (s.startsWith("[")) {
            val end = s.indexOf(']')
            return if (end > 0) s.substring(0, end + 1).lowercase() else null
        }
        val colon = s.lastIndexOf(':')
        if (colon > 0) {
            val port = s.substring(colon + 1)
            if (port.isNotEmpty() && port.all { it.isDigit() }) s = s.substring(0, colon)
        }
        return s.lowercase().ifEmpty { null }
    }

    /** 主机是否命中任一后缀（含子域）。 */
    fun hostMatches(raw: String, suffixes: List<String>): Boolean {
        val host = hostOf(raw) ?: return false
        return suffixes.any { host == it || host.endsWith(".$it") }
    }

    /** 文本片段是否像一个链接（http/https 或无 scheme 的域名）。 */
    fun looksLikeLink(raw: String): Boolean {
        val s = raw.trim()
        if (s.isEmpty()) return false
        val scheme = schemeOf(s)
        if (scheme != null && scheme != "http" && scheme != "https") return false
        val host = hostOf(s) ?: return false
        if (host.startsWith("[")) return true
        if (host == "localhost") return true
        val dot = host.lastIndexOf('.')
        if (dot <= 0) return false
        return TLD_REGEX.matches(host.substring(dot + 1))
    }

    /**
     * 规范化为 http/https 绝对地址：去 fragment、补协议、拒绝非 http 协议与内网/回环地址。
     * 返回 null 表示拒绝。
     */
    fun normalizeHttp(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        val hash = s.indexOf('#')
        if (hash >= 0) s = s.substring(0, hash)
        if (s.isEmpty()) return null
        val scheme = schemeOf(s)
        if (scheme != null) {
            if (scheme != "http" && scheme != "https") return null
        } else {
            s = "https://$s"
        }
        val uri = try {
            URI(s)
        } catch (e: Exception) {
            return null
        }
        val host = uri.host?.lowercase() ?: return null
        if (host.isEmpty() || isPrivateHost(host)) return null
        return uri.toString()
    }

    /** 内网 / 回环 / 链路本地 / 组播地址一律拒绝（防 SSRF 与误用）。 */
    fun isPrivateHost(host: String): Boolean {
        val h = host.lowercase().removePrefix("[").removeSuffix("]")
        if (h == "localhost" || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".internal")) return true
        if (h == "::1" || h == "0:0:0:0:0:0:0:1") return true
        if (h.contains(':')) {
            return h.startsWith("fc") || h.startsWith("fd") ||
                h.startsWith("fe8") || h.startsWith("fe9") || h.startsWith("fea") || h.startsWith("feb")
        }
        val parts = h.split('.')
        if (parts.size != 4) return false
        val nums = parts.map { it.toIntOrNull() ?: return false }
        if (nums.any { it < 0 || it > 255 }) return false
        val a = nums[0]
        val b = nums[1]
        return when {
            a == 0 -> true
            a == 10 -> true
            a == 127 -> true
            a == 169 && b == 254 -> true
            a == 172 && b in 16..31 -> true
            a == 192 && b == 168 -> true
            a == 100 && b in 64..127 -> true
            a >= 224 -> true
            else -> false
        }
    }
}
