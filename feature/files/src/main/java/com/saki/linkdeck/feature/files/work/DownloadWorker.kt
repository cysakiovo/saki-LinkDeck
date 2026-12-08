// Modified by saki-LinkDeck, 2026-12-08: M3 下载 Worker（ADR-003 §3.7）
package com.saki.linkdeck.feature.files.work

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.saki.linkdeck.feature.files.data.FilesRepository
import com.saki.linkdeck.feature.files.data.TaskState
import com.saki.linkdeck.feature.files.data.TaskStore
import com.saki.linkdeck.feature.files.download.DownloadController
import com.saki.linkdeck.feature.files.download.DownloadEngine
import com.saki.linkdeck.feature.files.download.DownloadListener
import com.saki.linkdeck.feature.files.provider.ProviderRegistry
import com.saki.linkdeck.feature.files.provider.net.ProviderHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 下载 Worker：WorkManager + dataSync 前台服务 + 通知栏。
 *
 * 不做悬浮窗。POST_NOTIFICATIONS 未授权时 notify 为空操作，下载照常进行（应用内仍可见进度）。
 */
class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(DownloadWorkScheduler.KEY_TASK_ID) ?: return Result.failure()
        val foreground = inputData.getBoolean(DownloadWorkScheduler.KEY_FOREGROUND, true)

        val store = FilesRepository.store(applicationContext)
        val task = store.load(taskId) ?: return Result.failure()
        if (task.isFinished) return Result.success()
        if (!DownloadController.tryBegin(taskId)) return Result.retry()

        val control = DownloadController.obtain(taskId)
        control.paused = false
        control.canceled = false
        control.degraded = false

        val notifications = DownloadNotificationController(applicationContext)
        notifications.ensureChannel()
        val budget = ForegroundBudget(foreground)
        val title = task.finalName ?: task.nodeName
        var lastNotifyAt = 0L
        var lastBytes = task.downloadedBytes
        var lastTotal = task.totalSize

        val listener = DownloadListener(
            onProgress = { id, downloaded, total, speed ->
                lastBytes = downloaded
                lastTotal = total
                val now = System.currentTimeMillis()
                if (now - lastNotifyAt >= NOTIFY_INTERVAL_MS) {
                    lastNotifyAt = now
                    notifications.show(
                        id,
                        title,
                        downloaded,
                        total,
                        speed,
                        TaskState.RUNNING,
                        control.degraded,
                    )
                }
            },
            onStateChanged = { id, state ->
                lastNotifyAt = System.currentTimeMillis()
                if (state == TaskState.CANCELED) {
                    notifications.cancel(id)
                } else {
                    notifications.show(id, title, lastBytes, lastTotal, 0L, state, control.degraded)
                }
            },
        )

        try {
            if (foreground) {
                setForeground(
                    ForegroundInfo(
                        notifications.notificationId(taskId),
                        notifications.build(
                            taskId,
                            title,
                            lastBytes,
                            lastTotal,
                            0L,
                            TaskState.RUNNING,
                            false,
                        ),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    ),
                )
            }

            val engine = DownloadEngine(
                ProviderRegistry.default(),
                store,
                FilesRepository.gateway(applicationContext),
                ProviderHttp.create(),
            )

            coroutineScope {
                val watchdog = launch {
                    while (isActive) {
                        delay(WATCHDOG_INTERVAL_MS)
                        if (budget.exhausted()) {
                            control.degraded = true
                            control.paused = true
                            break
                        }
                    }
                }
                try {
                    engine.run(taskId, control, listener)
                } finally {
                    watchdog.cancel()
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { markInterrupted(store, taskId) }
            throw e
        } finally {
            DownloadController.end(taskId)
            withContext(NonCancellable) { reapIfDeleted(applicationContext, taskId) }
        }

        if (control.degraded && !control.canceled) {
            // dataSync 前台预算耗尽：降级为普通后台 Work 续传，进度已在 .part 与任务 JSON 中。
            DownloadWorkScheduler.enqueue(applicationContext, taskId, foreground = false)
        }
        return if (isStopped) Result.retry() else Result.success()
    }

    private suspend fun markInterrupted(store: TaskStore, taskId: String) {
        val current = store.load(taskId) ?: return
        if (current.state == TaskState.RUNNING) {
            store.save(current.copy(state = TaskState.PAUSED, updatedAt = System.currentTimeMillis()))
        }
    }

    private suspend fun reapIfDeleted(context: Context, taskId: String) {
        if (!DeleteTombstones.consume(taskId)) return
        val store = FilesRepository.store(context)
        val gateway = FilesRepository.gateway(context)
        val current = store.load(taskId)
        if (current != null) {
            gateway.deletePart(current.partPath)
            val finalUri = current.finalUri
            if (finalUri != null) gateway.deletePublished(finalUri)
        }
        store.delete(taskId)
    }

    private companion object {
        const val NOTIFY_INTERVAL_MS = 1_000L
        const val WATCHDOG_INTERVAL_MS = 30_000L
    }
}
