// Modified by saki-LinkDeck, 2026-12-08: 新增 B站弹幕包编解码与弹幕源
package com.saki.linkdeck.feature.live.platform.bilibili

import com.saki.linkdeck.feature.live.json.Json
import com.saki.linkdeck.feature.live.json.JsonValue
import com.saki.linkdeck.feature.live.json.arr
import com.saki.linkdeck.feature.live.json.asArray
import com.saki.linkdeck.feature.live.json.asInt
import com.saki.linkdeck.feature.live.json.asObject
import com.saki.linkdeck.feature.live.json.asString
import com.saki.linkdeck.feature.live.json.long
import com.saki.linkdeck.feature.live.json.obj
import com.saki.linkdeck.feature.live.json.str
import com.saki.linkdeck.feature.live.net.LiveHttp
import com.saki.linkdeck.feature.live.platform.DanmakuEvent
import com.saki.linkdeck.feature.live.platform.DanmakuSource
import com.saki.linkdeck.feature.live.platform.LiveCredential
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.RoomStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okio.ByteString
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater

/** B站弹幕包：16 字节头 + 正文。 */
internal object BilibiliPacket {

    const val OP_HEARTBEAT: Int = 2
    const val OP_HEARTBEAT_REPLY: Int = 3
    const val OP_COMMAND: Int = 5
    const val OP_AUTH: Int = 7
    const val OP_AUTH_REPLY: Int = 8
    const val HEADER_LEN: Int = 16

    sealed interface Frame {
        data class Command(val json: String) : Frame
        data class Popularity(val value: Long) : Frame
        data class AuthReply(val json: String) : Frame
    }

    fun encode(op: Int, version: Int, body: ByteArray): ByteArray {
        val total = HEADER_LEN + body.size
        val buffer = ByteBuffer.allocate(total).order(ByteOrder.BIG_ENDIAN)
        buffer.putInt(total)
        buffer.putShort(HEADER_LEN.toShort())
        buffer.putShort(version.toShort())
        buffer.putInt(op)
        buffer.putInt(1)
        buffer.put(body)
        return buffer.array()
    }

    fun authBody(roomId: String, token: String, uid: Long = 0L): ByteArray {
        val json = "{\"uid\":$uid,\"roomid\":$roomId,\"protover\":2,\"platform\":\"web\",\"type\":2,\"key\":\"$token\"}"
        return json.toByteArray(Charsets.UTF_8)
    }

    fun heartbeatBody(): ByteArray = "{}".toByteArray(Charsets.UTF_8)

    fun parseAll(bytes: ByteArray): List<Frame> {
        val out = ArrayList<Frame>()
        parseInto(bytes, 0, bytes.size, out, 0)
        return out
    }

    private fun parseInto(src: ByteArray, from: Int, to: Int, out: MutableList<Frame>, depth: Int) {
        if (depth > 4) return
        var pos = from
        while (pos + HEADER_LEN <= to) {
            val total = readInt(src, pos)
            val headerLen = readShort(src, pos + 4)
            val version = readShort(src, pos + 6)
            val op = readInt(src, pos + 8)
            if (total < headerLen || headerLen < HEADER_LEN || total <= 0) return
            if (pos + total > to) return
            val bodyStart = pos + headerLen
            val bodyEnd = pos + total
            when (version) {
                2 -> {
                    val inflated = inflate(src, bodyStart, bodyEnd - bodyStart)
                    parseInto(inflated, 0, inflated.size, out, depth + 1)
                }
                3 -> Unit // brotli 压缩包：本片不实现，直接跳过
                else -> when (op) {
                    OP_COMMAND -> out += Frame.Command(String(src, bodyStart, bodyEnd - bodyStart, Charsets.UTF_8))
                    OP_HEARTBEAT_REPLY -> if (bodyEnd - bodyStart >= 4) {
                        out += Frame.Popularity(readInt(src, bodyStart).toLong() and 0xFFFFFFFFL)
                    }
                    OP_AUTH_REPLY -> out += Frame.AuthReply(String(src, bodyStart, bodyEnd - bodyStart, Charsets.UTF_8))
                }
            }
            pos += total
        }
    }

    private fun inflate(src: ByteArray, offset: Int, length: Int): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(src, offset, length)
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (!inflater.finished()) {
                val n = inflater.inflate(chunk)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                if (n > 0) out.write(chunk, 0, n)
            }
            return out.toByteArray()
        } catch (e: Exception) {
            return ByteArray(0)
        } finally {
            inflater.end()
        }
    }

    private fun readInt(src: ByteArray, at: Int): Int =
        ((src[at].toInt() and 0xFF) shl 24) or
            ((src[at + 1].toInt() and 0xFF) shl 16) or
            ((src[at + 2].toInt() and 0xFF) shl 8) or
            (src[at + 3].toInt() and 0xFF)

    private fun readShort(src: ByteArray, at: Int): Int =
        ((src[at].toInt() and 0xFF) shl 8) or (src[at + 1].toInt() and 0xFF)
}

/** 增量帧缓冲：WebSocket 一帧可能含多个包，也可能只有半个包。 */
internal class BilibiliFrameBuffer {
    private val acc = ByteArrayOutputStream()

    fun append(bytes: ByteArray) {
        acc.write(bytes, 0, bytes.size)
    }

    fun drain(): List<Frame> {
        val data = acc.toByteArray()
        var pos = 0
        while (pos + BilibiliPacket.HEADER_LEN <= data.size) {
            val total = ((data[pos].toInt() and 0xFF) shl 24) or
                ((data[pos + 1].toInt() and 0xFF) shl 16) or
                ((data[pos + 2].toInt() and 0xFF) shl 8) or
                (data[pos + 3].toInt() and 0xFF)
            if (total < BilibiliPacket.HEADER_LEN) {
                acc.reset()
                return emptyList()
            }
            if (pos + total > data.size) break
            pos += total
        }
        if (pos == 0) return emptyList()
        val complete = data.copyOfRange(0, pos)
        acc.reset()
        if (pos < data.size) acc.write(data, pos, data.size - pos)
        return BilibiliPacket.parseAll(complete)
    }
}

private typealias Frame = BilibiliPacket.Frame

/** 命令 → 统一事件。 */
internal object BilibiliDanmakuMapper {

    fun map(command: String, root: JsonValue.Obj): DanmakuEvent? = when (command) {
        "DANMU_MSG" -> chat(root)
        "SEND_GIFT" -> gift(root)
        "INTERACT_WORD", "INTERACT_WORD_V2" -> enter(root)
        "SUPER_CHAT_MESSAGE", "SUPER_CHAT_MESSAGE_JPN" -> superChat(root)
        "ROOM_REAL_TIME_MESSAGE_UPDATE" -> root.obj("data")?.long("online")?.let { DanmakuEvent.Online(it) }
        "PREPARING" -> DanmakuEvent.RoomState(RoomStatus.OFFLINE, "直播已结束")
        "LIVE" -> DanmakuEvent.RoomState(RoomStatus.LIVE, "主播已开播")
        "PLAYURL_RELOAD" -> DanmakuEvent.RoomState(null, "播放地址已刷新")
        else -> null
    }

    private fun chat(root: JsonValue.Obj): DanmakuEvent? {
        val info = root.arr("info") ?: return null
        val text = info.getOrNull(1).asString() ?: return null
        val meta = info.getOrNull(0).asArray()
        val user = info.getOrNull(2).asArray()?.getOrNull(1).asString()
        return DanmakuEvent.Chat(user = user, text = text, color = meta?.getOrNull(3).asInt())
    }

    private fun gift(root: JsonValue.Obj): DanmakuEvent? {
        val data = root.obj("data") ?: return null
        val name = data.str("giftName") ?: return null
        return DanmakuEvent.Gift(user = data.str("uname"), giftName = name, count = data.long("num") ?: 1L)
    }

    private fun enter(root: JsonValue.Obj): DanmakuEvent? {
        val data = root.obj("data") ?: return null
        val user = data.str("uname") ?: data.str("name") ?: return null
        return DanmakuEvent.Enter(user)
    }

    private fun superChat(root: JsonValue.Obj): DanmakuEvent? {
        val data = root.obj("data") ?: return null
        val message = data.str("message") ?: return null
        return DanmakuEvent.SuperChat(
            user = data.obj("user_info")?.str("uname"),
            text = message,
            price = data.long("price"),
        )
    }
}

internal data class BilibiliDanmuInfo(val token: String, val host: String, val wssPort: Int)

/**
 * B站弹幕源：匿名游客（uid=0），先取 getDanmuInfo 的 token 与 host，再连 wss。
 * 不记录任何令牌 / Cookie 到日志。
 */
class BilibiliDanmakuSource : DanmakuSource {

    @Volatile
    private var anonymousCookie: String? = null

    override suspend fun run(roomId: String, credential: LiveCredential?, onEvent: (DanmakuEvent) -> Unit) {
        val info = fetchInfo(roomId, credential)
        val url = "wss://${info.host}:${info.wssPort}/sub"
        val frames = BilibiliFrameBuffer()
        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        var failure: Throwable? = null
        val socket = LiveHttp.client.newWebSocket(
            Request.Builder()
                .url(url)
                .header("User-Agent", LiveHttp.USER_AGENT_WEB)
                .header("Origin", "https://live.bilibili.com")
                .build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val packet = BilibiliPacket.encode(
                        BilibiliPacket.OP_AUTH,
                        1,
                        BilibiliPacket.authBody(roomId, info.token),
                    )
                    webSocket.send(ByteString.of(*packet))
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    channel.trySend(bytes.toByteArray())
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    channel.close()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    failure = t
                    channel.close()
                }
            },
        )
        try {
            coroutineScope {
                val heartbeat = launch {
                    while (true) {
                        delay(HEARTBEAT_INTERVAL_MS)
                        val packet = BilibiliPacket.encode(BilibiliPacket.OP_HEARTBEAT, 1, BilibiliPacket.heartbeatBody())
                        socket.send(ByteString.of(*packet))
                    }
                }
                try {
                    for (bytes in channel) {
                        frames.append(bytes)
                        for (frame in frames.drain()) handle(frame, onEvent)
                    }
                } finally {
                    heartbeat.cancel()
                }
            }
        } finally {
            socket.close(1000, "bye")
        }
        failure?.let { throw LiveException.Network(it) }
        throw LiveException.Parse("弹幕连接已关闭")
    }

    private fun handle(frame: Frame, onEvent: (DanmakuEvent) -> Unit) {
        when (frame) {
            is BilibiliPacket.Frame.Command -> {
                val root = try {
                    Json.parseObject(frame.json)
                } catch (e: Exception) {
                    return
                }
                val command = root.str("cmd") ?: return
                BilibiliDanmakuMapper.map(command, root)?.let(onEvent)
            }
            is BilibiliPacket.Frame.Popularity -> onEvent(DanmakuEvent.Online(frame.value))
            is BilibiliPacket.Frame.AuthReply -> {
                val code = try {
                    Json.parseObject(frame.json).long("code")
                } catch (e: Exception) {
                    null
                }
                if (code != null && code != 0L) {
                    throw LiveException.RiskControl("bilibili", code.toInt(), "弹幕认证被拒绝")
                }
            }
        }
    }

    private suspend fun fetchInfo(roomId: String, credential: LiveCredential?): BilibiliDanmuInfo {
        val cookie = credential?.values?.get("cookie") ?: anonymousCookie()
        val headers = mapOf(
            "User-Agent" to LiveHttp.USER_AGENT_WEB,
            "Referer" to "https://live.bilibili.com/$roomId",
            "Origin" to "https://live.bilibili.com",
            "Cookie" to cookie,
        )
        val root = LiveHttp.getJsonObject(
            "https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo?id=$roomId&type=0",
            headers,
        )
        val data = BilibiliParsers.envelope(root)
        val token = data.str("token") ?: throw LiveException.Parse("弹幕 token 缺失")
        val hostEntry = data.arr("host_list").orEmpty().firstOrNull().asObject()
        return BilibiliDanmuInfo(
            token = token,
            host = hostEntry?.str("host") ?: DEFAULT_HOST,
            wssPort = hostEntry?.let { BilibiliParsers.intOf(it, "wss_port") } ?: 443,
        )
    }

    /** 匿名访客指纹（buvid3），来自 B站公开的 spi 接口，不含任何账号信息。 */
    private suspend fun anonymousCookie(): String {
        anonymousCookie?.let { return it }
        val data = runCatching {
            LiveHttp.getJsonObject("https://api.bilibili.com/x/frontend/finger/spi", mapOf("User-Agent" to LiveHttp.USER_AGENT_WEB))
        }.getOrNull()?.obj("data")
        val b3 = data?.str("b_3")
        val b4 = data?.str("b_4")
        val cookie = when {
            b3.isNullOrEmpty() -> ""
            b4.isNullOrEmpty() -> "buvid3=$b3"
            else -> "buvid3=$b3; buvid4=$b4"
        }
        anonymousCookie = cookie
        return cookie
    }

    private companion object {
        const val DEFAULT_HOST = "broadcastlv.chat.bilibili.com"
        const val HEARTBEAT_INTERVAL_MS = 30_000L
    }
}
