// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.settings

/**
 * 增强参数（线程数 / FP16 / 后端）只在 :native:enhance 存在时可用。
 *
 * 本模块不直接依赖 :native:enhance（写范围不允许改 feature/me 的依赖声明），因此用反射探测：
 * 1. [isPresent]：探测类是否在 classpath；
 * 2. [isReady]：类在且原生库真正可用（反射调用 available()，可能触发 libenhance.so 加载，
 *    必须在 IO 线程调用）。
 *
 * M5 native 落地后的真实入口是 com.saki.linkdeck.enhance.EnhanceNative（Kotlin object，
 * 提供 available() / setThreadsSafe() / setFp16Safe() / backendSafe()），EnhanceEngine 作为旧名兜底。
 */
object EnhanceAvailability {
    /** 依次尝试的探测类名，第一个能加载的即视为模块已合入。 */
    val ENGINE_CLASSES: List<String> = listOf(
        "com.saki.linkdeck.enhance.EnhanceNative",
        "com.saki.linkdeck.enhance.EnhanceEngine",
    )

    val THREAD_OPTIONS: List<Int> = (1..16).toList()

    /** 与 EnhanceNative 的 BACKEND_NONE / BACKEND_CPU / BACKEND_VULKAN 对应；当前构建 Vulkan 编译期关闭。 */
    val BACKEND_OPTIONS: List<String> = listOf("auto", "cpu", "vulkan")

    /** 只判断类是否存在，不触发原生库加载，可在任意线程调用。 */
    fun isPresent(): Boolean = engineClass() != null

    /** 类存在且原生库可用才返回 true；反射调用失败时按「类存在即可用」处理。须在 IO 线程调用。 */
    fun isReady(): Boolean {
        val clazz = engineClass() ?: return false
        val method = runCatching { clazz.getMethod("available") }.getOrNull() ?: return true
        val instance = runCatching { clazz.getField("INSTANCE").get(null) }.getOrNull()
        val ready = runCatching { method.invoke(instance) as? Boolean }.getOrNull()
        return ready ?: true
    }

    private fun engineClass(): Class<*>? =
        ENGINE_CLASSES.firstNotNullOfOrNull { name -> runCatching { Class.forName(name) }.getOrNull() }
}
