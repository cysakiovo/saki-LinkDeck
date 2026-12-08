// Modified by saki-LinkDeck, 2026-12-08: M3 下载控制与进度回调（ADR-003 §3.7）
package com.saki.linkdeck.feature.files.download

import com.saki.linkdeck.feature.files.data.TaskState
import java.util.concurrent.ConcurrentHashMap

/** 单个任务的协作式控制标志；分片循环在每个 64 KiB 块之间检查。 */
class DownloadControl {
    @Volatile
    var paused: Boolean = false

    @Volatile
    var canceled: Boolean = false

    /** 前台预算耗尽导致的降级暂停（区别于用户暂停）。 */
    @Volatile
    var degraded: Boolean = false
}

/** 进程内控制表：UI、通知动作与 Worker 共享。 */
object DownloadController {

    private val controls = ConcurrentHashMap<String, DownloadControl>()
    private val active = ConcurrentHashMap.newKeySet<String>()

    fun obtain(taskId: String): DownloadControl = controls.computeIfAbsent(taskId) { DownloadControl() }

    fun get(taskId: String): DownloadControl? = controls[taskId]

    /** 同一任务同时只允许一个 Worker 真正执行。 */
    fun tryBegin(taskId: String): Boolean = active.add(taskId)

    fun end(taskId: String) {
        active.remove(taskId)
    }

    fun reset(taskId: String) {
        controls.remove(taskId)
    }
}

/** 引擎回调：进度与状态变化。Worker 用它刷新通知，UI 用它刷新列表。 */
class DownloadListener(
    val onProgress: (taskId: String, downloaded: Long, total: Long, speedBytesPerSec: Long) -> Unit =
        { _, _, _, _ -> },
    val onStateChanged: (taskId: String, state: TaskState) -> Unit = { _, _ -> },
)
