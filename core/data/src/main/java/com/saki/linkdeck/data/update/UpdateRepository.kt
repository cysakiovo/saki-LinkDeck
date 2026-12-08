// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用内更新检查：匿名请求 GitHub releases/latest，带 ETag 与最小 6 小时间隔。
 *
 * - 间隔内不联网，直接用上次缓存并标记 skippedByInterval；
 * - 304 复用缓存；
 * - 2xx 解析后写入缓存；
 * - 网络失败回退缓存并带上 error 文案（不含任何令牌）。
 */
class UpdateRepository(
    private val prefs: UpdatePrefs,
    private val fetcher: TextFetcher = UrlConnectionTextFetcher,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun check(force: Boolean): UpdateCheckResult {
        val now = clock()
        val last = prefs.lastCheckEpochMs()
        if (!UpdateChecker.shouldCheck(last, now, force)) {
            return UpdateCheckResult(
                release = UpdateChecker.parseReleaseOrNull(prefs.cachedReleaseJson()),
                fromCache = true,
                skippedByInterval = true,
            )
        }
        val etag = prefs.etag()
        val response = try {
            withContext(Dispatchers.IO) { fetcher.get(RELEASE_URL, etag) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            return UpdateCheckResult(
                release = UpdateChecker.parseReleaseOrNull(prefs.cachedReleaseJson()),
                fromCache = true,
                error = error.message ?: error::class.java.simpleName,
            )
        }
        return when {
            response.code == 304 -> {
                prefs.save(response.etag ?: etag, prefs.cachedReleaseJson(), now)
                UpdateCheckResult(
                    release = UpdateChecker.parseReleaseOrNull(prefs.cachedReleaseJson()),
                    notModified = true,
                    fromCache = true,
                )
            }
            response.code in 200..299 -> {
                val release = runCatching { UpdateChecker.parseRelease(response.body) }.getOrNull()
                if (release == null) {
                    UpdateCheckResult(
                        release = UpdateChecker.parseReleaseOrNull(prefs.cachedReleaseJson()),
                        fromCache = true,
                        error = "malformed release json",
                    )
                } else {
                    prefs.save(response.etag, response.body, now)
                    UpdateCheckResult(release = release)
                }
            }
            else -> UpdateCheckResult(
                release = UpdateChecker.parseReleaseOrNull(prefs.cachedReleaseJson()),
                fromCache = true,
                error = "HTTP " + response.code,
            )
        }
    }

    suspend fun ignoredTag(): String? = prefs.ignoredTag()

    suspend fun ignore(tag: String) {
        prefs.setIgnoredTag(tag)
    }

    suspend fun clearIgnored() {
        prefs.setIgnoredTag(null)
    }

    companion object {
        const val RELEASE_URL = "https://api.github.com/repos/cysakiovo/saki-LinkDeck/releases/latest"
    }
}
