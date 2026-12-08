// Modified by saki-LinkDeck, 2026-12-08: 新增斗鱼直播平台实现
package com.saki.linkdeck.feature.live.platform.douyu

import com.saki.linkdeck.feature.live.json.JsonValue
import com.saki.linkdeck.feature.live.net.LiveHttp
import com.saki.linkdeck.feature.live.platform.LiveArea
import com.saki.linkdeck.feature.live.platform.LiveCapabilities
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LivePlatform
import com.saki.linkdeck.feature.live.platform.LiveRoom
import com.saki.linkdeck.feature.live.platform.LiveRoomDetail

/**
 * 斗鱼：只做分区 / 列表 / 详情。
 *
 * 播放地址需要平台请求签名（属风控范畴，文档刻意不记录算法），本片声明不支持；
 * 弹幕需要 TLS 降级（Q1 未拍板），不实现；搜索会触发 IP 级风控，不做。
 */
class DouyuLivePlatform : LivePlatform {

    override val id: String = DouyuParsers.PLATFORM_ID

    override val displayName: String = "斗鱼直播"

    override val capabilities: LiveCapabilities = LiveCapabilities(
        recommend = true,
        areas = true,
        search = false,
        searchIsLocalFilter = false,
        roomDetail = true,
        playUrls = false,
        danmaku = false,
        requiresCredential = false,
        notes = "播放地址需平台请求签名（风控范畴），本片不支持；弹幕需 TLS 降级（Q1 未拍板）；搜索触发风控不做",
    )

    private val headers: Map<String, String> = mapOf(
        "User-Agent" to LiveHttp.USER_AGENT_WEB,
        "Referer" to "https://www.douyu.com/",
    )

    @Volatile
    private var areaCache: List<LiveArea>? = null

    override suspend fun recommend(): List<LiveRoom> {
        val hot = runCatching { mixList("0", "0", 1) }.getOrDefault(emptyList())
        return if (hot.isNotEmpty()) hot else mixList("2", "0", 1)
    }

    override suspend fun areas(): List<LiveArea> {
        areaCache?.let { return it }
        val root = LiveHttp.getJsonObject("https://www.douyu.com/wgapi/live/liveweb/getLeftNav", headers)
        val list = DouyuParsers.areasFromNav(root)
        if (list.isNotEmpty()) areaCache = list
        return list
    }

    override suspend fun roomsInArea(area: LiveArea, page: Int): List<LiveRoom> {
        val cid2 = if (area.children.isEmpty()) area.id else area.children.first().id
        val primary = runCatching { mixList(FIXED_CID1, cid2, page) }.getOrNull()
        if (!primary.isNullOrEmpty()) return primary
        return openApiRooms(cid2, page)
    }

    override suspend fun roomDetail(roomId: String): LiveRoomDetail {
        val root: JsonValue.Obj = try {
            LiveHttp.getJsonObject("https://www.douyu.com/betard/$roomId", headers)
        } catch (e: LiveException.Http) {
            if (e.status == 404) throw LiveException.RoomNotFound(id, roomId)
            throw e
        }
        return DouyuParsers.roomDetail(root, roomId)
    }

    /** 路径里的 cid1 恒为 2：用 getLeftNav 返回的 cid1 会得到 0 间。 */
    private suspend fun mixList(cid1: String, cid2: String, page: Int): List<LiveRoom> =
        DouyuParsers.roomsFromMixList(
            LiveHttp.getJsonObject(
                "https://www.douyu.com/gapi/rkc/directory/mixList/${cid1}_${cid2}/$page",
                headers,
            ),
        )

    private suspend fun openApiRooms(cid: String, page: Int): List<LiveRoom> =
        DouyuParsers.roomsFromOpenApi(
            LiveHttp.getJsonObject(
                "https://open.douyucdn.cn/api/RoomApi/live/$cid?limit=30&page=$page",
                mapOf("User-Agent" to LiveHttp.USER_AGENT_WEB),
            ),
        )

    private companion object {
        const val FIXED_CID1 = "2"
    }
}
