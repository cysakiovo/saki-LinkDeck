// Modified by saki-LinkDeck, 2026-12-08: 新增 B站直播平台实现
package com.saki.linkdeck.feature.live.platform.bilibili

import com.saki.linkdeck.feature.live.json.arr
import com.saki.linkdeck.feature.live.json.asArray
import com.saki.linkdeck.feature.live.json.obj
import com.saki.linkdeck.feature.live.net.LiveHttp
import com.saki.linkdeck.feature.live.platform.DanmakuSource
import com.saki.linkdeck.feature.live.platform.LiveArea
import com.saki.linkdeck.feature.live.platform.LiveCapabilities
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LivePlatform
import com.saki.linkdeck.feature.live.platform.LiveRoom
import com.saki.linkdeck.feature.live.platform.LiveRoomDetail
import com.saki.linkdeck.feature.live.platform.PlayUrl

class BilibiliLivePlatform : LivePlatform {

    override val id: String = BilibiliParsers.PLATFORM_ID

    override val displayName: String = "哔哩哔哩"

    override val capabilities: LiveCapabilities = LiveCapabilities(
        recommend = true,
        areas = true,
        search = true,
        searchIsLocalFilter = true,
        roomDetail = true,
        playUrls = true,
        danmaku = true,
        requiresCredential = false,
        notes = "搜索为「推荐 + 分区首页」聚合后的本地关键词过滤（不实现 Wbi 签名）；弹幕为匿名游客模式，接口触发风控时给出可读提示",
    )

    private val headers: Map<String, String> = mapOf(
        "User-Agent" to LiveHttp.USER_AGENT_WEB,
        "Referer" to "https://live.bilibili.com/",
    )

    @Volatile
    private var areaCache: List<LiveArea>? = null

    @Volatile
    private var poolCache: Pair<Long, List<LiveRoom>>? = null

    override suspend fun recommend(): List<LiveRoom> {
        val root = get("$BASE/xlive/web-interface/v1/webMain/getMoreRecList?platform=web&web_location=333.1007")
        val data = BilibiliParsers.envelope(root)
        return BilibiliParsers.roomsFromArray(data.arr("recommend_room_list"))
    }

    override suspend fun areas(): List<LiveArea> {
        areaCache?.let { return it }
        val root = get("$BASE/room/v1/Area/getList")
        val list = BilibiliParsers.areasFromTree(BilibiliParsers.envelopeValue(root))
        if (list.isNotEmpty()) areaCache = list
        return list
    }

    override suspend fun roomsInArea(area: LiveArea, page: Int): List<LiveRoom> {
        val parentId = area.parentId ?: area.id
        val cateId = if (area.children.isEmpty()) area.id else "0"
        val root = get(
            "$BASE/room/v1/area/getRoomList?parent_area_id=$parentId&cate_id=$cateId&page=$page&page_size=30",
        )
        return BilibiliParsers.roomsFromArray(BilibiliParsers.envelopeValue(root).asArray())
    }

    /**
     * 搜索降级：不实现 Wbi 签名（属风控范畴），改为对「推荐 + 若干分区首页」做本地关键词过滤。
     */
    override suspend fun search(keyword: String, page: Int): List<LiveRoom> {
        val key = keyword.trim()
        if (key.isEmpty()) return recommend()
        val lower = key.lowercase()
        return aggregationPool().filter { room ->
            room.title.lowercase().contains(lower) ||
                room.ownerName.lowercase().contains(lower) ||
                room.areaName?.lowercase()?.contains(lower) == true
        }
    }

    override suspend fun roomDetail(roomId: String): LiveRoomDetail {
        val info = BilibiliParsers.envelope(get("$BASE/room/v1/Room/get_info?room_id=$roomId"))
        val realId = BilibiliParsers.objOf(info, "room_id")?.let { null } ?: roomId
        val playInfo = runCatching { BilibiliParsers.envelope(get(playInfoUrl(realId, null))) }.getOrNull()
        return BilibiliParsers.roomDetail(info, playInfo, roomId)
    }

    override suspend fun playUrls(roomId: String, preferredQualityId: String?): List<PlayUrl> {
        val now = System.currentTimeMillis()
        val v2 = runCatching { BilibiliParsers.envelope(get(playInfoUrl(roomId, preferredQualityId))) }.getOrNull()
        val urls = v2?.let { BilibiliParsers.playUrlsFromV2(it, now) }.orEmpty()
        if (urls.isNotEmpty()) return urls
        val v1 = runCatching {
            BilibiliParsers.envelope(get("$BASE/room/v1/Room/playUrl?cid=$roomId&platform=web&quality=4"))
        }.getOrNull()
        val fallback = v1?.let { BilibiliParsers.playUrlsFromV1(it) }.orEmpty()
        if (fallback.isEmpty()) throw LiveException.NotPlayable("未取到 B站播放地址（房间可能未开播或接口受限）")
        return fallback
    }

    override fun danmakuSource(): DanmakuSource = BilibiliDanmakuSource()

    private suspend fun aggregationPool(): List<LiveRoom> {
        val now = System.currentTimeMillis()
        poolCache?.let { (at, rooms) -> if (now - at < POOL_TTL_MS) return rooms }
        val all = ArrayList<LiveRoom>()
        runCatching { all += recommend() }
        for (parent in runCatching { areas() }.getOrDefault(emptyList()).take(POOL_AREA_COUNT)) {
            runCatching { all += roomsInArea(parent, 1) }
        }
        val pool = all.distinctBy { it.id }
        poolCache = now to pool
        return pool
    }

    private suspend fun get(url: String) = LiveHttp.getJsonObject(url, headers)

    private fun playInfoUrl(roomId: String, preferredQualityId: String?): String {
        val qn = preferredQualityId?.takeIf { it.isNotBlank() } ?: "10000"
        return "$BASE/xlive/web-room/v2/index/getRoomPlayInfo" +
            "?room_id=$roomId&protocol=0,1&format=0,1,2&codec=0,1&qn=$qn" +
            "&platform=web&ptype=8&dolby=5&panorama=1"
    }

    private companion object {
        const val BASE = "https://api.live.bilibili.com"
        const val POOL_TTL_MS = 5 * 60 * 1000L
        const val POOL_AREA_COUNT = 6
    }
}
