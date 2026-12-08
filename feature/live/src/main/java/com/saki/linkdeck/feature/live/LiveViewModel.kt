// Modified by saki-LinkDeck, 2026-12-08: 新增直播状态机
package com.saki.linkdeck.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saki.linkdeck.core.ui.R
import com.saki.linkdeck.feature.live.danmaku.DanmakuLine
import com.saki.linkdeck.feature.live.platform.DanmakuEvent
import com.saki.linkdeck.feature.live.platform.LiveArea
import com.saki.linkdeck.feature.live.platform.LiveCapabilities
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LivePlatform
import com.saki.linkdeck.feature.live.platform.LiveRegistry
import com.saki.linkdeck.feature.live.platform.LiveRoom
import com.saki.linkdeck.feature.live.platform.LiveRoomDetail
import com.saki.linkdeck.feature.live.platform.PlayUrl
import com.saki.linkdeck.feature.live.platform.RoomStatus
import com.saki.linkdeck.feature.live.player.LivePlayerSupport
import com.saki.linkdeck.feature.live.player.PlaybackFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlatformEntry(
    val id: String,
    val name: String,
    val capabilities: LiveCapabilities,
)

/** 播放器请求：seq 变化即代表需要重新 prepare。 */
data class PlayerRequest(val seq: Long, val url: PlayUrl)

data class LiveUiState(
    val titleRes: Int = R.string.tab_live,
    val platforms: List<PlatformEntry> = emptyList(),
    val platformId: String? = null,
    val platformName: String = "",
    val capabilities: LiveCapabilities = LiveCapabilities(),
    val areas: List<LiveArea> = emptyList(),
    val selectedAreaId: String? = null,
    val rooms: List<LiveRoom> = emptyList(),
    val searchQuery: String = "",
    val customUrl: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val room: LiveRoom? = null,
    val detail: LiveRoomDetail? = null,
    val online: Long? = null,
    val playUrls: List<PlayUrl> = emptyList(),
    val selectedUrlKey: String? = null,
    val playerRequest: PlayerRequest? = null,
    val playbackMessage: String? = null,
    val danmakuLines: List<DanmakuLine> = emptyList(),
    val danmakuNote: String? = null,
)

class LiveViewModel : ViewModel() {

    private companion object {
        const val MAX_LINES = 200
        const val POLL_INTERVAL_MS = 45_000L
        const val MAX_AUTO_RETRIES = 3
        val COLOR_WHITE = 0xFFFFFFFF.toInt()
        val COLOR_GIFT = 0xFFFFD54F.toInt()
        val COLOR_ENTER = 0xFFB0BEC5.toInt()
        val COLOR_SC = 0xFFFF8A65.toInt()
    }

    private val _uiState = MutableStateFlow(
        LiveUiState(
            platforms = LiveRegistry.platforms.map { PlatformEntry(it.id, it.displayName, it.capabilities) },
        ),
    )
    val uiState: StateFlow<LiveUiState> = _uiState.asStateFlow()

    private var platform: LivePlatform? = null
    private var roomId: String? = null
    private var listJob: Job? = null
    private var roomJob: Job? = null
    private var danmakuJob: Job? = null
    private var refreshJob: Job? = null
    private var pollJob: Job? = null
    private var requestSeq = 0L
    private var lineSeq = 0L
    private var preferredLineId: String? = null
    private var preferredQualityId: String? = null
    private var consecutiveFailures = 0

    fun selectPlatform(id: String) {
        val target = LiveRegistry.byId(id) ?: return
        stopRoomJobs()
        listJob?.cancel()
        platform = target
        _uiState.update {
            it.copy(
                platformId = id,
                platformName = target.displayName,
                capabilities = target.capabilities,
                areas = emptyList(),
                selectedAreaId = null,
                rooms = emptyList(),
                searchQuery = "",
                customUrl = "",
                loading = id != "custom",
                error = null,
                room = null,
                detail = null,
                playUrls = emptyList(),
                selectedUrlKey = null,
                playerRequest = null,
                playbackMessage = null,
                danmakuLines = emptyList(),
                danmakuNote = null,
                online = null,
            )
        }
        if (id == "custom") return
        listJob = viewModelScope.launch {
            val caps = target.capabilities
            val areas = if (caps.areas) attempt { target.areas() } ?: emptyList() else emptyList()
            val rooms = when {
                caps.recommend -> attempt { target.recommend() } ?: emptyList()
                areas.isNotEmpty() -> attempt { target.roomsInArea(areas.first(), 1) } ?: emptyList()
                else -> emptyList()
            }
            _uiState.update {
                it.copy(
                    areas = areas,
                    selectedAreaId = areas.firstOrNull()?.id,
                    rooms = rooms,
                    loading = false,
                    error = if (rooms.isEmpty() && areas.isEmpty()) "未能获取房间列表" else null,
                )
            }
        }
    }

    fun selectArea(area: LiveArea) {
        val target = platform ?: return
        val leaf = if (area.children.isNotEmpty()) area.children.first() else area
        listJob?.cancel()
        _uiState.update { it.copy(selectedAreaId = area.id, rooms = emptyList(), loading = true, error = null) }
        listJob = viewModelScope.launch {
            try {
                val rooms = target.roomsInArea(leaf, 1)
                _uiState.update { it.copy(rooms = rooms, loading = false) }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _uiState.update { it.copy(loading = false, error = describe(t)) }
            }
        }
    }

    fun search(query: String) {
        val target = platform ?: return
        _uiState.update { it.copy(searchQuery = query) }
        listJob?.cancel()
        if (query.isBlank()) return
        listJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val rooms = target.search(query.trim(), 1)
                _uiState.update { it.copy(rooms = rooms, loading = false) }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _uiState.update { it.copy(loading = false, error = describe(t)) }
            }
        }
    }

    fun updateCustomUrl(value: String) {
        _uiState.update { it.copy(customUrl = value) }
    }

    fun playCustomUrl() {
        val target = platform ?: return
        val url = _uiState.value.customUrl.trim()
        if (url.isBlank()) return
        val host = url.substringAfter("//").substringBefore("/")
        openRoom(LiveRoom(platformId = target.id, id = url, title = host, ownerName = "自定义地址"))
    }

    fun openRoom(room: LiveRoom) {
        val target = platform ?: return
        stopRoomJobs()
        roomId = room.id
        preferredLineId = null
        preferredQualityId = null
        consecutiveFailures = 0
        _uiState.update {
            it.copy(
                room = room,
                detail = null,
                online = room.online,
                loading = true,
                error = null,
                playUrls = emptyList(),
                selectedUrlKey = null,
                playerRequest = null,
                playbackMessage = null,
                danmakuLines = emptyList(),
                danmakuNote = null,
            )
        }
        roomJob = viewModelScope.launch {
            val caps = target.capabilities
            val detail = if (caps.roomDetail) {
                try {
                    target.roomDetail(room.id)
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    null
                }
            } else {
                LiveRoomDetail(room, RoomStatus.LIVE, "该平台不支持房间状态查询")
            }
            _uiState.update {
                it.copy(
                    detail = detail,
                    loading = false,
                    error = if (detail == null) "未能获取房间状态" else null,
                    playbackMessage = if (detail == null) null else statusText(detail.status).takeIf { _ -> detail.status != RoomStatus.LIVE },
                )
            }
            if (detail != null && detail.status == RoomStatus.LIVE) {
                if (caps.playUrls) {
                    loadPlayUrls(room.id)
                } else {
                    _uiState.update { it.copy(playbackMessage = "该平台本版不提供播放地址（原因见平台说明）") }
                }
            }
            startDanmaku(room.id)
            startPolling(room.id)
        }
    }

    fun selectPlayUrl(key: String) {
        val url = _uiState.value.playUrls.firstOrNull { it.key == key } ?: return
        if (!url.usable) return
        preferredLineId = url.lineId
        preferredQualityId = url.qualityId
        consecutiveFailures = 0
        _uiState.update { it.copy(selectedUrlKey = key) }
        emitPlayer(url)
        scheduleRefresh(url)
    }

    fun retryPlayback() {
        val id = roomId ?: return
        consecutiveFailures = 0
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch { loadPlayUrls(id) }
    }

    fun onPlaybackStarted() {
        consecutiveFailures = 0
        _uiState.update { it.copy(playbackMessage = null) }
    }

    fun onPlaybackError(throwable: Throwable?) {
        val id = roomId ?: return
        val failure = LivePlayerSupport.classify(throwable)
        if (failure == PlaybackFailure.ENDED) {
            _uiState.update { it.copy(playbackMessage = LivePlayerSupport.message(failure)) }
            return
        }
        consecutiveFailures += 1
        if (consecutiveFailures > MAX_AUTO_RETRIES) {
            _uiState.update { it.copy(playbackMessage = "连续多次失败，已停止自动重试，请手动重试或切换线路") }
            return
        }
        _uiState.update { it.copy(playbackMessage = LivePlayerSupport.message(failure)) }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (failure == PlaybackFailure.NETWORK) {
                delay(5_000L * consecutiveFailures)
            }
            loadPlayUrls(id)
        }
    }

    fun back() {
        val state = _uiState.value
        if (state.room != null) {
            stopRoomJobs()
            _uiState.update {
                it.copy(
                    room = null,
                    detail = null,
                    online = null,
                    playUrls = emptyList(),
                    selectedUrlKey = null,
                    playerRequest = null,
                    playbackMessage = null,
                    danmakuLines = emptyList(),
                    danmakuNote = null,
                    error = null,
                    loading = false,
                )
            }
        } else if (state.platformId != null) {
            stopRoomJobs()
            listJob?.cancel()
            platform = null
            _uiState.update { LiveUiState(platforms = it.platforms) }
        }
    }

    override fun onCleared() {
        stopRoomJobs()
        listJob?.cancel()
        super.onCleared()
    }

    private suspend fun loadPlayUrls(id: String) {
        val target = platform ?: return
        val urls = try {
            target.playUrls(id, preferredQualityId)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            _uiState.update { it.copy(playbackMessage = describe(t)) }
            return
        }
        if (urls.isEmpty()) {
            _uiState.update { it.copy(playUrls = urls, playbackMessage = "未获取到播放地址") }
            return
        }
        val usable = urls.filter { it.usable }
        val chosen = pick(usable)
        _uiState.update { it.copy(playUrls = urls, selectedUrlKey = chosen?.key) }
        if (chosen == null) {
            _uiState.update { it.copy(playbackMessage = "所有线路均不可用（需要明文放行，Q2 待拍板）") }
            return
        }
        preferredLineId = chosen.lineId
        preferredQualityId = chosen.qualityId
        emitPlayer(chosen)
        scheduleRefresh(chosen)
    }

    private fun pick(usable: List<PlayUrl>): PlayUrl? {
        if (usable.isEmpty()) return null
        val line = preferredLineId
        val quality = preferredQualityId
        return usable.firstOrNull { it.lineId == line && it.qualityId == quality }
            ?: usable.firstOrNull { it.qualityId == quality }
            ?: usable.firstOrNull { it.lineId == line }
            ?: usable.first()
    }

    private fun emitPlayer(url: PlayUrl) {
        requestSeq += 1
        _uiState.update { it.copy(playerRequest = PlayerRequest(requestSeq, url), playbackMessage = null) }
    }

    private fun scheduleRefresh(url: PlayUrl) {
        refreshJob?.cancel()
        val expires = url.expiresAtEpochMs ?: return
        val wait = (expires - 60_000L - System.currentTimeMillis()).coerceAtLeast(5_000L)
        refreshJob = viewModelScope.launch {
            delay(wait)
            val id = roomId ?: return@launch
            loadPlayUrls(id)
        }
    }

    private fun startDanmaku(id: String) {
        val target = platform ?: return
        if (!target.capabilities.danmaku) {
            _uiState.update { it.copy(danmakuNote = "该平台弹幕本版不支持") }
            return
        }
        danmakuJob = viewModelScope.launch {
            try {
                target.danmakuSource().run(id, null) { event -> onDanmakuEvent(event) }
                _uiState.update { it.copy(danmakuNote = "弹幕连接已结束") }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _uiState.update { it.copy(danmakuNote = describe(t)) }
            }
        }
    }

    private fun onDanmakuEvent(event: DanmakuEvent) {
        when (event) {
            is DanmakuEvent.Online -> _uiState.update { it.copy(online = event.count) }
            is DanmakuEvent.RoomState -> {
                _uiState.update { it.copy(playbackMessage = event.note) }
            }
            else -> {
                val line = toLine(event) ?: return
                _uiState.update { it.copy(danmakuLines = (it.danmakuLines + line).takeLast(MAX_LINES)) }
            }
        }
    }

    private fun toLine(event: DanmakuEvent): DanmakuLine? {
        lineSeq += 1
        return when (event) {
            is DanmakuEvent.Chat -> DanmakuLine(lineSeq, event.text, normalizeColor(event.color))
            is DanmakuEvent.Gift -> DanmakuLine(
                lineSeq,
                "${event.user ?: "用户"} 送出 ${event.giftName} ×${event.count}",
                COLOR_GIFT,
                true,
            )
            is DanmakuEvent.Enter -> DanmakuLine(lineSeq, "${event.user ?: "用户"} 进入了直播间", COLOR_ENTER)
            is DanmakuEvent.SuperChat -> DanmakuLine(
                lineSeq,
                "${event.user ?: "用户"}：${event.text}",
                COLOR_SC,
                true,
            )
            else -> null
        }
    }

    private fun startPolling(id: String) {
        val target = platform ?: return
        if (!target.capabilities.roomDetail || !target.capabilities.playUrls) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val detail = try {
                    target.roomDetail(id)
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    continue
                }
                _uiState.update { it.copy(detail = detail) }
                if (detail.status != RoomStatus.LIVE) {
                    _uiState.update { it.copy(playbackMessage = statusText(detail.status)) }
                    break
                }
            }
        }
    }

    private fun stopRoomJobs() {
        roomJob?.cancel()
        danmakuJob?.cancel()
        refreshJob?.cancel()
        pollJob?.cancel()
        roomJob = null
        danmakuJob = null
        refreshJob = null
        pollJob = null
        roomId = null
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        null
    }

    private fun statusText(status: RoomStatus): String = when (status) {
        RoomStatus.LIVE -> "直播中"
        RoomStatus.OFFLINE -> "主播未开播"
        RoomStatus.REPLAY -> "当前为轮播或回放"
        RoomStatus.ENCRYPTED_OR_PAID -> "房间已加密或需要付费"
        RoomStatus.NOT_FOUND -> "房间不存在"
    }

    /** 去掉查询串，避免带签名的地址出现在界面上。 */
    private fun describe(t: Throwable): String {
        val raw = when (t) {
            is LiveException -> t.message ?: "未知错误"
            else -> t.message ?: t::class.java.simpleName
        }
        return raw.replace(Regex("[?&][A-Za-z0-9_]+=[^\\s&]*"), "?…").take(160)
    }

    private fun normalizeColor(raw: Int?): Int {
        val value = raw ?: return COLOR_WHITE
        return if (value in 0..0xFFFFFF) (0xFF000000.toInt() or value) else value
    }
}
