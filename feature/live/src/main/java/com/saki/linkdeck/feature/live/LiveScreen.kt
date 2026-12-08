// Modified by saki-LinkDeck, 2026-12-08: 新增直播 Tab 界面
package com.saki.linkdeck.feature.live

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.saki.linkdeck.feature.live.danmaku.DanmakuLayer
import com.saki.linkdeck.feature.live.platform.LiveCapabilities
import com.saki.linkdeck.feature.live.platform.LiveRoom
import com.saki.linkdeck.feature.live.platform.RoomStatus
import com.saki.linkdeck.feature.live.player.LivePlayerSupport
import com.saki.linkdeck.feature.live.settings.LiveDanmakuPrefs
import com.saki.linkdeck.feature.live.settings.LiveDanmakuSettings

@Composable
fun LiveScreen(bottomInnerPadding: Dp) {
    val viewModel: LiveViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { LiveDanmakuSettings.init(context) }
    val prefs by LiveDanmakuSettings.flow.collectAsStateWithLifecycle()
    val room = state.room
    Box(modifier = Modifier.fillMaxSize().padding(bottom = bottomInnerPadding)) {
        when {
            room != null -> RoomPage(room, state, prefs, viewModel)
            state.platformId != null -> PlatformPage(state, viewModel)
            else -> PlatformList(state, viewModel)
        }
    }
}

@Composable
private fun PlatformList(state: LiveUiState, viewModel: LiveViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("直播", style = MaterialTheme.typography.titleLarge) }
        items(state.platforms) { entry ->
            Card(
                onClick = { viewModel.selectPlatform(entry.id) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(entry.name, style = MaterialTheme.typography.titleMedium)
                    Text(capabilityText(entry.capabilities), style = MaterialTheme.typography.bodySmall)
                    val notes = entry.capabilities.notes
                    if (notes != null) {
                        Text(notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformPage(state: LiveUiState, viewModel: LiveViewModel) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { viewModel.back() }) { Text("返回") }
            Text(
                state.platformName,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (state.loading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            }
        }
        val notes = state.capabilities.notes
        if (notes != null) {
            Text(notes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (state.platformId == "custom") {
            CustomUrlPanel(state, viewModel)
            return@Column
        }
        if (state.capabilities.search) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.search(it) },
                label = { Text(if (state.capabilities.searchIsLocalFilter) "搜索（本地过滤）" else "搜索") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (state.capabilities.searchIsLocalFilter) {
                Text(
                    "当前对已加载的列表做本地关键词过滤；平台搜索接口需要签名，本版未接入。",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        if (state.capabilities.areas && state.areas.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.areas) { area ->
                    FilterChip(
                        selected = state.selectedAreaId == area.id,
                        onClick = { viewModel.selectArea(area) },
                        label = { Text(area.name) },
                    )
                }
            }
        }
        val error = state.error
        if (error != null) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(state.rooms) { room ->
                RoomRow(room) { viewModel.openRoom(room) }
            }
            if (state.rooms.isEmpty() && !state.loading) {
                item { Text("暂无房间", modifier = Modifier.padding(16.dp)) }
            }
        }
    }
}

@Composable
private fun CustomUrlPanel(state: LiveUiState, viewModel: LiveViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("粘贴 https 的 HLS（.m3u8）或 FLV 地址直接播放。")
        OutlinedTextField(
            value = state.customUrl,
            onValueChange = { viewModel.updateCustomUrl(it) },
            label = { Text("播放地址") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { viewModel.playCustomUrl() },
            enabled = state.customUrl.isNotBlank(),
        ) { Text("播放") }
        Text(
            "http 明文地址需要 Network Security Config 放行（Q2 待拍板），本版会标记为不可用。",
            style = MaterialTheme.typography.bodySmall,
        )
        val error = state.error
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RoomRow(room: LiveRoom, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            room.title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(roomSubtitle(room), style = MaterialTheme.typography.bodySmall)
    }
    HorizontalDivider()
}

@Composable
private fun RoomPage(
    room: LiveRoom,
    state: LiveUiState,
    prefs: LiveDanmakuPrefs,
    viewModel: LiveViewModel,
) {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    val dataSourceFactory = remember { LivePlayerSupport.dataSourceFactory() }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                viewModel.onPlaybackError(error)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) viewModel.onPlaybackStarted()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    val request = state.playerRequest
    LaunchedEffect(request?.seq) {
        if (request != null) {
            player.setMediaSource(LivePlayerSupport.mediaSource(dataSourceFactory, request.url))
            player.prepare()
            player.playWhenReady = true
        } else {
            player.stop()
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { viewModel.back() }) { Text("返回") }
            Text(
                room.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
        ) {
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).also { view -> player.setVideoSurfaceView(view) }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (prefs.enabled) {
                DanmakuLayer(
                    lines = state.danmakuLines,
                    opacity = prefs.opacity,
                    maxOnScreen = prefs.maxOnScreen,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            val message = state.playbackMessage
            if (message != null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        message,
                        color = Color.White,
                        modifier = Modifier.background(Color(0x99000000)).padding(8.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(statusText(state), style = MaterialTheme.typography.titleSmall)
            val statusNote = state.detail?.statusNote
            if (statusNote != null) {
                Text(statusNote, style = MaterialTheme.typography.bodySmall)
            }
            Text(roomSubtitle(room))
            if (state.playUrls.isEmpty() && !state.loading) {
                Text("当前没有可播放的线路。", style = MaterialTheme.typography.bodySmall)
            }
            if (state.playUrls.isNotEmpty()) {
                Text("线路 / 清晰度", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.playUrls) { url ->
                        FilterChip(
                            selected = state.selectedUrlKey == url.key,
                            enabled = url.usable,
                            onClick = { viewModel.selectPlayUrl(url.key) },
                            label = { Text("${url.lineId} · ${url.quality} · ${url.protocol}") },
                        )
                    }
                }
                val selected = state.playUrls.firstOrNull { it.key == state.selectedUrlKey }
                val note = selected?.note ?: state.playUrls.firstOrNull { !it.usable }?.note
                if (note != null) {
                    Text(note, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("弹幕", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.weight(1f))
                Switch(
                    checked = prefs.enabled,
                    onCheckedChange = { value ->
                        LiveDanmakuSettings.update { it.copy(enabled = value) }
                    },
                )
            }
            Text("不透明度 ${(prefs.opacity * 100).toInt()}%")
            Slider(
                value = prefs.opacity,
                onValueChange = { value ->
                    LiveDanmakuSettings.update { it.copy(opacity = value) }
                },
                valueRange = 0.1f..1f,
            )
            Text("同时在屏上限 ${prefs.maxOnScreen}")
            Slider(
                value = prefs.maxOnScreen.toFloat(),
                onValueChange = { value ->
                    LiveDanmakuSettings.update { it.copy(maxOnScreen = value.toInt()) }
                },
                valueRange = 5f..100f,
            )
            val danmakuNote = state.danmakuNote
            if (danmakuNote != null) {
                Text(danmakuNote, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { viewModel.retryPlayback() }) { Text("重试") }
        }
    }
}

private fun roomSubtitle(room: LiveRoom): String {
    val builder = StringBuilder(room.ownerName)
    val area = room.areaName
    if (area != null) builder.append(" · ").append(area)
    val online = room.online
    if (online != null) builder.append(" · 人气 ").append(online)
    return builder.toString()
}

private fun statusText(state: LiveUiState): String = when (state.detail?.status) {
    RoomStatus.LIVE -> "直播中"
    RoomStatus.OFFLINE -> "主播未开播"
    RoomStatus.REPLAY -> "当前为轮播或回放"
    RoomStatus.ENCRYPTED_OR_PAID -> "房间已加密或需要付费"
    RoomStatus.NOT_FOUND -> "房间不存在"
    null -> if (state.loading) "正在获取房间状态" else "房间状态未知"
}

private fun capabilityText(capabilities: LiveCapabilities): String {
    val parts = mutableListOf<String>()
    if (capabilities.recommend) parts.add("推荐")
    if (capabilities.areas) parts.add("分区")
    if (capabilities.search) parts.add(if (capabilities.searchIsLocalFilter) "本地搜索" else "搜索")
    if (capabilities.roomDetail) parts.add("房间详情")
    if (capabilities.playUrls) parts.add("播放")
    if (capabilities.danmaku) parts.add("弹幕")
    if (capabilities.requiresCredential) parts.add("需要用户凭据")
    return if (parts.isEmpty()) "本版暂不支持" else parts.joinToString(" / ")
}
