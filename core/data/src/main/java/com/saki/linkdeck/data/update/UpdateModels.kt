// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

/** Release 资产（只取下载所需字段）。 */
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val contentType: String?,
)

/** GitHub releases/latest 的最小解析结果。 */
data class ReleaseInfo(
    val tagName: String,
    val name: String?,
    val body: String,
    val htmlUrl: String?,
    val publishedAt: String?,
    val assets: List<ReleaseAsset>,
    val prerelease: Boolean,
    val draft: Boolean,
) {
    val version: String get() = VersionCompare.normalize(tagName)

    fun apkAsset(): ReleaseAsset? = UpdateChecker.selectApk(assets)

    fun sha256AssetFor(asset: ReleaseAsset): ReleaseAsset? = UpdateChecker.findSha256(assets, asset)
}

data class UpdateCheckResult(
    val release: ReleaseInfo?,
    val notModified: Boolean = false,
    val fromCache: Boolean = false,
    val skippedByInterval: Boolean = false,
    val error: String? = null,
)
