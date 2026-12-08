// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.app.ActivityManager
import android.content.Context

/**
 * 增强任务的内存预算。
 *
 * 旧实现是固定 384 MB 的推算值；这里改为在任务开始时读取设备实测可用内存：
 * 预算 = clamp(availMem * 35%, 96 MB, 384 MB)。
 * 每像素系数仍是推算值，尚未在真机实测（见 docs/OPEN_QUESTIONS.md）。
 */
internal object EnhanceBudget {
    const val MIN_BYTES: Long = 96L * 1024L * 1024L
    const val MAX_BYTES: Long = 384L * 1024L * 1024L
    const val RATIO: Double = 0.35

    fun current(context: Context): Long {
        val am = context.getSystemService(ActivityManager::class.java) ?: return MAX_BYTES
        return try {
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val avail = if (info.availMem > 0L) info.availMem else MAX_BYTES
            (avail * RATIO).toLong().coerceIn(MIN_BYTES, MAX_BYTES)
        } catch (t: Throwable) {
            MAX_BYTES
        }
    }

    fun describe(bytes: Long): String = (bytes / (1024L * 1024L)).toString() + " MB"
}
