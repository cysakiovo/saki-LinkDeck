// Modified by saki-LinkDeck, 2026-12-08: 新增直播播放器辅助
package com.saki.linkdeck.feature.live.player

import androidx.media3.common.MediaItem
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.saki.linkdeck.feature.live.net.LiveHttp
import com.saki.linkdeck.feature.live.platform.LiveProtocol
import com.saki.linkdeck.feature.live.platform.PlayUrl
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** 断流原因分类：网络断开 / 地址过期 / 主播下播。 */
enum class PlaybackFailure { NETWORK, EXPIRED, ENDED, UNKNOWN }

/**
 * HLS 低延迟播放参数（纯数据，不碰 android.net.Uri，便于纯 JVM 单测）。
 * mediaItem() 用它构造 MediaItem.LiveConfiguration。
 */
data class LiveTuning(
    val targetOffsetMs: Long,
    val minOffsetMs: Long,
    val maxOffsetMs: Long,
    val minPlaybackSpeed: Float,
    val maxPlaybackSpeed: Float,
)

object LivePlayerSupport {

    private const val EXPIRE_MARGIN_MS = 60_000L

    /** HLS 直播的低延迟参数；FLV 不设 LiveConfiguration。 */
    val HLS_TUNING = LiveTuning(
        targetOffsetMs = 3_000,
        minOffsetMs = 1_500,
        maxOffsetMs = 6_000,
        minPlaybackSpeed = 1.0f,
        maxPlaybackSpeed = 1.1f,
    )

    fun tuning(protocol: LiveProtocol): LiveTuning? =
        if (protocol == LiveProtocol.HLS) HLS_TUNING else null

    fun dataSourceFactory(): DataSource.Factory = DefaultHttpDataSource.Factory()
        .setUserAgent(LiveHttp.USER_AGENT_WEB)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)

    fun mediaItem(url: PlayUrl): MediaItem {
        val builder = MediaItem.Builder().setUri(url.url)
        tuning(url.protocol)?.let { t ->
            builder.setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(t.targetOffsetMs)
                    .setMinOffsetMs(t.minOffsetMs)
                    .setMaxOffsetMs(t.maxOffsetMs)
                    .setMinPlaybackSpeed(t.minPlaybackSpeed)
                    .setMaxPlaybackSpeed(t.maxPlaybackSpeed)
                    .build(),
            )
        }
        return builder.build()
    }

    /** HLS 走 HlsMediaSource；FLV 走内置 Progressive（FlvExtractor）。 */
    fun mediaSource(factory: DataSource.Factory, url: PlayUrl): MediaSource = when (url.protocol) {
        LiveProtocol.HLS -> HlsMediaSource.Factory(factory).createMediaSource(mediaItem(url))
        LiveProtocol.FLV -> ProgressiveMediaSource.Factory(factory).createMediaSource(mediaItem(url))
    }

    /** 距离过期不足一分钟即视为过期，用于预刷新。 */
    fun isExpired(url: PlayUrl, nowMs: Long): Boolean {
        val expires = url.expiresAtEpochMs ?: return false
        return nowMs + EXPIRE_MARGIN_MS >= expires
    }

    /** 不输出异常 message（可能含带签名的地址），只按类型分类。 */
    fun classify(throwable: Throwable?): PlaybackFailure {
        if (throwable == null) return PlaybackFailure.UNKNOWN
        val chain = generateSequence(throwable) { it.cause }.toList()
        for (item in chain) {
            if (item is HttpDataSource.InvalidResponseCodeException) {
                val code = item.responseCode
                return if (code == 401 || code == 403 || code == 404 || code == 410) {
                    PlaybackFailure.EXPIRED
                } else {
                    PlaybackFailure.NETWORK
                }
            }
        }
        for (item in chain) {
            if (item is UnknownHostException || item is ConnectException || item is SocketTimeoutException) {
                return PlaybackFailure.NETWORK
            }
            if (item is IOException) return PlaybackFailure.NETWORK
        }
        return PlaybackFailure.UNKNOWN
    }

    fun message(failure: PlaybackFailure): String = when (failure) {
        PlaybackFailure.NETWORK -> "网络中断，正在重试"
        PlaybackFailure.EXPIRED -> "播放地址已过期，正在重新获取"
        PlaybackFailure.ENDED -> "直播已结束"
        PlaybackFailure.UNKNOWN -> "播放出错，可手动重试或切换线路"
    }
}
