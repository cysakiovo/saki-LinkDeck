// Modified by saki-LinkDeck, 2026-12-08: 新增虎牙直播解析器
package com.saki.linkdeck.feature.live.platform.huya

import com.saki.linkdeck.feature.live.json.JsonValue
import com.saki.linkdeck.feature.live.json.arr
import com.saki.linkdeck.feature.live.json.asObject
import com.saki.linkdeck.feature.live.json.bool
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

/** 虎牙响应解析：全部是纯函数，供契约测试直接喂 fixtures。 */
internal object HuyaParsers {

    const val PLATFORM_ID: String = "huya"

    fun areasFromGameList(root: JsonValue.Obj): List<LiveArea> {
        val list = root.arr("gameList").orEmpty().mapNotNull { it.asObject() }
        return list.mapNotNull { item ->
            val id = item.long("gid")?.toString() ?: return@mapNotNull null
            LiveArea(id = id, parentId = null, name = item.str("gameFullName").orEmpty())
        }.sortedByDescending { area ->
            list.firstOrNull { it.long("gid")?.toString() == area.id }?.long("totalCount") ?: 0L
        }
    }

    fun roomFromListItem(item: JsonValue.Obj): LiveRoom? {
        val shortId = item.long("profileRoom")?.toString() ?: return null
        return LiveRoom(
            platformId = PLATFORM_ID,
            id = shortId,
            extraId = item.long("privateHost")?.toString(),
            title = item.str("roomName").orEmpty(),
            ownerName = item.str("nick").orEmpty(),
            ownerAvatar = item.str("avatar180"),
            cover = item.str("screenshot"),
            online = item.long("totalCount") ?: item.long("aliveNum"),
            areaName = item.str("gameFullName"),
        )
    }

    fun roomsFromList(root: JsonValue.Obj): List<LiveRoom> {
        val data = root.obj("data") ?: throw LiveException.Parse("虎牙列表缺少 data 字段")
        return data.arr("datas").orEmpty().mapNotNull { it.asObject()?.let(::roomFromListItem) }
    }

    fun roomFromSearchDoc(doc: JsonValue.Obj): LiveRoom? {
        val id = doc.long("room_id")?.toString() ?: return null
        return LiveRoom(
            platformId = PLATFORM_ID,
            id = id,
            extraId = null,
            title = doc.str("live_intro") ?: doc.str("game_name").orEmpty(),
            ownerName = doc.str("game_nick").orEmpty(),
            ownerAvatar = doc.str("game_avatarUrl180"),
            cover = null,
            online = doc.long("game_activityCount"),
            areaName = doc.str("game_name"),
        )
    }

    fun roomsFromSearch(root: JsonValue.Obj): List<LiveRoom> {
        val docs = root.obj("response")?.obj("1")?.arr("docs").orEmpty()
        val rooms = docs.mapNotNull { it.asObject()?.let(::roomFromSearchDoc) }
        return rooms.sortedByDescending { room ->
            val doc = docs.firstOrNull { it.asObject()?.long("room_id")?.toString() == room.id }?.asObject()
            if (doc?.bool("gameLiveOn") == true) 1 else 0
        }
    }

    fun envelopeData(root: JsonValue.Obj, requestedId: String): JsonValue.Obj {
        val status = root.long("status")
        if (status != null && status != 200L) {
            val message = root.str("message").orEmpty()
            if (status == 422L) throw LiveException.RoomNotFound(PLATFORM_ID, requestedId)
            throw LiveException.Parse("虎牙接口返回 $status：$message")
        }
        return root.obj("data") ?: throw LiveException.Parse("虎牙响应缺少 data 字段")
    }

    fun roomDetail(root: JsonValue.Obj, requestedId: String): LiveRoomDetail {
        val data = envelopeData(root, requestedId)
        val liveData = data.obj("liveData")
        val room = LiveRoom(
            platformId = PLATFORM_ID,
            id = liveData?.long("profileRoom")?.toString() ?: requestedId,
            extraId = liveData?.long("privateHost")?.toString(),
            title = liveData?.str("roomName").orEmpty(),
            ownerName = liveData?.str("nick").orEmpty(),
            ownerAvatar = liveData?.str("avatar180"),
            cover = liveData?.str("screenshot"),
            online = liveData?.long("totalCount") ?: liveData?.long("userCount"),
            areaName = liveData?.str("gameFullName"),
        )
        val introduction = liveData?.str("introduction").orEmpty()
        val isReplay = introduction.startsWith("【回放】")
        val liveStatus = data.str("liveStatus")
        val realLiveStatus = data.str("realLiveStatus")
        val status = when {
            liveData?.bool("isRoomPay") == true || data.bool("isRoomPay") == true -> RoomStatus.ENCRYPTED_OR_PAID
            isReplay -> RoomStatus.REPLAY
            liveStatus == "ON" && realLiveStatus == "ON" -> RoomStatus.LIVE
            else -> RoomStatus.OFFLINE
        }
        val note = when (status) {
            RoomStatus.ENCRYPTED_OR_PAID -> "房间为付费房，当前版本不提供解锁"
            RoomStatus.REPLAY -> "主播正在回放，不是实时直播"
            RoomStatus.OFFLINE -> "主播未开播"
            else -> null
        }
        return LiveRoomDetail(room = room, status = status, statusNote = note, startedAtEpochMs = null)
    }

    fun presenterUid(root: JsonValue.Obj): Long? = root.obj("data")?.obj("liveData")?.long("uid")

    /**
     * 播放地址：stream.flv / stream.hls 的 multiLine[].url 已是完整地址（http）。
     * 本片只播 https：把 scheme 换成 https；FLV 逐档追加 &ratio={iBitRate}（0 为原画，不追加）。
     * 虎牙 HLS 在匿名探测中 http/https 均返回 403，因此标记为不可用。
     */
    fun playUrls(root: JsonValue.Obj): List<PlayUrl> {
        val stream = root.obj("data")?.obj("stream") ?: return emptyList()
        val out = ArrayList<PlayUrl>()
        val flv = stream.obj("flv")
        if (flv != null) {
            val rates = flv.arr("rateArray").orEmpty().mapNotNull { it.asObject() }
            val lines = flv.arr("multiLine").orEmpty().mapNotNull { it.asObject() }
                .sortedByDescending { it.long("webPriorityRate") ?: 0L }
            for (line in lines) {
                val raw = line.str("url") ?: continue
                val https = toHttps(raw)
                val cdn = line.str("cdnType").orEmpty()
                val lineIndex = line.long("lineIndex") ?: 0L
                val expires = wsTimeEpochMs(raw)
                for (rate in rates) {
                    val bitrate = rate.long("iBitRate") ?: 0L
                    val name = rate.str("sDisplayName").orEmpty()
                    // 含 wsTime / wsSecret 签名：只允许留在内存，禁止写入日志、诊断报告或任何持久化
                    val url = if (bitrate > 0 && !https.contains("ratio=")) "$https&ratio=$bitrate" else https
                    out += PlayUrl(
                        url = url,
                        protocol = LiveProtocol.FLV,
                        quality = name,
                        qualityId = bitrate.toString(),
                        bitrate = if (bitrate > 0) bitrate.toInt() else null,
                        codec = if (rate.long("iCodecType") == 1L) "hevc" else "avc",
                        lineId = "$cdn$lineIndex",
                        expiresAtEpochMs = expires,
                        note = if (https != raw) "原始地址为 http，已改写为 https" else null,
                        usable = url.startsWith("https://"),
                    )
                }
            }
        }
        val hls = stream.obj("hls")
        if (hls != null) {
            val lines = hls.arr("multiLine").orEmpty().mapNotNull { it.asObject() }
                .sortedByDescending { it.long("webPriorityRate") ?: 0L }
            for (line in lines) {
                val raw = line.str("url") ?: continue
                val https = toHttps(raw)
                val cdn = line.str("cdnType").orEmpty()
                val lineIndex = line.long("lineIndex") ?: 0L
                val ratio = queryValue(https, "ratio")?.toLongOrNull()
                out += PlayUrl(
                    url = https,
                    protocol = LiveProtocol.HLS,
                    quality = if (ratio == null || ratio == 0L) "原画" else "${ratio / 1000}M",
                    qualityId = (ratio ?: 0L).toString(),
                    bitrate = ratio?.toInt(),
                    codec = null,
                    lineId = "$cdn$lineIndex",
                    expiresAtEpochMs = wsTimeEpochMs(raw),
                    note = "虎牙 HLS 匿名探测返回 403，本片禁用该线路",
                    usable = false,
                )
            }
        }
        return out.distinctBy { it.url }
    }

    private fun toHttps(url: String): String =
        if (url.startsWith("http://")) "https://" + url.removePrefix("http://") else url

    private fun queryValue(url: String, key: String): String? {
        val start = url.indexOf("$key=")
        if (start < 0) return null
        val end = url.indexOf('&', start)
        return url.substring(start + key.length + 1, if (end < 0) url.length else end)
    }

    /** wsTime 是十六进制 epoch 秒。 */
    private fun wsTimeEpochMs(url: String): Long? {
        val raw = queryValue(url, "wsTime") ?: return null
        val seconds = raw.toLongOrNull(16) ?: return null
        return if (seconds > 1_000_000_000L) seconds * 1000L else null
    }
}
