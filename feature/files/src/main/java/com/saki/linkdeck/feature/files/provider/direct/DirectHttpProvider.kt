// Modified by saki-LinkDeck, 2026-12-08: M3 T0 直链 Provider（ADR-003 §2.6）
package com.saki.linkdeck.feature.files.provider.direct

import com.saki.linkdeck.feature.files.provider.LinkProvider
import com.saki.linkdeck.feature.files.provider.ProviderCapabilities
import com.saki.linkdeck.feature.files.provider.ProviderId
import com.saki.linkdeck.feature.files.provider.detect.UrlNormalizer
import com.saki.linkdeck.feature.files.provider.model.ChecksumExpectation
import com.saki.linkdeck.feature.files.provider.model.ChecksumKind
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.DownloadTicket
import com.saki.linkdeck.feature.files.provider.model.NodePage
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.model.ShareRef
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * 任意 http/https 直链。规范化时去片段、补协议、拒绝非 http 协议与内网/回环地址；
 * resolveDownload 先探测 Content-Length / Accept-Ranges / Content-Disposition，
 * 不支持 Range 时把 maxConnections 降为 1。
 */
class DirectHttpProvider(private val httpFactory: () -> OkHttpClient) : LinkProvider {

    constructor(http: OkHttpClient) : this({ http })

    private val http: OkHttpClient by lazy { httpFactory() }

    override val id: ProviderId = ProviderId.DIRECT_HTTP
    override val displayName: String = "直链"

    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        requiresLogin = false,
        anonymousListDir = false,
        requiresTempSave = false,
        mayRequireTempSave = false,
        maxConnections = 8,
        requiresCaptcha = false,
        supportsFolder = false,
        supportsRange = true,
        checksumKind = ChecksumKind.SHA256,
        implemented = true,
    )

    override fun matches(url: String): Boolean = UrlNormalizer.normalizeHttp(url) != null

    override fun normalize(url: String): String? = UrlNormalizer.normalizeHttp(url)

    override suspend fun parseShare(link: DetectedLink): ProviderResult<ShareRef> {
        val normalized = normalize(link.rawText) ?: normalize(link.normalizedUrl)
            ?: return ProviderResult.Failure("DIRECT_BAD_URL", "不是有效的 http/https 链接", false)
        return ProviderResult.Success(
            ShareRef(
                providerId = id,
                shareId = normalized,
                passcode = link.passcode,
                rootNodeId = normalized,
                displayName = ContentDispositionParser.fromUrl(normalized)
                    ?: UrlNormalizer.hostOf(normalized)
                    ?: "直链文件",
                providerMeta = mapOf("url" to normalized),
            ),
        )
    }

    override suspend fun listDir(share: ShareRef, parentId: String?, cursor: String?): ProviderResult<NodePage> =
        ProviderResult.Unsupported("直链不支持目录浏览")

    override suspend fun resolveDownload(share: ShareRef, node: RemoteNode): ProviderResult<DownloadTicket> =
        withContext(Dispatchers.IO) {
            val url = share.providerMeta["url"] ?: share.shareId
            val probe = probe(url)
                ?: return@withContext ProviderResult.Failure(
                    "DIRECT_PROBE_FAILED",
                    "无法探测链接（可能已失效或被服务器拒绝）",
                    true,
                )
            val fileName = ContentDispositionParser.fileName(probe.disposition)
                ?: ContentDispositionParser.fromUrl(url)
                ?: node.name
            val checksum = node.checksum
                ?.takeIf { it.length == 64 && it.all { c -> c.isDigit() || c.lowercaseChar() in 'a'..'f' } }
                ?.let { ChecksumExpectation(ChecksumKind.SHA256, it.lowercase(), conditional = false) }
            ProviderResult.Success(
                DownloadTicket(
                    url = url,
                    headers = emptyMap(),
                    expiresAt = null,
                    size = probe.size,
                    supportsRange = probe.supportsRange,
                    maxConnections = if (probe.supportsRange) capabilities.maxConnections else 1,
                    checksumExpectation = checksum,
                    decryptSpec = null,
                    fileName = fileName,
                ),
            )
        }

    private data class Probe(
        val size: Long,
        val supportsRange: Boolean,
        val disposition: String?,
        val contentType: String?,
    )

    private fun probe(url: String): Probe? {
        val head = Request.Builder().url(url).head().build()
        try {
            http.newCall(head).execute().use { response ->
                if (response.isSuccessful) {
                    val size = response.header("Content-Length")?.toLongOrNull() ?: -1L
                    val ranges = response.header("Accept-Ranges")?.lowercase()
                    return Probe(
                        size = size,
                        supportsRange = ranges == "bytes",
                        disposition = response.header("Content-Disposition"),
                        contentType = response.header("Content-Type"),
                    )
                }
            }
        } catch (e: IOException) {
            // HEAD 不可用时退到 Range GET 探测。
        }

        val get = Request.Builder().url(url).header("Range", "bytes=0-0").get().build()
        return try {
            http.newCall(get).execute().use { response ->
                when {
                    response.code == 206 -> Probe(
                        size = parseContentRangeTotal(response.header("Content-Range")) ?: -1L,
                        supportsRange = true,
                        disposition = response.header("Content-Disposition"),
                        contentType = response.header("Content-Type"),
                    )
                    response.isSuccessful -> Probe(
                        size = response.header("Content-Length")?.toLongOrNull() ?: -1L,
                        supportsRange = response.header("Accept-Ranges")?.lowercase() == "bytes",
                        disposition = response.header("Content-Disposition"),
                        contentType = response.header("Content-Type"),
                    )
                    else -> null
                }
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun parseContentRangeTotal(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val slash = raw.lastIndexOf('/')
        if (slash < 0) return null
        val total = raw.substring(slash + 1).trim()
        return if (total == "*") null else total.toLongOrNull()
    }
}
