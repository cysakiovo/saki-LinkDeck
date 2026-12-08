// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘核心模型（ADR-003 §2.2）
package com.saki.linkdeck.feature.files.provider.model

import com.saki.linkdeck.feature.files.provider.ProviderId

/** 粘贴文案中识别出的单个链接。 */
data class DetectedLink(
    val providerId: ProviderId,
    val rawText: String,
    val normalizedUrl: String,
    val passcode: String? = null,
    val decryptionKey: String? = null,
    val sourceOffset: Int = 0,
)

/** 解析后的分享引用。[providerMeta] 为不透明键值，Provider 自行解释。 */
data class ShareRef(
    val providerId: ProviderId,
    val shareId: String,
    val passcode: String? = null,
    val rootNodeId: String,
    val displayName: String,
    val expiresAt: Long? = null,
    val providerMeta: Map<String, String> = emptyMap(),
)

/** 远端节点（文件或目录）。 */
data class RemoteNode(
    val id: String,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val mtime: Long,
    val path: String,
    val checksum: String? = null,
    val providerMeta: Map<String, String> = emptyMap(),
)

/** 目录分页结果。 */
data class NodePage(
    val items: List<RemoteNode>,
    val nextCursor: String? = null,
)

enum class ChecksumKind { SHA256, MD5, CRC64, MEGA_MAC, NONE }

/** 校验期望。[conditional] 为 true 时允许缺失（全零或平台未提供）而不判失败。 */
data class ChecksumExpectation(
    val kind: ChecksumKind,
    val value: String?,
    val conditional: Boolean,
)

enum class DecryptKind { NONE, MEGA_AES_CTR }

/** 分片与解密正交：引擎在写入前按偏移接解密流。 */
data class DecryptSpec(
    val kind: DecryptKind,
    val keyBase64: String? = null,
    val nonceBase64: String? = null,
    val metaMacBase64: String? = null,
)

/** 下载票据。[expiresAt] 必须可信，引擎据此刷新而不重下已完成分片。 */
data class DownloadTicket(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val expiresAt: Long? = null,
    val size: Long,
    val supportsRange: Boolean,
    val maxConnections: Int,
    val checksumExpectation: ChecksumExpectation? = null,
    val decryptSpec: DecryptSpec? = null,
    val fileName: String? = null,
)

/** 临时转存句柄。v1.0.0 不产生，仅预留。 */
data class TempSaveHandle(
    val providerId: ProviderId,
    val remoteId: String,
    val expiresAt: Long? = null,
)

/** 登录凭据输入。v1.0.0 不实现登录，仅保留接口占位。 */
data class CredentialInput(
    val kind: String,
    val values: Map<String, String>,
)

data class AccountInfo(
    val displayName: String,
    val providerMeta: Map<String, String> = emptyMap(),
)
