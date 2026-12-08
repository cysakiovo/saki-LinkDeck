// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.update

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.saki.linkdeck.data.settings.MePreferenceStore
import com.saki.linkdeck.data.update.FileDigest
import com.saki.linkdeck.data.update.UrlConnectionTextFetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * 更新包下载前台服务（dataSync 类型）。
 *
 * - 下载进度走通知栏，不做悬浮窗；
 * - 支持 Range 断点续传（.part）与 sha256 校验；
 * - targetSdk 37：实现 onTimeout，超时后撤掉前台状态降级为后台服务继续下载，
 *   若被系统回收，下次可从 .part 续传。
 */
class UpdateService : Service() {
    companion object {
        const val ACTION_START = "com.saki.linkdeck.me.update.action.START"
        const val ACTION_CANCEL = "com.saki.linkdeck.me.update.action.CANCEL"
        private const val EXTRA_TAG = "tag"
        private const val EXTRA_NAME = "name"
        private const val EXTRA_URL = "url"
        private const val EXTRA_SHA_URL = "sha_url"
        private const val PROGRESS_NOTIFY_INTERVAL_MS = 500L

        fun start(context: Context, tag: String, name: String, url: String, shaUrl: String?) {
            val intent = Intent(context, UpdateService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TAG, tag)
                putExtra(EXTRA_NAME, name)
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_SHA_URL, shaUrl)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, UpdateService::class.java).apply { action = ACTION_CANCEL }
            runCatching { context.startService(intent) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            job?.cancel()
            job = null
            UpdateController.update { it.copy(phase = UpdatePhase.Idle, downloadedBytes = 0L, totalBytes = 0L, file = null) }
            stopSelf()
            return START_NOT_STICKY
        }
        val url = intent?.getStringExtra(EXTRA_URL)
        val name = intent?.getStringExtra(EXTRA_NAME)
        if (url == null || name == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val tag = intent.getStringExtra(EXTRA_TAG).orEmpty()
        val shaUrl = intent.getStringExtra(EXTRA_SHA_URL)
        ServiceCompat.startForeground(
            this,
            UpdateNotifier.PROGRESS_NOTIFICATION_ID,
            UpdateNotifier.progress(this, name, 0, true),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        job?.cancel()
        job = scope.launch { runDownload(tag, name, url, shaUrl) }
        return START_NOT_STICKY
    }

    private suspend fun runDownload(tag: String, name: String, url: String, shaUrl: String?) {
        val downloader = UpdateDownloader(File(cacheDir, UpdateDownloader.DIR_NAME))
        try {
            val expected = shaUrl?.let { sha ->
                runCatching { UrlConnectionTextFetcher.get(sha).body }.getOrNull()?.let { FileDigest.extractDigest(it) }
            }
            var lastNotify = 0L
            val file = downloader.download(url, name, expected) { progress ->
                UpdateController.update {
                    it.copy(phase = UpdatePhase.Downloading, downloadedBytes = progress.downloaded, totalBytes = progress.total)
                }
                val now = System.currentTimeMillis()
                if (now - lastNotify >= PROGRESS_NOTIFY_INTERVAL_MS) {
                    lastNotify = now
                    UpdateNotifier.notifyProgress(
                        this,
                        name,
                        (progress.fraction * 100f).toInt(),
                        progress.total <= 0L,
                    )
                }
            }
            UpdateController.update {
                it.copy(phase = UpdatePhase.ReadyToInstall, file = file, downloadedBytes = file.length(), totalBytes = file.length())
            }
            UpdateNotifier.notifyCompleted(this, file, MePreferenceStore.notificationEnabled())
        } catch (e: CancellationException) {
            UpdateController.update { it.copy(phase = UpdatePhase.Idle, downloadedBytes = 0L, totalBytes = 0L) }
            throw e
        } catch (e: Exception) {
            val message = e.message ?: e::class.java.simpleName
            UpdateController.update { it.copy(phase = UpdatePhase.Failed, error = message) }
            UpdateNotifier.notifyFailed(this, message, MePreferenceStore.notificationEnabled())
        } finally {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // 前台服务超时：撤掉前台状态，下载在后台继续；被回收后可从 .part 续传。
        UpdateController.update { it.copy(degraded = true) }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        job?.cancel()
        job = null
        scope.cancel()
        super.onDestroy()
    }
}
