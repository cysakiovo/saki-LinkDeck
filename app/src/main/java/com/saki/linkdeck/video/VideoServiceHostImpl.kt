// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频下载服务宿主）
package com.saki.linkdeck.video

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.saki.linkdeck.core.common.video.VideoServiceHost

class VideoServiceHostImpl(private val appContext: Context) : VideoServiceHost {

    override fun start() {
        runCatching {
            ContextCompat.startForegroundService(appContext, Intent(appContext, VideoDownloadService::class.java))
        }
    }

    override fun stop() {
        runCatching { appContext.stopService(Intent(appContext, VideoDownloadService::class.java)) }
    }
}
