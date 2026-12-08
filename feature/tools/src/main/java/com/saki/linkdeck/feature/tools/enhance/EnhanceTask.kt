// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 服务与界面之间的进度桥（同进程单例）。应用内进度页读 state，服务写 state。
 */
object EnhanceTask {

    enum class Mode { IDLE, VIDEO, IMAGE }

    data class State(
        val mode: Mode = Mode.IDLE,
        val running: Boolean = false,
        val progress: Float = 0f,
        val stage: String = "",
        val message: String? = null,
        val outputPath: String? = null,
        val outputUri: String? = null,
        val previewPath: String? = null,
        val error: String? = null,
        val degraded: Boolean = false,
        val startedAtMs: Long = 0L
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    val isRunning: Boolean get() = _state.value.running

    internal fun begin(mode: Mode, stage: String) {
        _state.value = State(
            mode = mode,
            running = true,
            progress = 0f,
            stage = stage,
            startedAtMs = System.currentTimeMillis()
        )
    }

    internal fun progress(fraction: Float, stage: String? = null) {
        val cur = _state.value
        _state.value = cur.copy(progress = fraction.coerceIn(0f, 1f), stage = stage ?: cur.stage)
    }

    internal fun message(text: String) {
        _state.value = _state.value.copy(message = text)
    }

    internal fun degraded() {
        _state.value = _state.value.copy(
            degraded = true,
            message = "后台时限已到，已降级为普通后台任务继续执行"
        )
    }

    internal fun finish(outputPath: String?, outputUri: String?, previewPath: String?) {
        _state.value = _state.value.copy(
            running = false,
            progress = 1f,
            stage = "已完成",
            outputPath = outputPath,
            outputUri = outputUri,
            previewPath = previewPath
        )
    }

    internal fun fail(message: String) {
        _state.value = _state.value.copy(running = false, stage = "失败", error = message)
    }

    internal fun cancel() {
        _state.value = _state.value.copy(running = false, stage = "已取消")
    }

    internal fun idle() {
        _state.value = State()
    }
}
