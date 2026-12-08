// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.platform.huya

import com.saki.linkdeck.feature.live.Fixtures
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LiveProtocol
import com.saki.linkdeck.feature.live.platform.RoomStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HuyaParsersTest {

    @Test
    fun gameListIsSortedByPopularity() {
        val areas = HuyaParsers.areasFromGameList(Fixtures.obj("huya/areas/getGameList.json"))
        assertEquals(2, areas.size)
        assertEquals("1663", areas[0].id)
        assertEquals("game_0001", areas[0].name)
    }

    @Test
    fun liveListUsesShortRoomId() {
        val rooms = HuyaParsers.roomsFromList(Fixtures.obj("huya/areas/getLiveListByPage.gid1663.page1.json"))
        assertEquals(2, rooms.size)
        assertEquals("10000001", rooms[0].id)
        assertEquals("30000003", rooms[0].extraId)
        assertEquals("title_0001", rooms[0].title)
        assertEquals("user_0001", rooms[0].ownerName)
        assertEquals(1000L, rooms[0].online)
    }

    @Test
    fun searchPutsLivingRoomsFirst() {
        val rooms = HuyaParsers.roomsFromSearch(Fixtures.obj("huya/search/getSearchContent.json"))
        assertEquals(2, rooms.size)
        assertEquals("10000001", rooms[0].id)
        assertEquals("title_0001", rooms[0].title)
        assertEquals("user_0001", rooms[0].ownerName)
    }

    @Test
    fun liveRoomDetailExposesStatusAndPresenter() {
        val root = Fixtures.obj("huya/roomDetail/profileRoom.live.json")
        val detail = HuyaParsers.roomDetail(root, "10000001")
        assertEquals(RoomStatus.LIVE, detail.status)
        assertEquals("10000001", detail.room.id)
        assertEquals(1000L, detail.room.online)
        assertNull(detail.statusNote)
        assertEquals(20000002L, HuyaParsers.presenterUid(root))
    }

    @Test
    fun offlineReplayAndPaidRoomsAreDistinguished() {
        val offline = HuyaParsers.roomDetail(Fixtures.obj("huya/roomDetail/profileRoom.offline.json"), "10000001")
        assertEquals(RoomStatus.OFFLINE, offline.status)
        val replay = HuyaParsers.roomDetail(Fixtures.obj("huya/roomDetail/profileRoom.replay.json"), "10000001")
        assertEquals(RoomStatus.REPLAY, replay.status)
        val paid = HuyaParsers.roomDetail(Fixtures.obj("huya/roomDetail/profileRoom.paid.json"), "10000001")
        assertEquals(RoomStatus.ENCRYPTED_OR_PAID, paid.status)
        assertNotNull(paid.statusNote)
    }

    @Test
    fun missingRoomMapsToRoomNotFound() {
        assertThrows(LiveException.RoomNotFound::class.java) {
            HuyaParsers.envelopeData(Fixtures.obj("huya/roomDetail/profileRoom.422.json"), "10000001")
        }
    }

    @Test
    fun serverErrorMapsToParse() {
        assertThrows(LiveException.Parse::class.java) {
            HuyaParsers.envelopeData(Fixtures.obj("huya/errors/liveList.status500.json"), "1")
        }
    }

    @Test
    fun flvLinesExpandPerQualityAndAreHttps() {
        val urls = HuyaParsers.playUrls(Fixtures.obj("huya/playUrls/stream.flv.rateArray.json"))
        assertEquals(9, urls.size)
        val flv = urls.filter { it.protocol == LiveProtocol.FLV }
        assertEquals(8, flv.size)
        assertTrue(flv.all { it.usable })
        assertTrue(flv.all { it.url.startsWith("https://stream") && it.url.contains(".invalid/src/stream_0001.flv?") })
        assertEquals("AL1", flv[0].lineId)
        assertEquals("蓝光8M", flv[0].quality)
        assertEquals("0", flv[0].qualityId)
        assertTrue(!flv[0].url.contains("ratio="))
        val hd = flv.first { it.qualityId == "2000" && it.lineId == "AL1" }
        assertTrue(hd.url.contains("&ratio=2000"))
        assertEquals(1_700_000_000_000L, hd.expiresAtEpochMs)
        val hls = urls.filter { it.protocol == LiveProtocol.HLS }
        assertEquals(1, hls.size)
        assertTrue(hls.none { it.usable })
        assertTrue(hls.all { it.note != null })
    }

    @Test
    fun hlsOnlyStreamIsMarkedUnusable() {
        val urls = HuyaParsers.playUrls(Fixtures.obj("huya/playUrls/stream.hls.ratio2000.json"))
        assertEquals(1, urls.size)
        assertTrue(urls.none { it.usable })
        assertEquals(LiveProtocol.HLS, urls[0].protocol)
    }

    @Test
    fun offlineRoomHasNoPlayUrls() {
        assertTrue(HuyaParsers.playUrls(Fixtures.obj("huya/roomDetail/profileRoom.offline.json")).isEmpty())
    }
}
