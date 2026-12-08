// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.settings

/**
 * 增强参数（线程数 / FP16 / 后端）只在 :native:enhance 存在时可用。
 * 当前仓库没有该模块，用反射探测类是否在，避免直接引用不存在的符号。
 */
object EnhanceAvailability {
    const val ENGINE_CLASS = "com.saki.linkdeck.enhance.EnhanceEngine"

    val THREAD_OPTIONS: List<Int> = (1..16).toList()
    val BACKEND_OPTIONS: List<String> = listOf("auto", "cpu", "gpu", "npu")

    fun isAvailable(): Boolean = runCatching { Class.forName(ENGINE_CLASS) }.isSuccess
}
