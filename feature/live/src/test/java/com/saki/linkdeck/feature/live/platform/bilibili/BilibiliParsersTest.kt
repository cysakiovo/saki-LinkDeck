// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.platform.bilibili

import com.saki.linkdeck.feature.live.Fixtures
import com.saki.linkdeck.feature.live.json.asArray
import com.saki.linkdeck.feature.live.json.arr
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LiveProtocol
import com.saki.linkdeck.feature.live.platform.RoomStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BilibiliParsersTest {

    private val nowMs = 1_700_000_000_000L

    @Test
    fun recommendListMapsToRooms() {
        val data = BilibiliParsers.envelope(Fixtures.obj("bilibili/recommend/getMoreRecList.page1.json"))
        val rooms = BilibiliParsers.roomsFromArray(data.arr("recommend_room_list"))
        assertEquals(2, rooms.size)
        val first = rooms[0]
        assertEquals("bilibili", first.platformId)
        assertEquals("10000001", first.id)
        assertEquals("title_0001", first.title)
        assertEquals("user_0001", first.ownerName)
        assertEquals(1000L, first.online)
        assertEquals("area_0001", first.areaName)
        assertTrue(first.ownerAvatar!!.startsWith("https://example.invalid/"))
    }

    @Test
    fun areaTreeMapsToParentsAndChildren() {
        val data = BilibiliParsers.envelopeValue(Fixtures.obj("bilibili/areas/areaList.json"))
        val areas = BilibiliParsers.areasFromTree(data)
        assertEquals(2, areas.size)
        assertEquals("9", areas[0].id)
        assertEquals("area_parent_0001", areas[0].name)
        assertEquals("1", areas[0].children[0].id)
        assertEquals("9", areas[0].children[0].parentId)
    }

    @Test
    fun areaRoomListMapsToRooms() {
        val items = BilibiliParsers.envelopeValue(Fixtures.obj("bilibili/areas/roomList.parent9.cate0.page1.json")).asArray()
        val rooms = BilibiliParsers.roomsFromArray(items)
        assertEquals(2, rooms.size)
        assertEquals("10000001", rooms[0].id)
        assertEquals("area_0001", rooms[0].areaName)
    }

    @Test
    fun roomDetailMergesInfoAndPlayInfo() {
        val info = BilibiliParsers.envelope(Fixtures.obj("bilibili/roomDetail/get_info.live.json"))
        val play = BilibiliParsers.envelope(Fixtures.obj("bilibili/roomDetail/getRoomPlayInfo.live.json"))
        val detail = BilibiliParsers.roomDetail(info, play, "10000001")
        assertEquals(RoomStatus.LIVE, detail.status)
        assertEquals("10000001", detail.room.id)
        assertEquals("title_0001", detail.room.title)
        assertEquals(1000L, detail.room.online)
        assertEquals("area_0001", detail.room.areaName)
        assertNull(detail.statusNote)
    }

    @Test
    fun roomDetailWithoutPlayInfoFallsBackToInfoStatus() {
        val info = BilibiliParsers.envelope(Fixtures.obj("bilibili/roomDetail/get_info.offline.json"))
        val detail = BilibiliParsers.roomDetail(info, null, "10000001")
        assertEquals(RoomStatus.OFFLINE, detail.status)
        assertEquals("主播未开播", detail.statusNote)
    }

    @Test
    fun encryptedRoomIsReportedAsEncrypted() {
        val info = BilibiliParsers.envelope(Fixtures.obj("bilibili/roomDetail/get_info.live.json"))
        val play = BilibiliParsers.envelope(Fixtures.obj("bilibili/roomDetail/getRoomPlayInfo.locked.json"))
        val detail = BilibiliParsers.roomDetail(info, play, "10000001")
        assertEquals(RoomStatus.ENCRYPTED_OR_PAID, detail.status)
        assertNotNull(detail.statusNote)
    }

    @Test
    fun playUrlsV2ExposeLinesProtocolsAndExpiry() {
        val data = BilibiliParsers.envelope(Fixtures.obj("bilibili/playUrls/getRoomPlayInfo.flv.avc.qn250.json"))
        val urls = BilibiliParsers.playUrlsFromV2(data, nowMs)
        assertEquals(3, urls.size)
        assertEquals(LiveProtocol.FLV, urls[0].protocol)
        assertEquals("avc", urls[0].codec)
        assertEquals("250", urls[0].qualityId)
        assertEquals("line1", urls[0].lineId)
        assertEquals("line2", urls[1].lineId)
        assertEquals(LiveProtocol.HLS, urls[2].protocol)
        assertTrue(urls[0].quality.isNotEmpty())
        assertTrue(urls[0].url.startsWith("https://stream.invalid/live-bvc/"))
        assertTrue(urls[0].url.contains("expires=1700003600"))
        assertEquals(1_700_003_600_000L, urls[0].expiresAtEpochMs)
        assertTrue(urls.all { it.usable })
    }

    @Test
    fun playUrlsV2UseStreamTtlWhenPresent() {
        val data = BilibiliParsers.envelope(Fixtures.obj("bilibili/playUrls/getRoomPlayInfo.hls.hevc.qn10000.json"))
        val urls = BilibiliParsers.playUrlsFromV2(data, nowMs)
        assertTrue(urls.isNotEmpty())
        assertEquals(LiveProtocol.HLS, urls[0].protocol)
        assertEquals("hevc", urls[0].codec)
        assertEquals("10000", urls[0].qualityId)
        assertEquals("原画", urls[0].quality)
        assertEquals(nowMs + 3_600_000L, urls[0].expiresAtEpochMs)
    }

    @Test
    fun playUrlsV1FallbackRewritesSchemeToHttps() {
        val data = BilibiliParsers.envelope(Fixtures.obj("bilibili/playUrls/playUrl.v1.json"))
        val urls = BilibiliParsers.playUrlsFromV1(data)
        assertEquals(1, urls.size)
        assertEquals("10000", urls[0].qualityId)
        assertEquals("原画", urls[0].quality)
        assertEquals("v1-1", urls[0].lineId)
        assertTrue(urls[0].url.startsWith("https://stream.invalid/"))
        assertTrue(urls[0].usable)
    }

    @Test
    fun riskControlCodeMapsToRiskControlException() {
        val error = assertThrows(LiveException.RiskControl::class.java) {
            BilibiliParsers.envelopeValue(Fixtures.obj("bilibili/errors/search.-412.json"))
        }
        assertEquals(-412, error.remoteCode)
    }

    @Test
    fun roomNotFoundCodeMapsToRoomNotFound() {
        assertThrows(LiveException.RoomNotFound::class.java) {
            BilibiliParsers.envelopeValue(Fixtures.obj("bilibili/errors/get_info.19002003.json"))
        }
    }

    @Test
    fun otherErrorCodeMapsToParse() {
        assertThrows(LiveException.Parse::class.java) {
            BilibiliParsers.envelopeValue(Fixtures.obj("bilibili/errors/playUrl.-400.json"))
        }
    }
}
