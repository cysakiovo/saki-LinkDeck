// Modified by saki-LinkDeck, 2026-12-08: 新增弹幕本地设置
package com.saki.linkdeck.feature.live.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveDanmakuPrefs(
    val enabled: Boolean = true,
    val opacity: Float = 0.85f,
    val maxOnScreen: Int = 30,
)

/** 弹幕开关 / 不透明度 / 同时在屏上限：存在 :feature:live 自己的 SharedPreferences，不动 :core:data。 */
object LiveDanmakuSettings {

    private const val PREFS_NAME = "live_danmaku_settings"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_OPACITY = "opacity"
    private const val KEY_MAX = "max_on_screen"

    private var prefs: SharedPreferences? = null

    private val state = MutableStateFlow(LiveDanmakuPrefs())

    val flow: StateFlow<LiveDanmakuPrefs> = state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = store
        state.value = LiveDanmakuPrefs(
            enabled = store.getBoolean(KEY_ENABLED, true),
            opacity = store.getFloat(KEY_OPACITY, 0.85f).coerceIn(0.1f, 1f),
            maxOnScreen = store.getInt(KEY_MAX, 30).coerceIn(5, 100),
        )
    }

    fun update(transform: (LiveDanmakuPrefs) -> LiveDanmakuPrefs) {
        val next = transform(state.value)
        state.value = next
        prefs?.edit()
            ?.putBoolean(KEY_ENABLED, next.enabled)
            ?.putFloat(KEY_OPACITY, next.opacity)
            ?.putInt(KEY_MAX, next.maxOnScreen)
            ?.apply()
    }
}
