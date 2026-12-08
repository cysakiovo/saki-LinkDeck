// Modified by saki-LinkDeck, 2026-12-08: M3 通知栏动作接收器（ADR-003 §3.7）
package com.saki.linkdeck.feature.files.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 通知栏动作（暂停 / 继续 / 取消）。在库 manifest 中以 exported=false 声明。
 * Intent 只带 taskId，不带任何 URL 或票据。
 */
class DownloadActionReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val action = intent.action ?: return
        val appContext = context.applicationContext
        val pending = goAsync()
        scope.launch {
            try {
                when (action) {
                    ACTION_PAUSE -> TaskActions.pause(appContext, taskId)
                    ACTION_RESUME -> TaskActions.resume(appContext, taskId)
                    ACTION_CANCEL -> TaskActions.cancel(appContext, taskId)
                    else -> Unit
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "task_id"
        const val ACTION_PAUSE = "com.saki.linkdeck.feature.files.action.PAUSE"
        const val ACTION_RESUME = "com.saki.linkdeck.feature.files.action.RESUME"
        const val ACTION_CANCEL = "com.saki.linkdeck.feature.files.action.CANCEL"
    }
}
