// Modified by saki-LinkDeck, 2026-12-08: 新增直播平台注册表
package com.saki.linkdeck.feature.live.platform

import com.saki.linkdeck.feature.live.platform.bilibili.BilibiliLivePlatform
import com.saki.linkdeck.feature.live.platform.douyu.DouyuLivePlatform
import com.saki.linkdeck.feature.live.platform.huya.HuyaLivePlatform

object LiveRegistry {

    val platforms: List<LivePlatform> = listOf(
        BilibiliLivePlatform(),
        HuyaLivePlatform(),
        DouyuLivePlatform(),
        CustomUrlLivePlatform(),
        PlaceholderLivePlatform("douyin", "抖音", "未实现：需要用户凭据与风控相关能力，Q3 待拍板"),
        PlaceholderLivePlatform("kuaishou", "快手", "未实现：需要用户凭据与风控相关能力，Q3 待拍板"),
        PlaceholderLivePlatform("youtube", "YouTube", "未实现：计划通过 ExternalLiveResolver 接入解析服务，Q15 待拍板"),
    )

    /** 后续接 M2 的 yt-dlp 服务解析 YouTube 直播；本片不实现。 */
    val externalResolver: ExternalLiveResolver = UnimplementedExternalLiveResolver

    fun byId(id: String): LivePlatform? = platforms.firstOrNull { it.id == id }
}
