// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘 Provider 契约（ADR-003 §2.3）
package com.saki.linkdeck.feature.files.provider

import com.saki.linkdeck.feature.files.provider.model.AccountInfo
import com.saki.linkdeck.feature.files.provider.model.CredentialInput
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.DownloadTicket
import com.saki.linkdeck.feature.files.provider.model.NodePage
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.model.ShareRef
import com.saki.linkdeck.feature.files.provider.model.TempSaveHandle
import com.saki.linkdeck.feature.files.provider.result.ProviderResult

/**
 * Provider 契约。Provider 层不得依赖 UI 或 WorkManager。
 * [matches] 必须是纯本地判断，不发任何请求。
 */
interface LinkProvider {
    val id: ProviderId
    val displayName: String
    val capabilities: ProviderCapabilities

    fun matches(url: String): Boolean

    /** 规范化链接；返回 null 表示拒绝（协议不支持、地址非法等）。 */
    fun normalize(url: String): String? = url

    /** 提取链接内嵌的解密密钥（仅 Mega 使用）。 */
    fun extractKey(url: String): String? = null

    suspend fun parseShare(link: DetectedLink): ProviderResult<ShareRef>

    suspend fun listDir(share: ShareRef, parentId: String?, cursor: String?): ProviderResult<NodePage>

    suspend fun resolveDownload(share: ShareRef, node: RemoteNode): ProviderResult<DownloadTicket>

    /** v1.0.0 不做登录，默认返回 Unsupported。 */
    suspend fun login(credential: CredentialInput): ProviderResult<AccountInfo> =
        ProviderResult.Unsupported("v1.0.0 不实现登录")

    /** v1.0.0 不做临时转存，默认返回 Unsupported。 */
    suspend fun cleanupTemp(handle: TempSaveHandle): ProviderResult<Unit> =
        ProviderResult.Unsupported("v1.0.0 不实现临时转存")
}
