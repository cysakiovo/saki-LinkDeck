// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrityAnalyzerTest {

    private val video = IntegrityAnalyzer.parseTrack(
        0,
        "video/avc",
        1920,
        1080,
        30f,
        0,
        0,
        10_000_000L,
        5_000_000,
    )

    private val audio = IntegrityAnalyzer.parseTrack(
        1,
        "audio/mp4a-latm",
        0,
        0,
        0f,
        48_000,
        2,
        10_000_000L,
        128_000,
    )

    @Test
    fun parseTrackKeepsFields() {
        assertEquals(0, video.index)
        assertEquals("video/avc", video.mimeType)
        assertEquals(1920, video.width)
        assertEquals(1080, video.height)
        assertEquals(30f, video.frameRate, 0.0001f)
        assertTrue(video.isVideo)
        assertFalse(video.isAudio)
        assertTrue(audio.isAudio)
        assertFalse(audio.isVideo)
    }

    @Test
    fun parseTrackNormalizesMissingMime() {
        val track = IntegrityAnalyzer.parseTrack(2, null, 0, 0, 0f, 0, 0, 0L, 0)
        assertEquals("", track.mimeType)
    }

    @Test
    fun overallBitRateInKbps() {
        assertEquals(800, IntegrityAnalyzer.overallBitRate(1_000_000L, 10_000L))
        assertEquals(0, IntegrityAnalyzer.overallBitRate(0L, 10_000L))
        assertEquals(0, IntegrityAnalyzer.overallBitRate(1_000_000L, 0L))
    }

    @Test
    fun healthyMediaHasNoIssues() {
        val issues = IntegrityAnalyzer.issuesFor(
            ContainerType.MP4,
            listOf(video, audio),
            10_000L,
            1_000_000L,
        )
        assertTrue(issues.isEmpty())
    }

    @Test
    fun emptyTracksAreReported() {
        val issues = IntegrityAnalyzer.issuesFor(ContainerType.MP4, emptyList(), 10_000L, 1_000L)
        assertTrue(issues.any { it.contains("未解析到任何轨道") })
        assertTrue(issues.any { it.contains("没有视频轨") })
        assertTrue(issues.any { it.contains("没有音频轨") })
    }

    @Test
    fun zeroDurationAndSizeAreReported() {
        val issues = IntegrityAnalyzer.issuesFor(ContainerType.MP4, listOf(video, audio), 0L, 0L)
        assertTrue(issues.any { it.contains("时长") })
        assertTrue(issues.any { it.contains("文件大小") })
    }

    @Test
    fun brokenVideoResolutionIsReported() {
        val broken = IntegrityAnalyzer.parseTrack(0, "video/avc", 0, 0, 30f, 0, 0, 10_000_000L, 0)
        val issues = IntegrityAnalyzer.issuesFor(ContainerType.MP4, listOf(broken, audio), 10_000L, 1_000L)
        assertTrue(issues.any { it.contains("分辨率") })
    }

    @Test
    fun unsupportedContainerIsReported() {
        val issues = IntegrityAnalyzer.issuesFor(ContainerType.AVI, listOf(video, audio), 10_000L, 1_000L)
        assertTrue(issues.any { it.contains("Media3") })
    }

    @Test
    fun buildReportForSupportedContainer() {
        val report = IntegrityAnalyzer.build(
            "clip.mp4",
            ContainerType.MP4,
            listOf(video, audio),
            10_000L,
            1_000_000L,
        )
        assertEquals("clip.mp4", report.displayName)
        assertEquals(ContainerType.MP4, report.container)
        assertTrue(report.containerSupported)
        assertNull(report.unsupportedNote)
        assertEquals(800, report.overallBitRate)
        assertTrue(report.issues.isEmpty())
        assertTrue(report.isClean)
    }

    @Test
    fun buildReportForUnsupportedContainerCarriesNote() {
        val report = IntegrityAnalyzer.build(
            "clip.avi",
            ContainerType.AVI,
            listOf(video, audio),
            10_000L,
            1_000_000L,
        )
        assertFalse(report.containerSupported)
        assertNotNull(report.unsupportedNote)
        assertTrue(report.unsupportedNote!!.contains(IntegrityAnalyzer.SUPPORTED_CONTAINERS_TEXT))
        assertFalse(report.isClean)
    }
}
