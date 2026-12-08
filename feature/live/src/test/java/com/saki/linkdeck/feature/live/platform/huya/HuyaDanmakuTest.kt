// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.platform.huya

import com.saki.linkdeck.feature.live.Fixtures
import com.saki.linkdeck.feature.live.platform.DanmakuEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HuyaDanmakuTest {

    private val source = HuyaDanmakuSource()

    private fun frame(name: String) = Fixtures.bytes("huya/danmaku/frames/" + name)

    private fun num(fields: Map<Int, TarsValue>, tag: Int): Long = (fields[tag] as TarsValue.Num).value

    private fun text(fields: Map<Int, TarsValue>, tag: Int): String = (fields[tag] as TarsValue.Text).value

    private fun blob(fields: Map<Int, TarsValue>, tag: Int): ByteArray = (fields[tag] as TarsValue.Blob).value

    @Test
    fun wupRequestsCarryServantAndFunction() {
        val living = parseTarsStruct(frame("wup_getLivingInfo.bin"))
        assertEquals(3L, num(living, 0))
        val livingWup = parseTarsStruct(blob(living, 1))
        assertEquals("huyaliveui", text(livingWup, 4))
        assertEquals("getLivingInfo", text(livingWup, 5))
        val launch = parseTarsStruct(frame("wup_doLaunch.bin"))
        assertEquals(3L, num(launch, 0))
        val launchWup = parseTarsStruct(blob(launch, 1))
        assertEquals("liveui", text(launchWup, 4))
        assertEquals("doLaunch", text(launchWup, 5))
    }

    @Test
    fun registerGroupPacketCarriesBothGroups() {
        val fields = parseTarsStruct(frame("registerGroup.bin"))
        assertEquals(16L, num(fields, 0))
        val body = parseTarsStruct(blob(fields, 1))
        val groups = (body[0] as TarsValue.Items).items.map { (it as TarsValue.Text).value }
        assertEquals(listOf("live:20000002", "chat:20000002"), groups)
    }

    @Test
    fun heartbeatPacketUsesCommandFive() {
        assertEquals(5L, num(parseTarsStruct(frame("heartbeat.bin")), 0))
    }

    @Test
    fun messageNoticeMapsToChat() {
        val fields = parseTarsStruct(frame("msgPush_messageNotice.bin"))
        assertEquals(7L, num(fields, 0))
        val event = source.mapPush(blob(fields, 1))
        assertTrue(event is DanmakuEvent.Chat)
        event as DanmakuEvent.Chat
        assertEquals("user_0001", event.user)
        assertEquals("danmaku_0001", event.text)
    }

    @Test
    fun attendeeCountMapsToOnline() {
        val fields = parseTarsStruct(frame("msgPush_attendeeCount.bin"))
        val event = source.mapPush(blob(fields, 1))
        assertTrue(event is DanmakuEvent.Online)
        assertTrue((event as DanmakuEvent.Online).count > 0L)
    }

    @Test
    fun unknownPushIsIgnored() {
        val fields = parseTarsStruct(frame("msgPush_unknown.bin"))
        assertNull(source.mapPush(blob(fields, 1)))
    }

    @Test
    fun encoderProducesParseablePackets() {
        val heartbeat = parseTarsStruct(source.commandPacket(5, ByteArray(0), 7L))
        assertEquals(5L, num(heartbeat, 0))
        assertEquals(7L, num(heartbeat, 2))
        val wup = parseTarsStruct(source.wupRequest("liveui", "doLaunch", 2, source.liveLaunchReq()))
        val inner = parseTarsStruct(blob(wup, 1))
        assertEquals("liveui", text(inner, 4))
        assertEquals("doLaunch", text(inner, 5))
        val register = parseTarsStruct(source.registerGroupPacket(20000002L))
        assertEquals(16L, num(register, 0))
    }

    @Test
    fun tarsRoundTripKeepsValues() {
        val writer = TarsWriter()
        writer.structBegin(0)
        writer.string(0, "user_0001")
        writer.structEnd()
        writer.string(3, "danmaku_0001")
        writer.int(4, 7)
        writer.long(5, 1_700_000_000_000L)
        val fields = parseTarsStruct(writer.toByteArray())
        val sender = fields[0] as TarsValue.Struct
        assertEquals("user_0001", text(sender.fields, 0))
        assertEquals("danmaku_0001", text(fields, 3))
        assertEquals(7L, num(fields, 4))
        assertEquals(1_700_000_000_000L, num(fields, 5))
    }
}
