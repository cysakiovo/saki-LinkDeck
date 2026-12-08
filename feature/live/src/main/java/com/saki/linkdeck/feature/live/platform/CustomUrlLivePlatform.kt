// Modified by saki-LinkDeck, 2026-12-08: 新增自定义地址直播平台
package com.saki.linkdeck.feature.live.platform

/** 自定义地址：用户粘贴 https 的 HLS / FLV 地址直接播放（通用兜底）。 */
class CustomUrlLivePlatform : LivePlatform {

    override val id: String = "custom"

    override val displayName: String = "自定义地址"

    override val capabilities: LiveCapabilities = LiveCapabilities(
        playUrls = true,
        notes = "直接粘贴 https 的 HLS / FLV 地址播放；http 地址需要明文放行（Q2 待拍板），本片禁用",
    )

    override suspend fun playUrls(roomId: String, preferredQualityId: String?): List<PlayUrl> {
        val url = roomId.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw LiveException.Parse("只支持 http(s) 地址")
        }
        val https = url.startsWith("https://")
        val path = url.substringBefore('?')
        val protocol = if (path.endsWith(".m3u8", ignoreCase = true)) LiveProtocol.HLS else LiveProtocol.FLV
        return listOf(
            PlayUrl(
                url = url,
                protocol = protocol,
                quality = "原画",
                qualityId = "0",
                lineId = "custom",
                note = if (https) null else "需要明文放行（Q2 待拍板）",
                usable = https,
            ),
        )
    }

    override suspend fun roomDetail(roomId: String): LiveRoomDetail {
        val url = roomId.trim()
        val title = url.substringAfter("//").substringBefore('/')
        return LiveRoomDetail(
            room = LiveRoom(
                platformId = id,
                id = url,
                title = title,
                ownerName = "",
            ),
            status = RoomStatus.LIVE,
            statusNote = "自定义地址，无法查询房间状态",
        )
    }
}
