// Modified by saki-LinkDeck, 2026-12-08: M3 需登录梯队占位（ADR-003 §2.6/§2.7）
package com.saki.linkdeck.feature.files.provider

import com.saki.linkdeck.feature.files.provider.detect.UrlNormalizer
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.DownloadTicket
import com.saki.linkdeck.feature.files.provider.model.NodePage
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.model.ShareRef
import com.saki.linkdeck.feature.files.provider.result.ProviderResult

/**
 * 需登录梯队占位：只提供 id / displayName / capabilities（implemented=false、requiresLogin=true），
 * 其余方法一律返回 Unsupported。UI 据此显示「暂不支持，需要登录」而不是隐藏入口。
 */
class PlannedProvider(
    override val id: ProviderId,
    override val displayName: String,
    private val hostSuffixes: List<String>,
    private val reason: String = "需要登录",
) : LinkProvider {

    override val capabilities: ProviderCapabilities = ProviderCapabilities.plannedLoginOnly()

    override fun matches(url: String): Boolean = UrlNormalizer.hostMatches(url, hostSuffixes)

    override fun normalize(url: String): String? = url.trim().ifEmpty { null }

    override suspend fun parseShare(link: DetectedLink): ProviderResult<ShareRef> =
        ProviderResult.Unsupported(reason)

    override suspend fun listDir(share: ShareRef, parentId: String?, cursor: String?): ProviderResult<NodePage> =
        ProviderResult.Unsupported(reason)

    override suspend fun resolveDownload(share: ShareRef, node: RemoteNode): ProviderResult<DownloadTicket> =
        ProviderResult.Unsupported(reason)
}
