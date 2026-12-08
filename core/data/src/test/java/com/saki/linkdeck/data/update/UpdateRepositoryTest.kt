// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class UpdateRepositoryTest {
    private class FakePrefs(
        var last: Long = 0L,
        var etagValue: String? = null,
        var cached: String? = null,
        var ignored: String? = null,
    ) : UpdatePrefs {
        var saveCount = 0

        override suspend fun lastCheckEpochMs(): Long = last
        override suspend fun etag(): String? = etagValue
        override suspend fun cachedReleaseJson(): String? = cached
        override suspend fun ignoredTag(): String? = ignored

        override suspend fun save(etag: String?, releaseJson: String?, checkedAt: Long) {
            saveCount++
            etagValue = etag
            cached = releaseJson
            last = checkedAt
        }

        override suspend fun setIgnoredTag(tag: String?) {
            ignored = tag
        }
    }

    private class FakeFetcher(
        private val response: HttpTextResponse,
        private val failure: Exception? = null,
    ) : TextFetcher {
        var calls = 0
        var seenUrl: String? = null
        var seenEtag: String? = null

        override fun get(url: String, etag: String?): HttpTextResponse {
            calls++
            seenUrl = url
            seenEtag = etag
            failure?.let { throw it }
            return response
        }
    }

    private val releaseJson = """{"tag_name":"v1.1.0","name":"v1.1.0","body":"notes","html_url":"https://example.invalid/release","published_at":"2026-12-08T00:00:00Z","prerelease":false,"draft":false,"assets":[{"name":"saki-LinkDeck-1.1.0.apk","browser_download_url":"https://example.invalid/a.apk","size":123,"content_type":"application/vnd.android.package-archive"},{"name":"saki-LinkDeck-1.1.0.apk.sha256","browser_download_url":"https://example.invalid/a.sha256","size":64}]}"""

    private fun repo(prefs: UpdatePrefs, fetcher: TextFetcher, now: Long = NOW) =
        UpdateRepository(prefs, fetcher, { now })

    @Test
    fun withinIntervalSkipsNetwork() {
        runTest {
            val prefs = FakePrefs(last = NOW - 1_000L, cached = releaseJson)
            val fetcher = FakeFetcher(HttpTextResponse(200, releaseJson, "e1"))
            val result = repo(prefs, fetcher).check(force = false)
            assertEquals(0, fetcher.calls)
            assertTrue(result.skippedByInterval)
            assertTrue(result.fromCache)
            assertEquals("v1.1.0", result.release?.tagName)
            assertEquals(0, prefs.saveCount)
        }
    }

    @Test
    fun forceChecksEvenInsideInterval() {
        runTest {
            val prefs = FakePrefs(last = NOW - 1_000L)
            val fetcher = FakeFetcher(HttpTextResponse(200, releaseJson, "e1"))
            val result = repo(prefs, fetcher).check(force = true)
            assertEquals(1, fetcher.calls)
            assertEquals(UpdateRepository.RELEASE_URL, fetcher.seenUrl)
            assertFalse(result.fromCache)
            assertFalse(result.skippedByInterval)
            assertEquals("v1.1.0", result.release?.tagName)
            assertEquals(1, prefs.saveCount)
            assertEquals(releaseJson, prefs.cached)
            assertEquals("e1", prefs.etagValue)
            assertEquals(NOW, prefs.last)
        }
    }

    @Test
    fun notModifiedReusesCacheAndKeepsEtag() {
        runTest {
            val prefs = FakePrefs(etagValue = "old", cached = releaseJson)
            val fetcher = FakeFetcher(HttpTextResponse(304, "", null))
            val result = repo(prefs, fetcher).check(force = false)
            assertEquals("old", fetcher.seenEtag)
            assertTrue(result.notModified)
            assertTrue(result.fromCache)
            assertEquals("v1.1.0", result.release?.tagName)
            assertEquals(1, prefs.saveCount)
            assertEquals("old", prefs.etagValue)
        }
    }

    @Test
    fun malformedJsonFallsBackToCache() {
        runTest {
            val prefs = FakePrefs(cached = releaseJson)
            val fetcher = FakeFetcher(HttpTextResponse(200, "not-json", null))
            val result = repo(prefs, fetcher).check(force = false)
            assertEquals("malformed release json", result.error)
            assertTrue(result.fromCache)
            assertEquals("v1.1.0", result.release?.tagName)
            assertEquals(0, prefs.saveCount)
        }
    }

    @Test
    fun httpErrorFallsBackToCache() {
        runTest {
            val prefs = FakePrefs(cached = releaseJson)
            val fetcher = FakeFetcher(HttpTextResponse(500, "", null))
            val result = repo(prefs, fetcher).check(force = false)
            assertEquals("HTTP 500", result.error)
            assertTrue(result.fromCache)
            assertEquals("v1.1.0", result.release?.tagName)
        }
    }

    @Test
    fun networkFailureFallsBackToCache() {
        runTest {
            val prefs = FakePrefs(cached = releaseJson)
            val fetcher = FakeFetcher(HttpTextResponse(200, "", null), IOException("boom"))
            val result = repo(prefs, fetcher).check(force = false)
            assertEquals("boom", result.error)
            assertTrue(result.fromCache)
            assertEquals("v1.1.0", result.release?.tagName)
        }
    }

    @Test
    fun failureWithoutCacheYieldsNullRelease() {
        runTest {
            val prefs = FakePrefs()
            val fetcher = FakeFetcher(HttpTextResponse(200, "", null), IOException("boom"))
            val result = repo(prefs, fetcher).check(force = false)
            assertNull(result.release)
            assertEquals("boom", result.error)
        }
    }

    @Test
    fun ignoreAndClearIgnored() {
        runTest {
            val prefs = FakePrefs()
            val repository = repo(prefs, FakeFetcher(HttpTextResponse(200, releaseJson, null)))
            repository.ignore("v1.1.0")
            assertEquals("v1.1.0", repository.ignoredTag())
            repository.clearIgnored()
            assertNull(repository.ignoredTag())
        }
    }

    @Test
    fun parseReleaseReadsAssets() {
        val release = UpdateChecker.parseRelease(releaseJson)
        assertEquals("v1.1.0", release.tagName)
        assertEquals("notes", release.body)
        assertFalse(release.prerelease)
        assertFalse(release.draft)
        assertEquals(2, release.assets.size)
        val apk = UpdateChecker.selectApk(release.assets)
        assertNotNull(apk)
        assertEquals("saki-LinkDeck-1.1.0.apk", apk?.name)
        assertEquals(123L, apk?.sizeBytes)
        val sha = UpdateChecker.findSha256(release.assets, apk!!)
        assertEquals("saki-LinkDeck-1.1.0.apk.sha256", sha?.name)
        assertNull(UpdateChecker.parseReleaseOrNull(null))
        assertNull(UpdateChecker.parseReleaseOrNull("{"))
    }

    @Test
    fun shouldCheckRespectsSixHours() {
        assertTrue(UpdateChecker.shouldCheck(0L, NOW, false))
        assertFalse(UpdateChecker.shouldCheck(NOW - UpdateChecker.MIN_INTERVAL_MS + 1L, NOW, false))
        assertTrue(UpdateChecker.shouldCheck(NOW - UpdateChecker.MIN_INTERVAL_MS, NOW, false))
        assertTrue(UpdateChecker.shouldCheck(NOW, NOW - 1L, false))
        assertTrue(UpdateChecker.shouldCheck(NOW, NOW, true))
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
    }
}
