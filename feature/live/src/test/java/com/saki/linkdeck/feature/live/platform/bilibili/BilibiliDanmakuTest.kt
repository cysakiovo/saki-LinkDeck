// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.platform.bilibili

import com.saki.linkdeck.feature.live.Fixtures
import com.saki.linkdeck.feature.live.json.Json
import com.saki.linkdeck.feature.live.platform.DanmakuEvent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BilibiliDanmakuTest {

    private fun frame(name: String) = Fixtures.bytes("bilibili/danmaku/frames/" + name)

    @Test
    fun authAndHeartbeatFramesProduceNoEvents() {
        assertTrue(BilibiliPacket.parseAll(frame("auth.bin")).isEmpty())
        assertTrue(BilibiliPacket.parseAll(frame("heartbeat.bin")).isEmpty())
    }

    @Test
    fun authReplyAndPopularityAreDecoded() {
        val reply = BilibiliPacket.parseAll(frame("auth_reply.bin"))
        assertEquals(1, reply.size)
        assertTrue(reply[0] is BilibiliPacket.Frame.AuthReply)
        assertTrue((reply[0] as BilibiliPacket.Frame.AuthReply).json.contains("\"code\":0"))
        val popularity = BilibiliPacket.parseAll(frame("heartbeat_reply.bin"))
        assertEquals(1, popularity.size)
        assertEquals(100L, (popularity[0] as BilibiliPacket.Frame.Popularity).value)
    }

    @Test
    fun zlibPacketIsInflatedIntoInnerCommands() {
        val frames = BilibiliPacket.parseAll(frame("danmu_msg.zlib.bin"))
        assertEquals(2, frames.size)
        val commands = frames.filterIsInstance<BilibiliPacket.Frame.Command>()
        assertEquals(2, commands.size)
        val chat = BilibiliDanmakuMapper.map("DANMU_MSG", Json.parseObject(commands[0].json))
        assertTrue(chat is DanmakuEvent.Chat)
        chat as DanmakuEvent.Chat
        assertEquals("danmaku_0001", chat.text)
        assertEquals("user_0001", chat.user)
        assertEquals(16777215, chat.color)
        val enter = BilibiliDanmakuMapper.map("INTERACT_WORD", Json.parseObject(commands[1].json))
        assertTrue(enter is DanmakuEvent.Enter)
        assertEquals("user_0002", (enter as DanmakuEvent.Enter).user)
    }

    @Test
    fun brotliPacketIsSkipped() {
        assertTrue(BilibiliPacket.parseAll(frame("interact_word.brotli.bin")).isEmpty())
    }

    @Test
    fun frameBufferKeepsPartialPackets() {
        val bytes = frame("auth_reply.bin")
        val buffer = BilibiliFrameBuffer()
        buffer.append(bytes.copyOfRange(0, 10))
        assertTrue(buffer.drain().isEmpty())
        buffer.append(bytes.copyOfRange(10, bytes.size))
        assertEquals(1, buffer.drain().size)
        assertTrue(buffer.drain().isEmpty())
    }

    @Test
    fun authBodyCarriesRoomAndToken() {
        val text = String(BilibiliPacket.authBody("10000001", "REDACTED"), Charsets.UTF_8)
        assertTrue(text.contains("\"roomid\":10000001"))
        assertTrue(text.contains("\"key\":\"REDACTED\""))
        assertTrue(text.contains("\"protover\":2"))
    }

    @Test
    fun encodedPacketsMatchFixturesByteForByte() {
        val heartbeat = BilibiliPacket.encode(BilibiliPacket.OP_HEARTBEAT, 1, BilibiliPacket.heartbeatBody())
        assertEquals(18, heartbeat.size)
        assertArrayEquals(heartbeat, frame("heartbeat.bin"))
        val auth = BilibiliPacket.encode(BilibiliPacket.OP_AUTH, 1, BilibiliPacket.authBody("10000001", "REDACTED"))
        assertEquals(99, auth.size)
        assertArrayEquals(auth, frame("auth.bin"))
    }
}
