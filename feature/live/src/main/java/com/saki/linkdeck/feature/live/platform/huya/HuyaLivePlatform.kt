// Modified by saki-LinkDeck, 2026-12-08: 新增虎牙直播平台实现
package com.saki.linkdeck.feature.live.platform.huya

import com.saki.linkdeck.feature.live.json.JsonValue
import com.saki.linkdeck.feature.live.net.LiveHttp
import com.saki.linkdeck.feature.live.platform.DanmakuSource
import com.saki.linkdeck.feature.live.platform.LiveArea
import com.saki.linkdeck.feature.live.platform.LiveCapabilities
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LivePlatform
import com.saki.linkdeck.feature.live.platform.LiveRoom
import com.saki.linkdeck.feature.live.platform.LiveRoomDetail
import com.saki.linkdeck.feature.live.platform.PlayUrl
import java.net.URLEncoder

class HuyaLivePlatform : LivePlatform {

    override val id: String = HuyaParsers.PLATFORM_ID

    override val displayName: String = "虎牙直播"

    override val capabilities: LiveCapabilities = LiveCapabilities(
        recommend = false,
        areas = true,
        search = true,
        searchIsLocalFilter = false,
        roomDetail = true,
        playUrls = true,
        danmaku = true,
        requiresCredential = false,
        notes = "无全站推荐接口，从分区进入；HLS 线路匿名探测 403 已禁用；弹幕握手未在本机验证",
    )

    private val headers: Map<String, String> = mapOf("User-Agent" to LiveHttp.USER_AGENT_WEB)

    @Volatile
    private var areaCache: List<LiveArea>? = null

    override suspend fun areas(): List<LiveArea> {
        areaCache?.let { return it }
        val root = LiveHttp.getJsonObject("https://www.huya.com/cache.php?m=Game&do=getGameList", headers)
        val list = HuyaParsers.areasFromGameList(root)
        if (list.isNotEmpty()) areaCache = list
        return list
    }

    override suspend fun roomsInArea(area: LiveArea, page: Int): List<LiveRoom> {
        val root = LiveHttp.getJsonObject(
            "https://www.huya.com/cache.php?m=LiveList&do=getLiveListByPage&gameId=${area.id}&tagAll=0&page=$page",
            headers,
        )
        return HuyaParsers.roomsFromList(root)
    }

    override suspend fun search(keyword: String, page: Int): List<LiveRoom> {
        val key = keyword.trim()
        if (key.isEmpty()) return emptyList()
        val start = (page - 1).coerceAtLeast(0) * SEARCH_ROWS
        val root = LiveHttp.getJsonObject(
            "https://search.cdn.huya.com/?m=Search&do=getSearchContent&q=${encode(key)}" +
                "&uid=0&v=4&typ=-5&livestate=0&rows=$SEARCH_ROWS&start=$start",
            headers,
        )
        return HuyaParsers.roomsFromSearch(root)
    }

    override suspend fun roomDetail(roomId: String): LiveRoomDetail =
        HuyaParsers.roomDetail(profileRoom(roomId), roomId)

    override suspend fun playUrls(roomId: String, preferredQualityId: String?): List<PlayUrl> {
        val urls = HuyaParsers.playUrls(profileRoom(roomId))
        if (urls.isEmpty()) throw LiveException.NotPlayable("未取到虎牙播放地址（房间可能未开播）")
        return urls
    }

    override fun danmakuSource(): DanmakuSource = HuyaDanmakuSource()

    /** 详情与播放共用 profileRoom（UA 必须是 iPhone 微信）。 */
    internal suspend fun profileRoom(roomId: String): JsonValue.Obj = LiveHttp.getJsonObject(
        "https://mp.huya.com/cache.php?m=Live&do=profileRoom&roomid=${encode(roomId)}&showSecret=1",
        mapOf("User-Agent" to LiveHttp.USER_AGENT_WECHAT, "Referer" to "https://m.huya.com/"),
    )

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private companion object {
        const val SEARCH_ROWS = 20
    }
}
