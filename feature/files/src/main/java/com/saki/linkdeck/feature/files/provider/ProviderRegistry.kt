// Modified by saki-LinkDeck, 2026-12-08: M3 Provider 注册表（ADR-003 §2.7）
package com.saki.linkdeck.feature.files.provider

import com.saki.linkdeck.feature.files.provider.direct.DirectHttpProvider
import com.saki.linkdeck.feature.files.provider.mega.MegaApiClient
import com.saki.linkdeck.feature.files.provider.mega.MegaProvider
import com.saki.linkdeck.feature.files.provider.net.ProviderHttp
import okhttp3.OkHttpClient

/**
 * 持有全部 Provider（含未实现者），按注册顺序匹配，冲突按注册优先级。
 * 注册顺序：需登录占位 → Mega → 直链（直链是兜底，必须放最后，否则会吞掉网盘链接）。
 */
class ProviderRegistry(private val providers: List<LinkProvider>) {

    val all: List<LinkProvider> get() = providers

    fun byId(id: ProviderId): LinkProvider? = providers.firstOrNull { it.id == id }

    fun byId(value: String): LinkProvider? = providers.firstOrNull { it.id.value == value }

    fun match(url: String): LinkProvider? = providers.firstOrNull { it.matches(url) }

    companion object {
        fun default(httpFactory: () -> OkHttpClient = { ProviderHttp.create() }): ProviderRegistry {
            return ProviderRegistry(
                listOf(
                    PlannedProvider(
                        id = ProviderId.PAN123,
                        displayName = "123 云盘",
                        hostSuffixes = listOf("123pan.com", "123865.com", "123684.com", "123912.com"),
                    ),
                    PlannedProvider(
                        id = ProviderId.BAIDU,
                        displayName = "百度网盘",
                        hostSuffixes = listOf("pan.baidu.com", "yun.baidu.com", "bpan.baidu.com"),
                    ),
                    PlannedProvider(
                        id = ProviderId.QUARK,
                        displayName = "夸克网盘",
                        hostSuffixes = listOf("pan.quark.cn", "drive.quark.cn"),
                    ),
                    MegaProvider(MegaApiClient(httpFactory)),
                    DirectHttpProvider(httpFactory),
                ),
            )
        }
    }
}
