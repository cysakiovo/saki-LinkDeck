// Modified by saki-LinkDeck, 2026-12-08: 新增 B站直播解析器
package com.saki.linkdeck.feature.live.platform.bilibili

import com.saki.linkdeck.feature.live.json.JsonValue
import com.saki.linkdeck.feature.live.json.asArray
import com.saki.linkdeck.feature.live.json.asObject
import com.saki.linkdeck.feature.live.json.arr
import com.saki.linkdeck.feature.live.json.bool
import com.saki.linkdeck.feature.live.json.int
import com.saki.linkdeck.feature.live.json.long
import com.saki.linkdeck.feature.live.json.obj
import com.saki.linkdeck.feature.live.json.str
import com.saki.linkdeck.feature.live.platform.LiveArea
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LiveProtocol
import com.saki.linkdeck.feature.live.platform.LiveRoom
import com.saki.linkdeck.feature.live.platform.LiveRoomDetail
import com.saki.linkdeck.feature.live.platform.PlayUrl
import com.saki.linkdeck.feature.live.platform.RoomStatus

/** B站响应解析：全部是纯函数，供契约测试直接喂 fixtures。 */
internal object BilibiliParsers {

    const val PLATFORM_ID: String = "bilibili"

    /** 取 data 字段（可能是对象也可能是数组）。 */
    fun envelopeValue(root: JsonValue.Obj): JsonValue {
        val code = root.long("code") ?: throw LiveException.Parse("响应缺少 code 字段")
        if (code != 0L) {
            val message = root.str("message") ?: root.str("msg").orEmpty()
            when (code) {
                -352L, -412L, -509L -> throw LiveException.RiskControl(PLATFORM_ID, code.toInt(), "B站接口触发风控：$message")
                19002003L -> throw LiveException.RoomNotFound(PLATFORM_ID, "")
            }
            throw LiveException.Parse("B站接口返回错误 $code：$message")
        }
        return root.entries["data"] ?: throw LiveException.Parse("响应缺少 data 字段")
    }

    fun envelope(root: JsonValue.Obj): JsonValue.Obj =
        envelopeValue(root) as? JsonValue.Obj ?: throw LiveException.Parse("data 不是 JSON 对象")

    fun roomFromItem(item: JsonValue.Obj): LiveRoom? {
        val id = item.long("roomid")?.toString() ?: item.long("room_id")?.toString() ?: return null
        return LiveRoom(
            platformId = PLATFORM_ID,
            id = id,
            title = item.str("title").orEmpty(),
            ownerName = item.str("uname").orEmpty(),
            ownerAvatar = item.str("face"),
            cover = item.str("cover") ?: item.str("keyframe") ?: item.str("user_cover"),
            online = item.long("online"),
            areaName = item.str("area_name") ?: item.str("area_v2_name"),
        )
    }

    fun roomsFromArray(items: List<JsonValue>?): List<LiveRoom> =
        items.orEmpty().mapNotNull { item -> (item as? JsonValue.Obj)?.let(::roomFromItem) }

    fun areasFromTree(data: JsonValue?): List<LiveArea> = data.asArray().orEmpty().mapNotNull outer@{ node ->
        val obj = node as? JsonValue.Obj ?: return@outer null
        val id = obj.long("id")?.toString() ?: return@outer null
        val children = obj.arr("list").orEmpty().mapNotNull inner@{ child ->
            val childObj = child as? JsonValue.Obj ?: return@inner null
            val childId = childObj.long("id")?.toString() ?: return@inner null
            LiveArea(id = childId, parentId = id, name = childObj.str("name").orEmpty())
        }
        LiveArea(id = id, parentId = null, name = obj.str("name").orEmpty(), children = children)
    }

    fun roomDetail(info: JsonValue.Obj, playInfo: JsonValue.Obj?, requestedId: String): LiveRoomDetail {
        val realId = info.long("room_id")?.toString() ?: requestedId
        val room = LiveRoom(
            platformId = PLATFORM_ID,
            id = realId,
            extraId = info.long("short_id")?.toString(),
            title = info.str("title").orEmpty(),
            ownerName = info.str("uname").orEmpty(),
            ownerAvatar = null,
            cover = info.str("user_cover") ?: info.str("keyframe"),
            online = info.long("online"),
            areaName = info.str("area_name"),
        )
        val infoStatus = info.long("live_status")
        val v2Status = playInfo?.long("live_status")
        val status = when {
            playInfo?.bool("encrypted") == true && playInfo.bool("pwd_verified") != true -> RoomStatus.ENCRYPTED_OR_PAID
            playInfo?.bool("is_locked") == true || playInfo?.bool("is_hidden") == true -> RoomStatus.ENCRYPTED_OR_PAID
            (v2Status ?: infoStatus) == 1L -> RoomStatus.LIVE
            (v2Status ?: infoStatus) == 2L -> RoomStatus.REPLAY
            else -> RoomStatus.OFFLINE
        }
        val note = when (status) {
            RoomStatus.ENCRYPTED_OR_PAID -> "房间需要密码或已被锁定，当前版本不提供解锁"
            RoomStatus.REPLAY -> "主播正在轮播或回放，不是实时直播"
            RoomStatus.OFFLINE -> "主播未开播"
            else -> null
        }
        return LiveRoomDetail(room = room, status = status, statusNote = note, startedAtEpochMs = null)
    }

    /** v2 getRoomPlayInfo：多协议 / 多编码 / 多线路。字段缺失即跳过。 */
    fun playUrlsFromV2(data: JsonValue.Obj, nowMs: Long): List<PlayUrl> {
        val playurl = data.obj("playurl_info")?.obj("playurl") ?: return emptyList()
        val descByQn = HashMap<Long, String>()
        for (item in playurl.arr("g_qn_desc").orEmpty()) {
            val obj = item as? JsonValue.Obj ?: continue
            val qn = obj.long("qn") ?: continue
            descByQn[qn] = obj.str("desc").orEmpty()
        }
        val out = ArrayList<PlayUrl>()
        for (stream in playurl.arr("stream").orEmpty()) {
            val streamObj = stream as? JsonValue.Obj ?: continue
            val protocolName = streamObj.str("protocol_name").orEmpty()
            for (format in streamObj.arr("format").orEmpty()) {
                val formatObj = format as? JsonValue.Obj ?: continue
                val formatName = formatObj.str("format_name").orEmpty()
                val protocol = if (protocolName.contains("hls") || formatName == "ts" || formatName == "fmp4") {
                    LiveProtocol.HLS
                } else {
                    LiveProtocol.FLV
                }
                for (codec in formatObj.arr("codec").orEmpty()) {
                    val codecObj = codec as? JsonValue.Obj ?: continue
                    val baseUrl = codecObj.str("base_url") ?: continue
                    val codecName = codecObj.str("codec_name")
                    val qn = codecObj.long("current_qn")
                    val quality = qn?.let { descByQn[it] }?.takeIf { it.isNotEmpty() } ?: qn?.toString().orEmpty()
                    for ((index, info) in codecObj.arr("url_info").orEmpty().withIndex()) {
                        val infoObj = info as? JsonValue.Obj ?: continue
                        val host = infoObj.str("host") ?: continue
                        val extra = infoObj.str("extra").orEmpty()
                        val ttl = infoObj.long("stream_ttl") ?: 0L
                        val expires = if (ttl > 0) nowMs + ttl * 1000L else queryEpochMs(extra)
                        out += PlayUrl(
                            url = host + baseUrl + extra,
                            protocol = protocol,
                            quality = quality,
                            qualityId = qn?.toString().orEmpty(),
                            codec = codecName,
                            lineId = "line${index + 1}",
                            expiresAtEpochMs = expires,
                        )
                    }
                }
            }
        }
        return out.distinctBy { it.url }
    }

    /** v1 playUrl 兜底：只有 http-flv 单档。 */
    fun playUrlsFromV1(data: JsonValue.Obj): List<PlayUrl> {
        val qn = data.long("current_qn")
        val description = v1QualityName(data, qn)
        return data.arr("durl").orEmpty().mapIndexedNotNull { index, item ->
            val obj = item as? JsonValue.Obj ?: return@mapIndexedNotNull null
            val raw = obj.str("url") ?: return@mapIndexedNotNull null
            val https = if (raw.startsWith("http://")) "https://" + raw.removePrefix("http://") else raw
            PlayUrl(
                url = https,
                protocol = LiveProtocol.FLV,
                quality = description,
                qualityId = qn?.toString().orEmpty(),
                codec = null,
                lineId = "v1-${index + 1}",
                expiresAtEpochMs = queryEpochMs(raw),
                note = if (https != raw) "原始地址为 http，已改写为 https" else null,
            )
        }
    }

    /** v1 的 quality_description 可能是 [{qn, desc}] 数组，也可能是单个字符串。 */
    private fun v1QualityName(data: JsonValue.Obj, qn: Long?): String {
        val descriptions = data.arr("quality_description")
        if (descriptions != null) {
            for (item in descriptions) {
                val obj = item as? JsonValue.Obj ?: continue
                if (qn != null && obj.long("qn") == qn) return obj.str("desc").orEmpty()
            }
            val first = descriptions.firstOrNull() as? JsonValue.Obj
            if (first != null) return first.str("desc").orEmpty()
        }
        return data.str("quality_description").orEmpty()
    }

    /** 从查询串里取 expires / deadline（epoch 秒）。 */
    fun queryEpochMs(query: String): Long? {
        for (key in listOf("expires", "deadline")) {
            val start = query.indexOf("$key=")
            if (start < 0) continue
            val end = query.indexOf('&', start)
            val raw = query.substring(start + key.length + 1, if (end < 0) query.length else end)
            val seconds = raw.toLongOrNull() ?: continue
            if (seconds > 1_000_000_000L) return seconds * 1000L
        }
        return null
    }

    /** 详情接口里的在线人数（get_info 的 online）。 */
    fun onlineOf(info: JsonValue.Obj): Long? = info.long("online")

    /** 供测试断言：读取整数字段。 */
    fun intOf(obj: JsonValue.Obj, key: String): Int? = obj.int(key)

    /** 供测试断言：对象字段。 */
    fun objOf(obj: JsonValue.Obj, key: String): JsonValue.Obj? = obj.obj(key)

    /** 供测试断言：数组字段。 */
    fun arrOf(obj: JsonValue.Obj, key: String): List<JsonValue>? = obj.arr(key)

    /** 供测试断言：布尔字段。 */
    fun boolOf(obj: JsonValue.Obj, key: String): Boolean? = obj.bool(key)

    /** 供测试断言：字符串字段。 */
    fun strOf(obj: JsonValue.Obj, key: String): String? = obj.str(key)

    /** 供测试断言：nullable 数组转对象列表。 */
    fun objects(items: List<JsonValue>?): List<JsonValue.Obj> = items.orEmpty().mapNotNull { it.asObject() }
}
