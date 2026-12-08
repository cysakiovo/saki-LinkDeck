// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.announcement

import com.saki.linkdeck.data.update.Json
import com.saki.linkdeck.data.update.VersionCompare

/**
 * 公告数据模型与解析（字段口径见 docs/announcements.md）。
 *
 * 字段：id / date / title / body 必填；important / minVersion / maxVersion / url 可选。
 * schemaVersion 目前为 1，遇到不认识的版本整份文件作废（返回 null，由调用方回退缓存）。
 */
data class Announcement(
    val id: String,
    val date: String,
    val title: String,
    val body: String,
    val important: Boolean,
    val minVersion: String?,
    val maxVersion: String?,
    val url: String?,
)

object AnnouncementParser {
    const val SUPPORTED_SCHEMA_VERSION = 1

    fun parse(json: String): List<Announcement>? {
        val root = runCatching { Json.parse(json) }.getOrNull() ?: return null
        val schema = root.int("schemaVersion") ?: return null
        if (schema != SUPPORTED_SCHEMA_VERSION) return null
        val array = root.arr("announcements")?.items ?: return emptyList()
        return array.mapNotNull { item ->
            val id = item.string("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val date = item.string("date")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = item.string("title") ?: return@mapNotNull null
            val body = item.string("body") ?: return@mapNotNull null
            Announcement(
                id = id,
                date = date,
                title = title,
                body = body,
                important = item.bool("important") ?: false,
                minVersion = item.string("minVersion")?.takeIf { it.isNotBlank() },
                maxVersion = item.string("maxVersion")?.takeIf { it.isNotBlank() },
                url = item.string("url")?.takeIf { it.isNotBlank() },
            )
        }
    }

    fun filterByVersion(items: List<Announcement>, version: String): List<Announcement> =
        items.filter { VersionCompare.inRange(version, it.minVersion, it.maxVersion) }

    fun sortByDateDesc(items: List<Announcement>): List<Announcement> =
        items.sortedByDescending { it.date }
}
