// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

/**
 * 更新检查的纯逻辑：检查间隔、release 解析、资产挑选。单测直接覆盖这里。
 */
object UpdateChecker {
    /** 最小检查间隔：6 小时。 */
    const val MIN_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L

    fun shouldCheck(lastCheckEpochMs: Long, nowEpochMs: Long, force: Boolean): Boolean {
        if (force) return true
        if (lastCheckEpochMs <= 0L) return true
        if (nowEpochMs < lastCheckEpochMs) return true
        return nowEpochMs - lastCheckEpochMs >= MIN_INTERVAL_MS
    }

    fun parseRelease(json: String): ReleaseInfo {
        val root = Json.parse(json)
        val tag = root.string("tag_name")?.takeIf { it.isNotBlank() }
            ?: throw JsonParseException("tag_name missing")
        val assets = root.arr("assets")?.items?.mapNotNull { item ->
            val name = item.string("name") ?: return@mapNotNull null
            val url = item.string("browser_download_url") ?: return@mapNotNull null
            ReleaseAsset(
                name = name,
                downloadUrl = url,
                sizeBytes = item.long("size") ?: 0L,
                contentType = item.string("content_type"),
            )
        }.orEmpty()
        return ReleaseInfo(
            tagName = tag,
            name = root.string("name"),
            body = root.string("body").orEmpty(),
            htmlUrl = root.string("html_url"),
            publishedAt = root.string("published_at"),
            assets = assets,
            prerelease = root.bool("prerelease") ?: false,
            draft = root.bool("draft") ?: false,
        )
    }

    fun parseReleaseOrNull(json: String?): ReleaseInfo? =
        if (json.isNullOrBlank()) null else runCatching { parseRelease(json) }.getOrNull()

    /** 取第一个 .apk 资产（忽略大小写）。 */
    fun selectApk(assets: List<ReleaseAsset>): ReleaseAsset? =
        assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }

    /** 约定：<apk 名>.sha256；找不到就返回 null（记为待决问题，不做校验）。 */
    fun findSha256(assets: List<ReleaseAsset>, apk: ReleaseAsset): ReleaseAsset? {
        val expected = (apk.name + ".sha256").lowercase()
        return assets.firstOrNull { it.name.lowercase() == expected }
            ?: assets.firstOrNull {
                it.name.endsWith(".sha256", ignoreCase = true) &&
                    it.name.startsWith(apk.name, ignoreCase = true)
            }
    }
}
