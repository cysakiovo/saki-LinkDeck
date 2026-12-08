// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.saki.linkdeck.feature.tools.save.GallerySaver
import com.saki.linkdeck.feature.tools.save.MediaStoreSaver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * 画质增强后台服务（前台服务 + 通知栏 + 唤醒锁）。
 *
 * 服务自己持有管线：图片走 [ImageUpscaler]，视频走 [EnhancePipelineImpl]。
 * 进度通过 [EnhanceTask] 同步给应用内进度页。到达系统后台时限时降级为普通后台任务续跑。
 */
class EnhanceService : Service() {

    data class Request(
        val mode: EnhanceTask.Mode,
        val input: String,
        val scale: Float = 0f,
        val targetFps: Float = 0f,
        val startMs: Long = 0L,
        val endMs: Long = -1L,
        val previewSeconds: Int = 0
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var pipeline: EnhancePipeline? = null
    private var wake: EnhanceWakeLock? = null
    private var degraded = false
    private var lastPercent = -1

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        wake = EnhanceWakeLock(PowerWakeLockHandle(applicationContext))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            stopSelf()
            return START_NOT_STICKY
        }
        val request = parse(intent)
        if (request == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundSafely(buildNotification("准备中", 0))
        if (job?.isActive == true) {
            return START_NOT_STICKY
        }
        job = scope.launch { runJob(request) }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Android 15 起前台服务跑满系统时限时回调：降级为普通后台任务并继续执行。 */
    override fun onTimeout(startId: Int) {
        degrade("startId=" + startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        degrade("startId=" + startId + ", fgsType=" + fgsType)
    }

    override fun onDestroy() {
        try {
            pipeline?.cancel()
        } catch (ignored: Throwable) {
        }
        if (EnhanceTask.state.value.running) {
            EnhanceTask.cancel()
        }
        try {
            wake?.release()
        } catch (ignored: Throwable) {
        }
        try {
            stopForeground(Service.STOP_FOREGROUND_REMOVE)
        } catch (ignored: Throwable) {
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun degrade(reason: String) {
        Log.w(TAG, "前台服务到达系统时限，降级续跑：" + reason)
        degraded = true
        EnhanceTask.degraded()
        try {
            stopForeground(Service.STOP_FOREGROUND_DETACH)
        } catch (ignored: Throwable) {
        }
        updateNotification("后台时限已到，任务继续执行", lastPercent.coerceAtLeast(0))
    }

    private suspend fun runJob(request: Request) {
        val image = request.mode == EnhanceTask.Mode.IMAGE
        EnhanceTask.begin(request.mode, if (image) "图片超分" else "视频增强")
        try {
            wake?.acquire()
            if (image) {
                runImage(request)
            } else {
                runVideo(request)
            }
        } catch (t: Throwable) {
            if (t is CancellationException) {
                throw t
            }
            Log.w(TAG, "增强任务失败", t)
            val text = t.message ?: t.javaClass.simpleName
            EnhanceTask.fail(text)
            finishNotification("增强失败：" + text)
        } finally {
            try {
                wake?.release()
            } catch (ignored: Throwable) {
            }
            try {
                stopSelf()
            } catch (ignored: Throwable) {
            }
        }
    }

    private suspend fun runImage(request: Request) {
        val context = applicationContext
        val uri = Uri.parse(request.input)
        EnhanceTask.progress(0.02f, "读取图片")
        updateNotification("读取图片", 2)
        val source = ImageUpscaler.decode(context, uri)
        val scale = if (request.scale > 0f) request.scale else 2f
        EnhanceTask.progress(0.08f, "超分中")
        updateNotification("超分中", 8)
        val result = ImageUpscaler.upscale(context, source, scale)
        try {
            source.recycle()
        } catch (ignored: Throwable) {
        }
        EnhanceTask.progress(0.9f, "写入相册")
        updateNotification("写入相册", 90)
        val stamp = System.currentTimeMillis()
        val displayName = EnhanceFiles.safeName("enhance_" + stamp, "jpg")
        val exportFile = EnhanceFiles.uniqueFile(EnhanceFiles.exports(context), displayName)
        ImageUpscaler.writePreview(result.bitmap, exportFile, ImageUpscaler.MAX_OUTPUT_SIDE, 95)
        val preview = File(EnhanceFiles.temp(context), "preview_" + stamp + ".jpg")
        try {
            ImageUpscaler.writePreview(result.bitmap, preview)
        } catch (ignored: Throwable) {
        }
        val saved = MediaStoreSaver.saveImage(context, result.bitmap, displayName, GallerySaver.MIME_JPEG)
        try {
            result.bitmap.recycle()
        } catch (ignored: Throwable) {
        }
        val text = if (saved == null) {
            EnhanceTask.message("未能写入相册，结果保存在应用内导出目录")
            "图片超分完成（未写入相册）"
        } else {
            "图片超分完成，已保存到相册"
        }
        EnhanceTask.finish(exportFile.absolutePath, saved?.toString(), if (preview.isFile) preview.absolutePath else null)
        finishNotification(text)
    }

    private suspend fun runVideo(request: Request) {
        val context = applicationContext
        val input = File(request.input)
        if (!input.isFile) {
            throw IllegalStateException("输入视频不存在")
        }
        val runner = EnhancePipelineImpl(context)
        pipeline = runner
        EnhanceTask.progress(0.01f, "分析视频")
        updateNotification("分析视频", 1)
        runner.probe(input)
        val enhanceJob = EnhanceJob(
            input = input,
            targetFps = request.targetFps,
            upscaleFactor = request.scale,
            startMs = request.startMs,
            endMs = request.endMs,
            previewSeconds = request.previewSeconds
        )
        val out = runner.run(enhanceJob) { fraction ->
            EnhanceTask.progress(fraction)
            try {
                wake?.renew()
            } catch (ignored: Throwable) {
            }
            val percent = (fraction * 100f).toInt()
            if (percent != lastPercent) {
                lastPercent = percent
                updateNotification("处理中 " + percent + "%", percent)
            }
        }
        pipeline = null
        EnhanceTask.finish(out.absolutePath, null, null)
        finishNotification("视频增强完成：" + out.name)
    }

    private fun parse(intent: Intent?): Request? {
        if (intent == null || intent.action != ACTION_START) {
            return null
        }
        val input = intent.getStringExtra(EXTRA_INPUT) ?: return null
        val modeName = intent.getStringExtra(EXTRA_MODE) ?: return null
        val mode = try {
            EnhanceTask.Mode.valueOf(modeName)
        } catch (e: IllegalArgumentException) {
            return null
        }
        if (mode == EnhanceTask.Mode.IDLE) {
            return null
        }
        return Request(
            mode = mode,
            input = input,
            scale = intent.getFloatExtra(EXTRA_SCALE, 0f),
            targetFps = intent.getFloatExtra(EXTRA_TARGET_FPS, 0f),
            startMs = intent.getLongExtra(EXTRA_START_MS, 0L),
            endMs = intent.getLongExtra(EXTRA_END_MS, -1L),
            previewSeconds = intent.getIntExtra(EXTRA_PREVIEW_SECONDS, 0)
        )
    }

    private fun startForegroundSafely(notification: Notification) {
        try {
            val type = foregroundServiceTypeFor(Build.VERSION.SDK_INT)
            if (type == null) {
                startForeground(NOTIF_ID, notification)
            } else {
                val fgsType = if (type == ForegroundTypes.MEDIA_PROCESSING) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                }
                startForeground(NOTIF_ID, notification, fgsType)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground 失败，降级为普通后台任务：" + (t.message ?: t.javaClass.simpleName))
            degraded = true
            EnhanceTask.degraded()
            postNotification(NOTIF_ID, notification)
        }
    }

    private fun updateNotification(text: String, percent: Int) {
        postNotification(NOTIF_ID, buildNotification(text, percent))
    }

    private fun postNotification(id: Int, notification: Notification) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(id, notification)
        } catch (ignored: Throwable) {
        }
    }

    private fun finishNotification(text: String) {
        try {
            stopForeground(Service.STOP_FOREGROUND_REMOVE)
        } catch (ignored: Throwable) {
        }
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("画质增强")
            .setContentText(text)
            .setAutoCancel(true)
        val open = packageManager.getLaunchIntentForPackage(packageName)
        if (open != null) {
            builder.setContentIntent(
                PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )
        }
        postNotification(RESULT_NOTIF_ID, builder.build())
    }

    private fun buildNotification(text: String, percent: Int): Notification {
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, EnhanceService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("画质增强")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent.coerceIn(0, 100), false)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    "取消",
                    cancelIntent
                ).build()
            )
        val open = packageManager.getLaunchIntentForPackage(packageName)
        if (open != null) {
            builder.setContentIntent(
                PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )
        }
        return builder.build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(CHANNEL_ID, "画质增强", NotificationManager.IMPORTANCE_LOW)
            channel.description = "补帧与超分任务进度"
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "EnhanceService"
        const val CHANNEL_ID = "enhance_progress"
        private const val NOTIF_ID = 4201
        private const val RESULT_NOTIF_ID = 4202
        const val ACTION_START = "com.saki.linkdeck.feature.tools.enhance.START"
        const val ACTION_CANCEL = "com.saki.linkdeck.feature.tools.enhance.CANCEL"
        const val EXTRA_MODE = "mode"
        const val EXTRA_INPUT = "input"
        const val EXTRA_SCALE = "scale"
        const val EXTRA_TARGET_FPS = "targetFps"
        const val EXTRA_START_MS = "startMs"
        const val EXTRA_END_MS = "endMs"
        const val EXTRA_PREVIEW_SECONDS = "previewSeconds"

        fun start(context: Context, request: Request) {
            val intent = Intent(context, EnhanceService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, request.mode.name)
                putExtra(EXTRA_INPUT, request.input)
                putExtra(EXTRA_SCALE, request.scale)
                putExtra(EXTRA_TARGET_FPS, request.targetFps)
                putExtra(EXTRA_START_MS, request.startMs)
                putExtra(EXTRA_END_MS, request.endMs)
                putExtra(EXTRA_PREVIEW_SECONDS, request.previewSeconds)
            }
            context.startForegroundService(intent)
        }

        fun cancel(context: Context) {
            try {
                context.stopService(Intent(context, EnhanceService::class.java))
            } catch (ignored: Throwable) {
            }
        }
    }
}

private class PowerWakeLockHandle(context: Context) : WakeLockHandle {

    private val lock: PowerManager.WakeLock = try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LinkDeck:Enhance").apply {
            setReferenceCounted(false)
        }
    } catch (t: Throwable) {
        throw IllegalStateException("无法获取唤醒锁：" + (t.message ?: t.javaClass.simpleName), t)
    }

    override fun acquire(timeoutMs: Long) {
        try {
            lock.acquire(timeoutMs)
        } catch (ignored: Throwable) {
        }
    }

    override fun release() {
        try {
            if (lock.isHeld) {
                lock.release()
            }
        } catch (ignored: Throwable) {
        }
    }
}
