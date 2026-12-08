// Modified by saki-LinkDeck, 2026-12-08: M3 Mega 链接解析（ADR-003 §2.6）
package com.saki.linkdeck.feature.files.provider.mega

import com.saki.linkdeck.feature.files.provider.detect.UrlNormalizer

/** 解析后的 Mega 链接：节点句柄 + 链接 fragment 里的密钥。 */
data class MegaLink(val kind: Kind, val handle: String, val keyBase64: String, val url: String) {
    enum class Kind { FILE, FOLDER }
}

/** 支持新式 /file/ /folder/ 与旧式 #! / #F! 链接，mega.nz 与 mega.co.nz。 */
object MegaLinkParser {

    private const val HOST_PART = "(?:https?://)?(?:www\\.)?mega\\.(?:nz|co\\.nz)"

    private val NEW_FILE = Regex(HOST_PART + "/file/([A-Za-z0-9_-]+)#([A-Za-z0-9_-]+)")
    private val NEW_FOLDER = Regex(HOST_PART + "/folder/([A-Za-z0-9_-]+)#([A-Za-z0-9_-]+)")
    private val OLD_FILE = Regex(HOST_PART + "/#!([A-Za-z0-9_-]+)!([A-Za-z0-9_-]+)")
    private val OLD_FOLDER = Regex(HOST_PART + "/#F!([A-Za-z0-9_-]+)!([A-Za-z0-9_-]+)")

    private val HOSTS = listOf("mega.nz", "mega.co.nz")

    fun isMegaUrl(url: String): Boolean = UrlNormalizer.hostMatches(url, HOSTS)

    /** 规范化：去尾部标点、补协议；fragment 必须保留（密钥在里面）。 */
    fun normalize(url: String): String? {
        var s = url.trim()
        if (s.isEmpty()) return null
        s = s.trimEnd('.', ',', ';', ')', ']', '>', '。', '，', '；', '）', '】', '"', '\'')
        if (!isMegaUrl(s)) return null
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://" + s
        return s
    }

    fun parse(url: String): MegaLink? {
        val s = normalize(url) ?: return null
        return build(NEW_FOLDER, MegaLink.Kind.FOLDER, s)
            ?: build(NEW_FILE, MegaLink.Kind.FILE, s)
            ?: build(OLD_FOLDER, MegaLink.Kind.FOLDER, s)
            ?: build(OLD_FILE, MegaLink.Kind.FILE, s)
    }

    private fun build(regex: Regex, kind: MegaLink.Kind, url: String): MegaLink? {
        val match = regex.find(url) ?: return null
        return MegaLink(kind, match.groupValues[1], match.groupValues[2], url)
    }
}
