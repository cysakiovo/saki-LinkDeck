// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.platform

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveRegistryTest {

    @Test
    fun registryExposesExpectedPlatforms() {
        val ids = LiveRegistry.platforms.map { it.id }
        assertEquals(listOf("bilibili", "huya", "douyu", "custom", "douyin", "kuaishou", "youtube"), ids)
        assertEquals("bilibili", LiveRegistry.byId("bilibili")!!.id)
    }

    @Test
    fun capabilitiesMatchSliceScope() {
        val bilibili = LiveRegistry.byId("bilibili")!!
        assertTrue(bilibili.capabilities.playUrls)
        assertTrue(bilibili.capabilities.danmaku)
        assertTrue(bilibili.capabilities.search)
        assertTrue(bilibili.capabilities.searchIsLocalFilter)
        assertFalse(bilibili.capabilities.requiresCredential)
        val huya = LiveRegistry.byId("huya")!!
        assertTrue(huya.capabilities.playUrls)
        assertTrue(huya.capabilities.danmaku)
        assertFalse(huya.capabilities.recommend)
        val douyu = LiveRegistry.byId("douyu")!!
        assertTrue(douyu.capabilities.areas)
        assertFalse(douyu.capabilities.playUrls)
        assertFalse(douyu.capabilities.danmaku)
        assertFalse(douyu.capabilities.search)
        for (id in listOf("douyin", "kuaishou", "youtube")) {
            val placeholder = LiveRegistry.byId(id)!!
            assertFalse(placeholder.capabilities.playUrls)
            assertFalse(placeholder.capabilities.danmaku)
            assertNotNull(placeholder.capabilities.notes)
        }
    }

    @Test
    fun customUrlAcceptsHttpsAndRejectsCleartext() = runBlocking {
        val custom = LiveRegistry.byId("custom")!!
        val hls = custom.playUrls("https://stream.invalid/live/0001.m3u8")
        assertEquals(1, hls.size)
        assertEquals(LiveProtocol.HLS, hls[0].protocol)
        assertTrue(hls[0].usable)
        val flv = custom.playUrls("https://stream.invalid/live/0001.flv")
        assertEquals(LiveProtocol.FLV, flv[0].protocol)
        val cleartext = custom.playUrls("http://stream.invalid/live/0001.flv")
        assertFalse(cleartext[0].usable)
        assertTrue(cleartext[0].note!!.contains("Q2"))
    }

    @Test
    fun unsupportedMethodsThrow() {
        val douyu = LiveRegistry.byId("douyu")!!
        assertThrows(LiveException.Unsupported::class.java) {
            runBlocking { douyu.playUrls("10000001") }
            Unit
        }
        assertThrows(LiveException.Unsupported::class.java) {
            runBlocking { douyu.search("keyword", 1) }
            Unit
        }
        assertThrows(LiveException.Unsupported::class.java) {
            runBlocking { douyu.danmakuSource().run("10000001", null) { } }
            Unit
        }
    }
}
