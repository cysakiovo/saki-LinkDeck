// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.platform.douyu

import com.saki.linkdeck.feature.live.Fixtures
import com.saki.linkdeck.feature.live.json.long
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.RoomStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DouyuParsersTest {

    @Test
    fun navTreeMapsParentsAndChildren() {
        val areas = DouyuParsers.areasFromNav(Fixtures.obj("douyu/areas/getLeftNav.json"))
        assertEquals(2, areas.size)
        assertEquals("cate_0001", areas[0].name)
        assertEquals(2, areas[0].children.size)
        assertEquals("1", areas[0].children[0].id)
        assertEquals("area_0001", areas[0].children[0].name)
    }

    @Test
    fun mixListMapsRooms() {
        val rooms = DouyuParsers.roomsFromMixList(Fixtures.obj("douyu/areas/mixList.0_0.page1.json"))
        assertEquals(2, rooms.size)
        assertEquals("10000001", rooms[0].id)
        assertEquals("title_0001", rooms[0].title)
        assertEquals("user_0001", rooms[0].ownerName)
        assertNotNull(rooms[0].online)
        val paged = DouyuParsers.roomsFromMixList(Fixtures.obj("douyu/areas/mixList.2_1.page1.json"))
        assertEquals(1, paged.size)
    }

    @Test
    fun mixListErrorMapsToParse() {
        assertThrows(LiveException.Parse::class.java) {
            DouyuParsers.roomsFromMixList(Fixtures.obj("douyu/errors/mixList.error.json"))
        }
    }

    @Test
    fun openApiListMapsRooms() {
        val rooms = DouyuParsers.roomsFromOpenApi(Fixtures.obj("douyu/openapi/live.cid1.page1.json"))
        assertEquals(2, rooms.size)
        assertEquals("10000001", rooms[0].id)
        assertEquals("title_0001", rooms[0].title)
        assertEquals("user_0001", rooms[0].ownerName)
        assertEquals(0L, Fixtures.obj("douyu/openapi/room.json").long("error"))
    }

    @Test
    fun roomDetailStates() {
        val live = DouyuParsers.roomDetail(Fixtures.obj("douyu/roomDetail/betard.live.json"), "10000001")
        assertEquals(RoomStatus.LIVE, live.status)
        assertEquals("10000001", live.room.id)
        assertEquals("title_0001", live.room.title)
        assertEquals("user_0001", live.room.ownerName)
        val offline = DouyuParsers.roomDetail(Fixtures.obj("douyu/roomDetail/betard.offline.json"), "10000001")
        assertEquals(RoomStatus.OFFLINE, offline.status)
        val paid = DouyuParsers.roomDetail(Fixtures.obj("douyu/roomDetail/betard.paid.json"), "10000001")
        assertEquals(RoomStatus.ENCRYPTED_OR_PAID, paid.status)
    }
}
