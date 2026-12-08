// Modified by saki-LinkDeck, 2026-12-08: M3 任务动作（ADR-003 §3.7）
package com.saki.linkdeck.feature.files.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import com.saki.linkdeck.feature.files.data.FilesRepository
import com.saki.linkdeck.feature.files.data.TaskState
import com.saki.linkdeck.feature.files.download.DownloadController
import java.io.File

/**
 * 任务级用户动作：暂停 / 继续 / 取消 / 重试 / 删除。
 *
 * UI 与通知栏动作共用同一套实现，保证状态机一致。
 * 动作只改控制位 + 落任务 JSON + 调度 Work，不直接操作进行中的分片写入。
 */
object TaskActions {

    suspend fun pause(context: Context, taskId: String) {
        val store = FilesRepository.store(context)
        val task = store.load(taskId) ?: return
        if (task.isFinished) return
        val control = DownloadController.get(taskId)
        if (control != null) {
            control.paused = true
            return
        }
        DownloadWorkScheduler.cancel(context, taskId)
        store.save(task.copy(state = TaskState.PAUSED, updatedAt = System.currentTimeMillis()))
    }

    suspend fun resume(context: Context, taskId: String) {
        val store = FilesRepository.store(context)
        val task = store.load(taskId) ?: return
        if (task.isFinished) return
        val control = DownloadController.get(taskId)
        if (control != null) {
            // 让仍在运行的 Worker 尽快收尾落 PAUSED；新 Work 以 REPLACE 入队，
            // 若旧 Worker 尚未释放控制位，tryBegin 失败会走 retry 稍后接管。
            control.paused = true
        }
        store.save(
            task.copy(
                state = TaskState.QUEUED,
                errorCode = null,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        DownloadWorkScheduler.enqueue(
            context,
            taskId,
            foreground = true,
            policy = ExistingWorkPolicy.REPLACE,
        )
    }

    suspend fun cancel(context: Context, taskId: String) {
        val store = FilesRepository.store(context)
        val task = store.load(taskId) ?: return
        if (task.isFinished) return
        val control = DownloadController.get(taskId)
        if (control != null) {
            control.canceled = true
            control.paused = true
            return
        }
        DownloadWorkScheduler.cancel(context, taskId)
        FilesRepository.gateway(context).deletePart(task.partPath)
        store.save(task.copy(state = TaskState.CANCELED, updatedAt = System.currentTimeMillis()))
    }

    suspend fun retry(context: Context, taskId: String) {
        val store = FilesRepository.store(context)
        val task = store.load(taskId) ?: return
        if (task.state != TaskState.FAILED && task.state != TaskState.CANCELED) return
        val partExists = task.partPath.isNotBlank() && File(task.partPath).isFile
        val segments = if (partExists) task.segments else emptyList()
        store.save(
            task.copy(
                state = TaskState.QUEUED,
                errorCode = null,
                errorMessage = null,
                segments = segments,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        DownloadWorkScheduler.enqueue(
            context,
            taskId,
            foreground = true,
            policy = ExistingWorkPolicy.REPLACE,
        )
    }

    suspend fun delete(context: Context, taskId: String) {
        val store = FilesRepository.store(context)
        val task = store.load(taskId) ?: return
        val gateway = FilesRepository.gateway(context)
        val control = DownloadController.get(taskId)
        if (control != null) {
            control.canceled = true
            control.paused = true
            DeleteTombstones.mark(taskId)
        }
        DownloadWorkScheduler.cancel(context, taskId)
        gateway.deletePart(task.partPath)
        val finalUri = task.finalUri
        if (finalUri != null) gateway.deletePublished(finalUri)
        store.delete(taskId)
    }
}
