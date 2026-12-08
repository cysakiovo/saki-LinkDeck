// Modified by saki-LinkDeck, 2026-12-08: M3 下载调度（ADR-003 §3.7）
package com.saki.linkdeck.feature.files.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * 每个下载任务对应一个唯一 Work（ExistingWorkPolicy.KEEP），避免重复入队。
 *
 * 前台 Work 名为 "files-download:<taskId>"；dataSync 前台预算耗尽后的后台续传 Work 名为
 * "files-download:<taskId>:bg"，两者互不覆盖。
 */
object DownloadWorkScheduler {

    const val KEY_TASK_ID = "task_id"
    const val KEY_FOREGROUND = "foreground"
    private const val NAME_PREFIX = "files-download:"

    fun enqueue(
        context: Context,
        taskId: String,
        foreground: Boolean = true,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP,
    ) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(KEY_TASK_ID to taskId, KEY_FOREGROUND to foreground))
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .addTag(tag(taskId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10L, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(name(taskId, foreground), policy, request)
    }

    fun cancel(context: Context, taskId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(tag(taskId))
    }

    fun name(taskId: String, foreground: Boolean): String =
        NAME_PREFIX + taskId + if (foreground) "" else ":bg"

    fun tag(taskId: String): String = NAME_PREFIX + taskId
}
