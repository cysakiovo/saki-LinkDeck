// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.content.Context
import com.saki.linkdeck.enhance.EnhanceNative

/** 增强并发与精度设置（线程数、FP16），落 SharedPreferences，任务开始时应用到原生层。 */
object EnhanceSettings {
    private const val PREFS = "enhance_settings"
    private const val KEY_THREADS = "threads"
    private const val KEY_FP16 = "fp16"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun threadsChoice(context: Context): Int =
        prefs(context).getInt(KEY_THREADS, EnhanceTuning.THREADS_AUTO)

    fun setThreadsChoice(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_THREADS, value).apply()
    }

    fun fp16Requested(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FP16, EnhanceTuning.FP16_DEFAULT)

    fun setFp16Requested(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_FP16, value).apply()
    }

    /** 把设置应用到原生层；原生库不可用时静默跳过。线程数 <= 0 表示自动（按物理大核数规划）。 */
    fun applyToNative(context: Context) {
        if (!EnhanceNative.available()) return
        val cores = EnhanceNative.detectedCoresSafe()
        val threads = EnhanceTuning.normalizeThreadChoice(threadsChoice(context), cores)
        EnhanceNative.setThreadsSafe(threads)
        EnhanceNative.setFp16Safe(fp16Requested(context) && EnhanceNative.fp16SupportedSafe())
    }
}
