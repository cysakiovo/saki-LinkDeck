// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.io.File

/** 更新相关通知：下载进度（前台服务必需）与完成 / 新版本提醒（受设置里的通知开关控制）。 */
object UpdateNotifier {
    const val CHANNEL_ID = "update_download"
    const val PROGRESS_NOTIFICATION_ID = 4101
    const val RESULT_NOTIFICATION_ID = 4102
    const val NEW_VERSION_NOTIFICATION_ID = 4103

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(com.saki.linkdeck.feature.me.R.string.me_update_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
    }

    private fun launchIntent(context: Context): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun progress(context: Context, title: String, percent: Int, indeterminate: Boolean): Notification {
        ensureChannel(context)
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(context.getString(com.saki.linkdeck.feature.me.R.string.me_update_downloading))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent.coerceIn(0, 100), indeterminate)
            .apply { launchIntent(context)?.let { setContentIntent(it) } }
            .build()
    }

    fun notifyProgress(context: Context, title: String, percent: Int, indeterminate: Boolean) {
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(PROGRESS_NOTIFICATION_ID, progress(context, title, percent, indeterminate))
        }
    }

    fun notifyCompleted(context: Context, file: File, enabled: Boolean) {
        if (!enabled) return
        runCatching {
            ensureChannel(context)
            val intent = UpdateInstaller.installIntent(context, file)
            val pending = PendingIntent.getActivity(
                context,
                1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(context.getString(com.saki.linkdeck.feature.me.R.string.me_update_ready))
                .setContentText(context.getString(com.saki.linkdeck.feature.me.R.string.me_update_install))
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
            NotificationManagerCompat.from(context).notify(RESULT_NOTIFICATION_ID, notification)
        }
    }

    fun notifyFailed(context: Context, message: String, enabled: Boolean) {
        if (!enabled) return
        runCatching {
            ensureChannel(context)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(context.getString(com.saki.linkdeck.feature.me.R.string.me_update_failed))
                .setContentText(message)
                .setAutoCancel(true)
                .apply { launchIntent(context)?.let { setContentIntent(it) } }
                .build()
            NotificationManagerCompat.from(context).notify(RESULT_NOTIFICATION_ID, notification)
        }
    }

    fun notifyNewVersion(context: Context, tag: String, enabled: Boolean) {
        if (!enabled) return
        runCatching {
            ensureChannel(context)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(context.getString(com.saki.linkdeck.feature.me.R.string.me_update_available))
                .setContentText(tag)
                .setAutoCancel(true)
                .apply { launchIntent(context)?.let { setContentIntent(it) } }
                .build()
            NotificationManagerCompat.from(context).notify(NEW_VERSION_NOTIFICATION_ID, notification)
        }
    }

    fun cancelAll(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(PROGRESS_NOTIFICATION_ID) }
    }

    @Suppress("unused")
    private fun unusedIntent(): Intent = Intent()
}
