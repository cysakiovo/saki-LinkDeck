// Modified by saki-LinkDeck, 2026-12-08: M3 多链接识别（ADR-003 N6）
package com.saki.linkdeck.feature.files.provider.detect

import com.saki.linkdeck.feature.files.provider.ProviderRegistry
import com.saki.linkdeck.feature.files.provider.model.DetectedLink

/**
 * 粘贴整段文案时识别出多个链接，逐个产出 [DetectedLink]。
 * 识别是纯本地操作：matches 由 Provider 本地判定，不发任何请求。
 */
object LinkDetector {

    private const val PATH_CHARS = "A-Za-z0-9\\-._~:/?#\\[\\]@!\\x24&'()*+,;=%"

    private val LINK_REGEX = Regex(
        "(?:https?://)?[A-Za-z0-9\\-._~%]+\\.[A-Za-z]{2,}[" + PATH_CHARS + "]*",
    )

    private val TRAILING = charArrayOf(
        '.', ',', ';', ':', ')', ']', '}', '\'', '"', '!', '?', '>', '<',
        '。', '，', '；', '：', '）', '】', '”', '’',
    )

    private val WHITESPACE = Regex("\\s+")

    fun detect(text: String, registry: ProviderRegistry): List<DetectedLink> {
        val out = mutableListOf<DetectedLink>()
        val seen = mutableSetOf<String>()
        var searchFrom = 0
        for (token in text.split(WHITESPACE)) {
            if (token.isEmpty()) continue
            val scheme = UrlNormalizer.schemeOf(token)
            if (scheme != null && scheme != "http" && scheme != "https") continue
            val tokenStart = text.indexOf(token, searchFrom)
            val base = if (tokenStart >= 0) tokenStart else 0
            if (tokenStart >= 0) searchFrom = tokenStart + token.length
            for (m in LINK_REGEX.findAll(token)) {
                val raw = m.value.trimEnd(*TRAILING)
                if (raw.length < 4) continue
                if (!UrlNormalizer.looksLikeLink(raw)) continue
                if (!seen.add(raw)) continue
                val provider = registry.match(raw) ?: continue
                val normalized = provider.normalize(raw) ?: continue
                val offset = base + m.range.first
                out += DetectedLink(
                    providerId = provider.id,
                    rawText = raw,
                    normalizedUrl = normalized,
                    passcode = PasscodeExtractor.forLink(text, offset),
                    decryptionKey = provider.extractKey(normalized) ?: provider.extractKey(raw),
                    sourceOffset = offset,
                )
            }
        }
        return out
    }

    /** 仅做候选提取（测试用），不做 Provider 匹配。 */
    fun candidates(text: String): List<String> = text.split(WHITESPACE)
        .filter { it.isNotEmpty() }
        .filter { token ->
            val scheme = UrlNormalizer.schemeOf(token)
            scheme == null || scheme == "http" || scheme == "https"
        }
        .flatMap { token -> LINK_REGEX.findAll(token).map { it.value.trimEnd(*TRAILING) } }
        .filter { it.length >= 4 && UrlNormalizer.looksLikeLink(it) }
        .distinct()
}
