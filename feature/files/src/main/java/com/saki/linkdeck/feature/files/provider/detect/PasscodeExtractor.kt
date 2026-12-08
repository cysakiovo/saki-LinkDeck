// Modified by saki-LinkDeck, 2026-12-08: M3 提取码识别（ADR-003 N6）
package com.saki.linkdeck.feature.files.provider.detect

/** 从文案中提取「提取码/密码/访问码」，并关联到最近的链接。 */
object PasscodeExtractor {

    data class Hit(val offset: Int, val code: String)

    private val REGEX = Regex(
        "(?:提取码|访问码|密码|口令|passcode|pwd|code)\\s*[:：]?\\s*([A-Za-z0-9]{4,8})",
        RegexOption.IGNORE_CASE,
    )

    fun hits(text: String): List<Hit> = REGEX.findAll(text)
        .map { Hit(it.range.first, it.groupValues[1]) }
        .toList()

    /** 取离链接最近的提取码：优先链接之前 96 字符内，其次链接之后 48 字符内。 */
    fun forLink(text: String, linkOffset: Int): String? {
        val all = hits(text)
        if (all.isEmpty()) return null
        val before = all.filter { it.offset <= linkOffset }.maxByOrNull { it.offset }
        if (before != null && linkOffset - before.offset <= 96) return before.code
        val after = all.filter { it.offset > linkOffset }.minByOrNull { it.offset }
        if (after != null && after.offset - linkOffset <= 48) return after.code
        return null
    }
}
