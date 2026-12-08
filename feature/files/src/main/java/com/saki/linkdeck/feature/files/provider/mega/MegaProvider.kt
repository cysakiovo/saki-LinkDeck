// Modified by saki-LinkDeck, 2026-12-08: M3 Mega Provider（ADR-003 §2.6、§5）
package com.saki.linkdeck.feature.files.provider.mega

import com.saki.linkdeck.feature.files.provider.LinkProvider
import com.saki.linkdeck.feature.files.provider.ProviderCapabilities
import com.saki.linkdeck.feature.files.provider.ProviderId
import com.saki.linkdeck.feature.files.provider.model.ChecksumExpectation
import com.saki.linkdeck.feature.files.provider.model.ChecksumKind
import com.saki.linkdeck.feature.files.provider.model.DecryptKind
import com.saki.linkdeck.feature.files.provider.model.DecryptSpec
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.DownloadTicket
import com.saki.linkdeck.feature.files.provider.model.NodePage
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.model.ShareRef
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Mega 匿名单文件与文件夹链接：链接解析 → 文件树 → 下载直链 → AES-CTR 流式解密 + MAC 校验。
 * 不做任何登录、凭证持久化与临时转存。
 */
class MegaProvider(private val api: MegaApiClient) : LinkProvider {

    override val id: ProviderId = ProviderId.MEGA
    override val displayName: String = "Mega"

    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        requiresLogin = false,
        anonymousListDir = true,
        requiresTempSave = false,
        mayRequireTempSave = false,
        maxConnections = 4,
        requiresCaptcha = false,
        supportsFolder = true,
        supportsRange = true,
        checksumKind = ChecksumKind.MEGA_MAC,
        implemented = true,
    )

    private val folderCache = ConcurrentHashMap<String, CachedFolder>()

    override fun matches(url: String): Boolean = MegaLinkParser.isMegaUrl(url)

    override fun normalize(url: String): String? = MegaLinkParser.normalize(url)

    override fun extractKey(url: String): String? = MegaLinkParser.parse(url)?.keyBase64

    override suspend fun parseShare(link: DetectedLink): ProviderResult<ShareRef> {
        val parsed = MegaLinkParser.parse(link.normalizedUrl) ?: MegaLinkParser.parse(link.rawText)
            ?: return ProviderResult.Failure("MEGA_BAD_LINK", "无法从链接解析节点 ID 与密钥", false)
        val meta = mapOf(
            "kind" to parsed.kind.name.lowercase(),
            "key" to parsed.keyBase64,
            "handle" to parsed.handle,
        )
        return ProviderResult.Success(
            ShareRef(
                providerId = id,
                shareId = parsed.handle,
                passcode = link.passcode,
                rootNodeId = parsed.handle,
                displayName = if (parsed.kind == MegaLink.Kind.FOLDER) "Mega 文件夹" else "Mega 文件",
                providerMeta = meta,
            ),
        )
    }

    override suspend fun listDir(share: ShareRef, parentId: String?, cursor: String?): ProviderResult<NodePage> {
        val kind = share.providerMeta["kind"]
            ?: return ProviderResult.Failure("MEGA_BAD_SHARE", "分享引用缺少 kind", false)
        return if (kind == "file") {
            if (parentId != null) {
                ProviderResult.Success(NodePage(emptyList(), null))
            } else {
                listFileNode(share)
            }
        } else {
            listFolder(share, parentId ?: share.rootNodeId, cursor)
        }
    }

    override suspend fun resolveDownload(share: ShareRef, node: RemoteNode): ProviderResult<DownloadTicket> {
        val kind = share.providerMeta["kind"] ?: node.providerMeta["kind"]
            ?: return ProviderResult.Failure("MEGA_BAD_SHARE", "分享引用缺少 kind", false)
        if (node.isDir) return ProviderResult.Unsupported("目录不能直接下载")
        val keyB64 = node.providerMeta["key"]?.takeIf { it.isNotEmpty() } ?: share.providerMeta["key"]
            ?: return ProviderResult.Failure("MEGA_EKEY", "缺少节点密钥", false)
        val fileKey = MegaCrypto.FileKey.fromLinkKey(MegaCrypto.base64UrlDecode(keyB64))
            ?: return ProviderResult.Failure("MEGA_EKEY", "节点密钥长度非法", false)
        val handle = node.providerMeta["handle"] ?: node.id
        val isFileLink = kind == "file"
        val body = if (isFileLink) {
            "[{\"a\":\"g\",\"g\":1,\"ssl\":2,\"p\":\"" + handle + "\"}]"
        } else {
            "[{\"a\":\"g\",\"g\":1,\"ssl\":2,\"n\":\"" + handle + "\"}]"
        }
        val folderHandle = if (isFileLink) null else (share.providerMeta["handle"] ?: share.shareId)
        val response = api.request(folderHandle, body)
        val obj = when (response) {
            is MegaResponse.Ok -> response.body
            is MegaResponse.Error -> return MegaErrorMapper.toResult(response.code)
            is MegaResponse.Transport -> return response.result
        }
        val url = obj.str("g")
            ?: return ProviderResult.Failure("MEGA_NO_URL", "Mega 未返回下载地址", true)
        val size = obj.long("s") ?: node.size
        val expirySeconds = obj.long("e")
        val expiresAt = expirySeconds?.let { System.currentTimeMillis() + it * 1000L }
        val name = obj.str("at")
            ?.let { attrs -> MegaCrypto.decryptAttributes(fileKey.aesKey, attrs) }
            ?.let { json -> MegaCrypto.parseAttributeName(json) }
            ?: node.name
        val metaMacZero = fileKey.metaMac.all { it == 0.toByte() }
        return ProviderResult.Success(
            DownloadTicket(
                url = url,
                headers = emptyMap(),
                expiresAt = expiresAt,
                size = size,
                supportsRange = true,
                maxConnections = capabilities.maxConnections,
                checksumExpectation = ChecksumExpectation(
                    kind = ChecksumKind.MEGA_MAC,
                    value = MegaCrypto.base64UrlEncode(fileKey.metaMac),
                    conditional = metaMacZero,
                ),
                decryptSpec = DecryptSpec(
                    kind = DecryptKind.MEGA_AES_CTR,
                    keyBase64 = MegaCrypto.base64UrlEncode(fileKey.aesKey),
                    nonceBase64 = MegaCrypto.base64UrlEncode(fileKey.nonce),
                    metaMacBase64 = MegaCrypto.base64UrlEncode(fileKey.metaMac),
                ),
                fileName = name,
            ),
        )
    }

    private suspend fun listFileNode(share: ShareRef): ProviderResult<NodePage> {
        val handle = share.providerMeta["handle"] ?: share.shareId
        val keyB64 = share.providerMeta["key"]
            ?: return ProviderResult.Failure("MEGA_BAD_SHARE", "分享引用缺少密钥", false)
        val fileKey = MegaCrypto.FileKey.fromLinkKey(MegaCrypto.base64UrlDecode(keyB64))
            ?: return ProviderResult.Failure("MEGA_EKEY", "链接密钥长度非法", false)
        val response = api.request(null, "[{\"a\":\"g\",\"g\":1,\"ssl\":2,\"p\":\"" + handle + "\"}]")
        val obj = when (response) {
            is MegaResponse.Ok -> response.body
            is MegaResponse.Error -> return MegaErrorMapper.toResult(response.code)
            is MegaResponse.Transport -> return response.result
        }
        val size = obj.long("s") ?: 0L
        val name = obj.str("at")
            ?.let { attrs -> MegaCrypto.decryptAttributes(fileKey.aesKey, attrs) }
            ?.let { json -> MegaCrypto.parseAttributeName(json) }
            ?: handle
        val node = RemoteNode(
            id = handle,
            name = name,
            isDir = false,
            size = size,
            mtime = 0L,
            path = "/" + name,
            providerMeta = mapOf("key" to keyB64, "handle" to handle, "kind" to "file"),
        )
        return ProviderResult.Success(NodePage(listOf(node), null))
    }

    private suspend fun listFolder(share: ShareRef, parentHandle: String, cursor: String?): ProviderResult<NodePage> {
        val keyB64 = share.providerMeta["key"]
            ?: return ProviderResult.Failure("MEGA_BAD_SHARE", "分享引用缺少密钥", false)
        val shareKey = MegaCrypto.folderKeyFromLinkKey(MegaCrypto.base64UrlDecode(keyB64))
            ?: return ProviderResult.Failure("MEGA_EKEY", "目录密钥长度非法", false)
        val folderHandle = share.providerMeta["handle"] ?: share.shareId
        val folder = when (val loaded = loadFolder(folderHandle, shareKey)) {
            is ProviderResult.Success -> loaded.value
            is ProviderResult.Failure -> return loaded
            is ProviderResult.RateLimited -> return loaded
            is ProviderResult.NeedsLogin -> return loaded
            is ProviderResult.NeedsPasscode -> return loaded
            is ProviderResult.NeedsCaptcha -> return loaded
            is ProviderResult.Expired -> return loaded
            is ProviderResult.Unsupported -> return loaded
        }
        val children = folder.children(parentHandle)
            .map { it.toRemoteNode(share) }
            .sortedWith(compareBy({ !it.isDir }, { it.name.lowercase() }))
        val start = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val end = minOf(start + PAGE_SIZE, children.size)
        val page = if (start < end) children.subList(start, end) else emptyList()
        val next = if (end < children.size) end.toString() else null
        return ProviderResult.Success(NodePage(page, next))
    }

    private suspend fun loadFolder(handle: String, shareKey: ByteArray): ProviderResult<MegaFolder> {
        val cached = folderCache[handle]
        if (cached != null &&
            cached.key.size == shareKey.size &&
            cached.key.contentEquals(shareKey) &&
            System.currentTimeMillis() - cached.loadedAt < CACHE_TTL_MS
        ) {
            return ProviderResult.Success(cached.folder)
        }
        val response = api.request(handle, "[{\"a\":\"f\",\"c\":1,\"ca\":1,\"r\":1}]")
        return when (response) {
            is MegaResponse.Ok -> {
                val nodes = response.body["f"] as? JsonArray
                    ?: return ProviderResult.Failure("MEGA_BAD_TREE", "文件夹响应缺少 f 数组", true)
                val folder = MegaNodeTree.build(handle, shareKey, nodes)
                folderCache[handle] = CachedFolder(folder, shareKey.copyOf(), System.currentTimeMillis())
                ProviderResult.Success(folder)
            }
            is MegaResponse.Error -> MegaErrorMapper.toResult(response.code)
            is MegaResponse.Transport -> response.result
        }
    }

    private fun MegaNodeEntry.toRemoteNode(share: ShareRef): RemoteNode {
        val meta = HashMap<String, String>()
        meta["handle"] = handle
        meta["kind"] = if (type == 0) "file" else "folder"
        meta["share"] = share.shareId
        keyBase64?.let { meta["key"] = it }
        return RemoteNode(
            id = handle,
            name = name ?: handle,
            isDir = type != 0,
            size = size,
            mtime = mtime * 1000L,
            path = "/" + handle,
            providerMeta = meta,
        )
    }

    private data class CachedFolder(val folder: MegaFolder, val key: ByteArray, val loadedAt: Long)

    private companion object {
        const val PAGE_SIZE = 100
        const val CACHE_TTL_MS = 5 * 60 * 1000L
    }
}

private fun JsonObject.str(name: String): String? =
    (this[name] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.long(name: String): Long? =
    (this[name] as? JsonPrimitive)?.longOrNull
