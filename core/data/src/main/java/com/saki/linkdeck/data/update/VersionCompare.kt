// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

/**
 * 版本号比较：用于公告的 minVersion / maxVersion 过滤与「是否有新版」判定。
 *
 * 规则：忽略大小写 v 前缀与 + 构建号；按 . 分段做数值比较（缺段视为 0）；
 * 主版本相等时，带 -prerelease 的更小（1.0.0-beta1 < 1.0.0）。
 */
object VersionCompare {
    private data class Parts(val core: List<Int>, val pre: String?)

    fun normalize(raw: String?): String {
        val trimmed = raw?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
        return trimmed.substringBefore('+')
    }

    fun compare(a: String, b: String): Int {
        val left = split(a)
        val right = split(b)
        val size = maxOf(left.core.size, right.core.size)
        for (index in 0 until size) {
            val l = left.core.getOrElse(index) { 0 }
            val r = right.core.getOrElse(index) { 0 }
            if (l != r) return l.compareTo(r)
        }
        val leftPre = left.pre
        val rightPre = right.pre
        return when {
            leftPre == null && rightPre == null -> 0
            leftPre == null -> 1
            rightPre == null -> -1
            else -> leftPre.compareTo(rightPre)
        }
    }

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    /** 区间过滤：min / max 为空表示不限；边界含等号。 */
    fun inRange(version: String, min: String?, max: String?): Boolean {
        if (!min.isNullOrBlank() && compare(version, min) < 0) return false
        if (!max.isNullOrBlank() && compare(version, max) > 0) return false
        return true
    }

    private fun split(raw: String): Parts {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return Parts(emptyList(), null)
        val dash = normalized.indexOf('-')
        val corePart = if (dash >= 0) normalized.substring(0, dash) else normalized
        val prePart = if (dash >= 0) normalized.substring(dash + 1).takeIf { it.isNotBlank() } else null
        val core = corePart.split('.').map { segment ->
            val digits = segment.takeWhile { it.isDigit() }
            digits.toIntOrNull() ?: 0
        }
        return Parts(core, prePart)
    }
}
