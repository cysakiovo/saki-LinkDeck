// Modified by saki-LinkDeck, 2026-12-08: 新增直播平台抽象
package com.saki.linkdeck.feature.live.platform

/** 播放协议。FLV 由 ExoPlayer 内置 FlvExtractor 处理，HLS 由 HlsMediaSource 处理。 */
enum class LiveProtocol { FLV, HLS }

/** 房间状态。 */
enum class RoomStatus { OFFLINE, LIVE, REPLAY, ENCRYPTED_OR_PAID, NOT_FOUND }

/** 分区节点；父分区带 children，叶子分区带 parentId。 */
data class LiveArea(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val children: List<LiveArea> = emptyList(),
)

/** 列表里的房间摘要。id 是各平台「详情 / 播放 / 弹幕」接口可用的房间号。 */
data class LiveRoom(
    val platformId: String,
    val id: String,
    val extraId: String? = null,
    val title: String,
    val ownerName: String,
    val ownerAvatar: String? = null,
    val cover: String? = null,
    val online: Long? = null,
    val areaName: String? = null,
)

data class LiveRoomDetail(
    val room: LiveRoom,
    val status: RoomStatus,
    val statusNote: String? = null,
    val startedAtEpochMs: Long? = null,
)

/**
 * 一条可播放线路。usable=false 的线路会在 UI 上禁用（当前只允许 https）。
 */
data class PlayUrl(
    val url: String,
    val protocol: LiveProtocol,
    val quality: String,
    val qualityId: String,
    val bitrate: Int? = null,
    val codec: String? = null,
    val lineId: String,
    val expiresAtEpochMs: Long? = null,
    val note: String? = null,
    val usable: Boolean = url.startsWith("https://", ignoreCase = true),
) {
    val key: String get() = "$lineId|$qualityId|$protocol|$codec"
}

/** 统一弹幕事件。 */
enum class DanmakuType { CHAT, GIFT, ENTER, SUPER_CHAT, ONLINE, ROOM_STATE }

sealed interface DanmakuEvent {
    data class Chat(val user: String?, val text: String, val color: Int? = null) : DanmakuEvent
    data class Gift(val user: String?, val giftName: String, val count: Long) : DanmakuEvent
    data class Enter(val user: String?) : DanmakuEvent
    data class SuperChat(val user: String?, val text: String, val price: Long?) : DanmakuEvent
    data class Online(val count: Long) : DanmakuEvent
    data class RoomState(val state: RoomStatus?, val note: String) : DanmakuEvent
}

/** 平台能力声明；UI 按声明降级显示。 */
data class LiveCapabilities(
    val recommend: Boolean = false,
    val areas: Boolean = false,
    val search: Boolean = false,
    val searchIsLocalFilter: Boolean = false,
    val roomDetail: Boolean = false,
    val playUrls: Boolean = false,
    val danmaku: Boolean = false,
    val requiresCredential: Boolean = false,
    val notes: String? = null,
)

enum class CredentialKind { BILIBILI_COOKIE, HUYA_COOKIE, DOUYU_COOKIE }

/** 只接受用户自行提供的凭据；模块内不内置任何账号 / Cookie / 密钥。 */
data class LiveCredential(val kind: CredentialKind, val values: Map<String, String>)

interface CredentialProvider {
    fun credential(platformId: String): LiveCredential?
}

object EmptyCredentialProvider : CredentialProvider {
    override fun credential(platformId: String): LiveCredential? = null
}

sealed class LiveException(val errorCode: String, message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Network(cause: Throwable) : LiveException(
        "network",
        "网络请求失败：" + (cause.message ?: cause::class.java.simpleName),
        cause,
    )

    class Http(val status: Int) : LiveException("http_$status", "服务器返回 HTTP $status")

    class Parse(message: String) : LiveException("parse", "响应解析失败：$message")

    class RiskControl(val platformId: String, val remoteCode: Int, message: String) : LiveException(
        "risk_control",
        "$message（远端错误码 $remoteCode）",
    )

    class RoomNotFound(platformId: String, roomId: String) : LiveException(
        "room_not_found",
        "房间不存在（$platformId/$roomId）",
    )

    class Unsupported(what: String) : LiveException("unsupported", "当前平台不支持：$what")

    class NeedCredential(val platformId: String, val kind: CredentialKind) : LiveException(
        "need_credential",
        "该功能需要用户提供 $platformId 凭据（$kind）",
    )

    class NotPlayable(val reason: String) : LiveException("not_playable", reason)
}

/** 弹幕源：run 挂起直到连接结束或失败，取消协程即关闭连接。 */
interface DanmakuSource {
    suspend fun run(roomId: String, credential: LiveCredential?, onEvent: (DanmakuEvent) -> Unit)
}

/** 平台实现。默认方法一律抛 Unsupported，capabilities 决定 UI 展示。 */
interface LivePlatform {
    val id: String
    val displayName: String
    val capabilities: LiveCapabilities

    suspend fun recommend(): List<LiveRoom> = throw LiveException.Unsupported("$displayName 推荐")

    suspend fun areas(): List<LiveArea> = throw LiveException.Unsupported("$displayName 分区")

    suspend fun roomsInArea(area: LiveArea, page: Int): List<LiveRoom> =
        throw LiveException.Unsupported("$displayName 分区列表")

    suspend fun search(keyword: String, page: Int): List<LiveRoom> =
        throw LiveException.Unsupported("$displayName 搜索")

    suspend fun roomDetail(roomId: String): LiveRoomDetail =
        throw LiveException.Unsupported("$displayName 房间详情")

    suspend fun playUrls(roomId: String, preferredQualityId: String? = null): List<PlayUrl> =
        throw LiveException.Unsupported("$displayName 播放地址")

    fun danmakuSource(): DanmakuSource = throw LiveException.Unsupported("$displayName 弹幕")
}

/**
 * 外部直播地址解析器占位。
 *
 * 计划在后续版本接入 M2 的 yt-dlp 服务以解析 YouTube 直播；本片不实现。
 */
interface ExternalLiveResolver {
    val id: String
    suspend fun resolve(pageUrl: String): List<PlayUrl>
}

object UnimplementedExternalLiveResolver : ExternalLiveResolver {
    override val id: String = "external"
    override suspend fun resolve(pageUrl: String): List<PlayUrl> =
        throw LiveException.Unsupported("外部直播地址解析（计划接入 M2 的 yt-dlp 服务）")
}

/**
 * 斗鱼播放地址签名 SPI 占位。
 *
 * 斗鱼 getH5PlayV1 的 auth 需要平台请求签名，属于风控范畴；按红线本片不实现，
 * 只保留接口形态，等待后续拍板。
 */
interface DouyuStreamSigner {
    suspend fun sign(roomId: String, rate: Int): String?
}
