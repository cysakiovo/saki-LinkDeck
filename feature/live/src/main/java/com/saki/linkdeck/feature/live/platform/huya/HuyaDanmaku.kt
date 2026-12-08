// Modified by saki-LinkDeck, 2026-12-08: 新增虎牙弹幕源（Tars 二进制）
package com.saki.linkdeck.feature.live.platform.huya

import com.saki.linkdeck.feature.live.net.LiveHttp
import com.saki.linkdeck.feature.live.platform.DanmakuEvent
import com.saki.linkdeck.feature.live.platform.DanmakuSource
import com.saki.linkdeck.feature.live.platform.LiveCredential
import com.saki.linkdeck.feature.live.platform.LiveException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okio.ByteString
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 虎牙弹幕源。
 *
 * 已知限制（如实记录）：本机匿名探测中，wss://cdnws.api.huya.com:443 握手（HTTP 101）成功后，
 * 按公开文档字段形态发送的包在 12 秒内未收到任何应答，因此下列结构体字段 tag 取自文档给出的字段顺序
 * （0,1,2,…），**尚未在真机验证**。解析失败一律丢弃该帧，不抛异常、不崩溃。
 */
class HuyaDanmakuSource : DanmakuSource {

    override suspend fun run(roomId: String, credential: LiveCredential?, onEvent: (DanmakuEvent) -> Unit) {
        val profile = HuyaLivePlatform().profileRoom(roomId)
        val presenterUid = HuyaParsers.presenterUid(profile)
            ?: throw LiveException.Parse("未取到主播 uid，无法订阅弹幕")
        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        var failure: Throwable? = null
        val socket = LiveHttp.client.newWebSocket(
            Request.Builder()
                .url(WS_URL)
                .header("User-Agent", LiveHttp.USER_AGENT_WEB)
                .build(),
            object : WebSocketListener() {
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
        var registered = false
        fun register() {
            if (registered) return
            registered = true
            socket.send(ByteString.of(*registerGroupPacket(presenterUid)))
        }
        try {
            coroutineScope {
                val handshake = launch {
                    socket.send(ByteString.of(*wupRequest("huyaliveui", "getLivingInfo", 1, livingInfoReq(presenterUid))))
                    socket.send(ByteString.of(*wupRequest("liveui", "doLaunch", 2, liveLaunchReq())))
                }
                val fallbackRegister = launch {
                    delay(REGISTER_FALLBACK_MS)
                    register()
                }
                val heartbeat = launch {
                    while (true) {
                        delay(HEARTBEAT_INTERVAL_MS)
                        socket.send(ByteString.of(*commandPacket(CMD_HEARTBEAT, ByteArray(0), 0L)))
                    }
                }
                try {
                    for (bytes in channel) {
                        val fields = parseTarsStruct(bytes)
                        when ((fields[0] as? TarsValue.Num)?.value?.toInt()) {
                            CMD_WUP_RSP -> register()
                            CMD_MSG_PUSH -> {
                                val data = (fields[1] as? TarsValue.Blob)?.value
                                if (data != null) mapPush(data)?.let(onEvent)
                            }
                            else -> Unit
                        }
                    }
                } finally {
                    handshake.cancel()
                    fallbackRegister.cancel()
                    heartbeat.cancel()
                }
            }
        } finally {
            socket.close(1000, "bye")
        }
        failure?.let { throw LiveException.Network(it) }
        throw LiveException.Parse("弹幕连接已关闭")
    }

    /** S2C_MsgPushReq.dataBytes → {lUri, sMsg} → 按结构形状识别弹幕与在线人数；无法识别时返回 null。 */
    internal fun mapPush(data: ByteArray): DanmakuEvent? {
        val wrapper = parseTarsStruct(data)
        val payload = (wrapper[1] as? TarsValue.Blob)?.value ?: return null
        val notice = unwrapNotice(parseTarsStruct(payload))
        val sender = (notice[0] as? TarsValue.Struct)?.fields
        val nick = (sender?.get(0) as? TarsValue.Text)?.value
        val content = (notice[3] as? TarsValue.Text)?.value
        if (!content.isNullOrEmpty()) return DanmakuEvent.Chat(user = nick, text = content, color = null)
        val attendees = (notice[0] as? TarsValue.Num)?.value
        return if (attendees != null && attendees > 0L) DanmakuEvent.Online(attendees) else null
    }

    /** 有的服务端会把通知体再包一层 struct 头；统一剥到字段层，取不到就原样返回。 */
    private fun unwrapNotice(notice: Map<Int, TarsValue>): Map<Int, TarsValue> {
        if (notice[3] is TarsValue.Text) return notice
        val level1 = (notice[0] as? TarsValue.Struct)?.fields ?: return notice
        if (level1[3] is TarsValue.Text) return level1
        val level2 = (level1[0] as? TarsValue.Struct)?.fields ?: return notice
        return if (level2[3] is TarsValue.Text) level2 else notice
    }

    internal fun commandPacket(cmdType: Int, data: ByteArray, requestId: Long): ByteArray = TarsWriter().apply {
        int(0, cmdType)
        bytes(1, data)
        long(2, requestId)
        string(3, "")
        int(4, 0)
        long(5, System.currentTimeMillis() / 1000L)
        string(6, "")
    }.toByteArray()

    internal fun wupRequest(servant: String, function: String, requestId: Int, body: ByteArray): ByteArray {
        val attribute = TarsWriter().apply {
            string(0, "tReq")
            bytes(1, body)
        }.toByteArray()
        val wup = TarsWriter().apply {
            int(0, WUP_VERSION)
            int(1, 0)
            int(2, 0)
            int(3, requestId)
            string(4, servant)
            string(5, function)
            bytes(6, attribute)
            int(7, 0)
        }.toByteArray()
        return commandPacket(CMD_WUP_REQ, wup, requestId.toLong())
    }

    internal fun userInfo(writer: TarsWriter) {
        writer.string(0, "webh5&${UA_TIME.format(Instant.now())}&websocket")
        writer.string(1, "chrome")
        writer.long(2, 0L)
        writer.string(3, "")
        writer.string(4, "")
    }

    internal fun livingInfoReq(presenterUid: Long): ByteArray = TarsWriter().apply {
        structBegin(0)
        userInfo(this)
        structEnd()
        long(1, presenterUid)
    }.toByteArray()

    internal fun liveLaunchReq(): ByteArray = TarsWriter().apply {
        structBegin(0)
        userInfo(this)
        structEnd()
        int(1, 1)
        structBegin(2)
        int(0, LIVE_SOURCE_PC_WEB)
        structEnd()
    }.toByteArray()

    internal fun registerGroupPacket(presenterUid: Long): ByteArray {
        val body = TarsWriter().apply {
            listBegin(0, 2)
            string(0, "live:$presenterUid")
            string(0, "chat:$presenterUid")
        }.toByteArray()
        return commandPacket(CMD_REGISTER_GROUP_REQ, body, 0L)
    }

    private companion object {
        const val WS_URL = "wss://cdnws.api.huya.com:443"
        const val CMD_WUP_REQ = 3
        const val CMD_WUP_RSP = 4
        const val CMD_HEARTBEAT = 5
        const val CMD_MSG_PUSH = 7
        const val CMD_REGISTER_GROUP_REQ = 16
        const val WUP_VERSION = 3
        const val LIVE_SOURCE_PC_WEB = 3
        const val HEARTBEAT_INTERVAL_MS = 60_000L
        const val REGISTER_FALLBACK_MS = 5_000L
        val UA_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyMMddHHmm").withZone(ZoneId.systemDefault())
    }
}
