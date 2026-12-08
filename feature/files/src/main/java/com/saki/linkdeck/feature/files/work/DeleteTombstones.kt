// Modified by saki-LinkDeck, 2026-12-08: M3 删除墓碑
package com.saki.linkdeck.feature.files.work

import java.util.concurrent.ConcurrentHashMap

/**
 * 用户在 Worker 运行期间删除任务时打墓碑；Worker 收尾时消费墓碑，
 * 清理可能已被引擎重新写回的 .part / MediaStore 条目 / 任务 JSON。
 */
object DeleteTombstones {

    private val marks = ConcurrentHashMap<String, Boolean>()

    fun mark(taskId: String) {
        marks[taskId] = true
    }

    fun consume(taskId: String): Boolean = marks.remove(taskId) != null
}
