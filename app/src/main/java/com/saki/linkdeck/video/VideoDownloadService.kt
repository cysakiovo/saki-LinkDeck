// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频下载前台服务）
package com.saki.linkdeck.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.saki.linkdeck.R
import com.saki.linkdeck.core.common.video.VideoDownloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** 长任务期间的前台服务：进度通知跟随队列状态，没有活动任务时自行停止。 */
class VideoDownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observing = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        if (manager?.getNotificationChannel(CHANNEL_ID) == null) {
            manager?.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.video_notification_channel),
                    NotificationManager.IMPORTANCE_LOW,
                )
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NOTIFICATION_ID,
            buildNotification(VideoDownloadManager.tasks.value),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (!observing) {
            observing = true
            scope.launch {
                VideoDownloadManager.tasks.collect { tasks ->
                    if (tasks.none { it.state in ACTIVE_STATES }) {
                        stopSelf()
                    } else {
                        getSystemService(NotificationManager::class.java)
                            ?.notify(NOTIFICATION_ID, buildNotification(tasks))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        observing = false
        super.onDestroy()
    }

    private fun buildNotification(tasks: List<VideoDownloadManager.Task>): Notification {
        val active = tasks.filter { it.state in ACTIVE_STATES }
        val running = active.firstOrNull { it.state == VideoDownloadManager.TaskState.Downloading }
        val title = running?.title?.takeIf { it.isNotBlank() } ?: getString(R.string.video_notification_title)
        val fraction = running?.progress?.fraction
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(getString(R.string.video_notification_text, active.size))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (fraction != null) {
            builder.setProgress(100, (fraction * 100).toInt(), false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private companion object {
        const val CHANNEL_ID = "linkdeck_video_download"
        const val NOTIFICATION_ID = 4101
        val ACTIVE_STATES = setOf(
            VideoDownloadManager.TaskState.Queued,
            VideoDownloadManager.TaskState.Downloading,
            VideoDownloadManager.TaskState.Merging,
            VideoDownloadManager.TaskState.Paused,
        )
    }
}
