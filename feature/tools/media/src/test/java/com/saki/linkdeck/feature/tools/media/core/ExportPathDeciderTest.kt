// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportPathDeciderTest {

    private fun source(
        videoMime: String? = "video/avc",
        audioMime: String? = "audio/mp4a-latm",
        width: Int = 1920,
        height: Int = 1080,
        sampleRate: Int = 48_000,
        channelCount: Int = 2,
    ): MediaSourceInfo {
        val tracks = ArrayList<TrackInfo>()
        if (videoMime != null) {
            tracks.add(
                IntegrityAnalyzer.parseTrack(0, videoMime, width, height, 30f, 0, 0, 10_000_000L, 5_000_000),
            )
        }
        if (audioMime != null) {
            tracks.add(
                IntegrityAnalyzer.parseTrack(1, audioMime, 0, 0, 0f, sampleRate, channelCount, 10_000_000L, 128_000),
            )
        }
        return MediaSourceInfo(
            container = ContainerType.MP4,
            tracks = tracks,
            durationMs = 10_000L,
            fileSizeBytes = 12_345_678L,
        )
    }

    private fun decide(spec: EditSpec, outputMime: String = "video/mp4", src: MediaSourceInfo? = source()) =
        ExportPathDecider.decide(listOf(ExportItemInput(spec, src)), outputMime)

    @Test
    fun untouchedCompatibleSourceIsRemuxed() {
        val decision = decide(EditSpec.DEFAULT)
        assertEquals(ExportPath.REMUX, decision.path)
        assertTrue(decision.isRemux)
        assertTrue(decision.reasons.isEmpty())
        assertFalse(decision.trimLossless)
    }

    @Test
    fun plainTrimStaysLossless() {
        val decision = decide(EditSpec(timeRange = TimeRange(1_000L, 5_000L)))
        assertEquals(ExportPath.REMUX, decision.path)
        assertTrue(decision.trimLossless)
    }

    @Test
    fun exactTrimForcesReencode() {
        val decision = decide(EditSpec(timeRange = TimeRange(1_000L, 5_000L), exactTrim = true))
        assertEquals(ExportPath.REENCODE, decision.path)
        assertFalse(decision.trimLossless)
    }

    @Test
    fun videoEffectsForceReencode() {
        assertEquals(ExportPath.REENCODE, decide(EditSpec(color = ColorSpec(saturation = 1.5f))).path)
        assertEquals(ExportPath.REENCODE, decide(EditSpec(crop = CropRect(0f, 0f, 0.5f, 1f))).path)
        assertEquals(ExportPath.REENCODE, decide(EditSpec(rotationQuarterTurns = 1)).path)
        assertEquals(ExportPath.REENCODE, decide(EditSpec(targetHeight = 720)).path)
        assertEquals(
            ExportPath.REENCODE,
            decide(EditSpec(watermark = WatermarkSpec(text = "LinkDeck"))).path,
        )
    }

    @Test
    fun audioEffectsForceReencode() {
        assertEquals(ExportPath.REENCODE, decide(EditSpec(speed = 2f)).path)
        assertEquals(ExportPath.REENCODE, decide(EditSpec(volume = 0.5f)).path)
        assertEquals(ExportPath.REENCODE, decide(EditSpec(mute = true)).path)
        assertEquals(ExportPath.REENCODE, decide(EditSpec(removeAudio = true)).path)
    }

    @Test
    fun incompatibleCodecsForceReencode() {
        assertEquals(
            ExportPath.REENCODE,
            decide(EditSpec.DEFAULT, src = source(videoMime = "video/x-vnd.on2.vp8")).path,
        )
        assertEquals(
            ExportPath.REENCODE,
            decide(EditSpec.DEFAULT, src = source(audioMime = "audio/ac3")).path,
        )
    }

    @Test
    fun unknownSourceFallsBackToReencode() {
        val decision = decide(EditSpec.DEFAULT, src = null)
        assertEquals(ExportPath.REENCODE, decision.path)
        assertTrue(decision.reasons.isNotEmpty())
    }

    @Test
    fun audioOnlyExtractionCanRemux() {
        val decision = decide(EditSpec(removeVideo = true), outputMime = "audio/mp4")
        assertEquals(ExportPath.REMUX, decision.path)
    }

    @Test
    fun unsupportedOutputContainerForcesReencode() {
        assertEquals(ExportPath.REENCODE, decide(EditSpec.DEFAULT, outputMime = "video/webm").path)
    }

    @Test
    fun emptyInputIsRejectedAsReencode() {
        val decision = ExportPathDecider.decide(emptyList(), "video/mp4")
        assertEquals(ExportPath.REENCODE, decision.path)
        assertTrue(decision.reasons.isNotEmpty())
    }

    @Test
    fun compatibleSegmentsCanBeConcatenatedWithoutReencode() {
        val items = listOf(
            ExportItemInput(EditSpec.DEFAULT, source()),
            ExportItemInput(EditSpec.DEFAULT, source()),
        )
        assertEquals(ExportPath.REMUX, ExportPathDecider.decide(items, "video/mp4").path)
    }

    @Test
    fun mismatchedSegmentsForceReencode() {
        val items = listOf(
            ExportItemInput(EditSpec.DEFAULT, source()),
            ExportItemInput(EditSpec.DEFAULT, source(width = 1280, height = 720)),
        )
        val decision = ExportPathDecider.decide(items, "video/mp4")
        assertEquals(ExportPath.REENCODE, decision.path)
        assertTrue(decision.reasons.any { it.contains("分辨率") })
    }

    @Test
    fun mismatchedAudioParametersForceReencode() {
        val items = listOf(
            ExportItemInput(EditSpec.DEFAULT, source()),
            ExportItemInput(EditSpec.DEFAULT, source(sampleRate = 44_100, channelCount = 1)),
        )
        val decision = ExportPathDecider.decide(items, "video/mp4")
        assertEquals(ExportPath.REENCODE, decision.path)
        assertTrue(decision.reasons.any { it.contains("采样参数") })
    }
}
