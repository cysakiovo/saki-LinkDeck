// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.player

import com.saki.linkdeck.feature.live.platform.LiveProtocol
import com.saki.linkdeck.feature.live.platform.PlayUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class LivePlayerSupportTest {

    private fun url(expires: Long?, protocol: LiveProtocol = LiveProtocol.FLV) = PlayUrl(
        url = "https://stream.invalid/live/0001.flv",
        protocol = protocol,
        quality = "原画",
        qualityId = "10000",
        lineId = "line1",
        expiresAtEpochMs = expires,
    )

    @Test
    fun expiryUsesOneMinuteMargin() {
        val now = 1_700_000_000_000L
        assertFalse(LivePlayerSupport.isExpired(url(now + 120_000L), now))
        assertTrue(LivePlayerSupport.isExpired(url(now + 30_000L), now))
        assertTrue(LivePlayerSupport.isExpired(url(now - 1L), now))
        assertFalse(LivePlayerSupport.isExpired(url(null), now))
    }

    @Test
    fun networkErrorsAreClassifiedAsNetwork() {
        assertEquals(PlaybackFailure.NETWORK, LivePlayerSupport.classify(UnknownHostException("dns")))
        assertEquals(PlaybackFailure.NETWORK, LivePlayerSupport.classify(ConnectException("refused")))
        assertEquals(PlaybackFailure.NETWORK, LivePlayerSupport.classify(SocketTimeoutException("timeout")))
        assertEquals(PlaybackFailure.NETWORK, LivePlayerSupport.classify(IOException("io")))
        assertEquals(PlaybackFailure.UNKNOWN, LivePlayerSupport.classify(IllegalStateException("x")))
        assertEquals(PlaybackFailure.UNKNOWN, LivePlayerSupport.classify(null))
    }

    @Test
    fun messagesAreReadableAndLeakNothing() {
        for (failure in PlaybackFailure.values()) {
            val text = LivePlayerSupport.message(failure)
            assertTrue(text.isNotEmpty())
            assertFalse(text.contains("wsSecret"))
            assertFalse(text.contains("http"))
        }
    }

    @Test
    fun hlsTuningCarriesLowLatencyConfiguration() {
        // MediaItem 需要 android.net.Uri，纯 JVM 单测里是 stub，所以断言抽出来的纯参数。
        val hls = LivePlayerSupport.tuning(LiveProtocol.HLS)
        assertNotNull(hls)
        assertEquals(3000L, hls!!.targetOffsetMs)
        assertEquals(1500L, hls.minOffsetMs)
        assertEquals(6000L, hls.maxOffsetMs)
        assertEquals(1.0f, hls.minPlaybackSpeed, 0.0f)
        assertEquals(1.1f, hls.maxPlaybackSpeed, 0.0f)
        assertNull(LivePlayerSupport.tuning(LiveProtocol.FLV))
    }
}
