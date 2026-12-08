// Modified by saki-LinkDeck, 2026-12-08: M3 下载通知栏（ADR-003 §3.7）
package com.saki.linkdeck.feature.files.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.saki.linkdeck.feature.files.R
import com.saki.linkdeck.feature.files.data.TaskState
import java.util.Locale

/**
 * 下载通知栏控制器。
 *
 * 只用框架 Notification.Builder / NotificationManager（minSdk 31 足够），不引入 androidx.core。
 * 通知文本只含文件名、进度、速度，不含任何 URL、密钥、令牌。
 */
class DownloadNotificationController(private val context: Context) {

    private val manager: NotificationManager =
        context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.files_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        channel.description = context.getString(R.string.files_notification_channel_desc)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }

    fun notificationId(taskId: String): Int = (taskId.hashCode() and 0x7fffffff) or 1

    fun areNotificationsEnabled(): Boolean = manager.areNotificationsEnabled()

    fun build(
        taskId: String,
        title: String,
        downloaded: Long,
        total: Long,
        speedBytesPerSec: Long,
        state: TaskState,
        background: Boolean,
    ): Notification {
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)

        val text: String = when (state) {
            TaskState.PAUSED -> context.getString(R.string.files_notification_paused)
            TaskState.FAILED -> context.getString(R.string.files_notification_failed)
            TaskState.COMPLETED -> context.getString(R.string.files_notification_completed)
            TaskState.CANCELED -> context.getString(R.string.files_state_canceled)
            TaskState.QUEUED, TaskState.RUNNING -> {
                val base = if (background) {
                    context.getString(R.string.files_notification_background)
                } else {
                    context.getString(R.string.files_notification_progress)
                }
                base + " · " + percentText(downloaded, total) + " · " + speedText(speedBytesPerSec)
            }
        }
        builder.setContentText(text)

        when (state) {
            TaskState.QUEUED, TaskState.RUNNING -> {
                builder.setOngoing(true)
                if (total > 0L) {
                    builder.setProgress(1000, ((downloaded * 1000L) / total).toInt(), false)
                } else {
                    builder.setProgress(0, 0, true)
                }
            }
            else -> builder.setOngoing(false).setAutoCancel(true)
        }

        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (launch != null) {
            builder.setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }

        when (state) {
            TaskState.QUEUED, TaskState.RUNNING -> {
                builder.addAction(action(
                    android.R.drawable.ic_media_pause,
                    context.getString(R.string.files_pause),
                    actionIntent(taskId, DownloadActionReceiver.ACTION_PAUSE),
                ))
                builder.addAction(action(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    context.getString(R.string.files_cancel),
                    actionIntent(taskId, DownloadActionReceiver.ACTION_CANCEL),
                ))
            }
            TaskState.PAUSED -> {
                builder.addAction(action(
                    android.R.drawable.ic_media_play,
                    context.getString(R.string.files_resume),
                    actionIntent(taskId, DownloadActionReceiver.ACTION_RESUME),
                ))
                builder.addAction(action(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    context.getString(R.string.files_cancel),
                    actionIntent(taskId, DownloadActionReceiver.ACTION_CANCEL),
                ))
            }
            else -> Unit
        }
        return builder.build()
    }

    fun show(
        taskId: String,
        title: String,
        downloaded: Long,
        total: Long,
        speedBytesPerSec: Long,
        state: TaskState,
        background: Boolean,
    ) {
        manager.notify(
            notificationId(taskId),
            build(taskId, title, downloaded, total, speedBytesPerSec, state, background),
        )
    }

    fun cancel(taskId: String) {
        manager.cancel(notificationId(taskId))
    }

    private fun actionIntent(taskId: String, action: String): PendingIntent {
        val intent = Intent(context, DownloadActionReceiver::class.java)
        intent.action = action
        intent.putExtra(DownloadActionReceiver.EXTRA_TASK_ID, taskId)
        val requestCode = (taskId + action).hashCode() and 0x7fffffff
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun percentText(downloaded: Long, total: Long): String =
        if (total > 0L) ((downloaded * 100L) / total).toString() + "%" else "--%"

    private fun speedText(speed: Long): String {
        if (speed <= 0L) return "0 B/s"
        if (speed >= 1024L * 1024L) {
            return String.format(Locale.US, "%.1f MB/s", speed / (1024.0 * 1024.0))
        }
        return (speed / 1024L).toString() + " KB/s"
    }

    private fun action(icon: Int, title: String, intent: PendingIntent): Notification.Action =
        Notification.Action.Builder(icon, title, intent).build()

    companion object {
        const val CHANNEL_ID = "files-download"
    }
}
