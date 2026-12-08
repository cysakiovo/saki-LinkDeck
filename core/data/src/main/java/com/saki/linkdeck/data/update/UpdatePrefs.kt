// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

/**
 * 更新检查需要的持久化状态（由 :core:data 的 MePreferenceStore 实现，单测里用假实现）。
 */
interface UpdatePrefs {
    suspend fun lastCheckEpochMs(): Long
    suspend fun etag(): String?
    suspend fun cachedReleaseJson(): String?
    suspend fun ignoredTag(): String?
    suspend fun save(etag: String?, releaseJson: String?, checkedAt: Long)
    suspend fun setIgnoredTag(tag: String?)
}
