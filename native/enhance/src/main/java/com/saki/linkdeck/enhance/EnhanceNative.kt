// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.enhance

import android.util.Log
import java.nio.ByteBuffer

/**
 * libenhance.so 的 JNI 包装。
 *
 * 原生侧只构建 arm64-v8a、CPU only（Vulkan 编译期关闭），JNI 命名空间为
 * com.saki.linkdeck.enhance。所有 native 方法都通过这里的 *Safe 包装调用，
 * 把「库没加载 / 设备 ABI 不匹配 / 原生异常」统一转成 [EnhanceException]。
 */
object EnhanceNative {
    private const val TAG = "EnhanceNative"

    const val KIND_RIFE = 1
    const val KIND_UPSCALE = 2

    const val BACKEND_NONE = 0
    const val BACKEND_VULKAN = 1
    const val BACKEND_CPU = 2

    /** 模型目录名，需与模型清单里的落盘目录一致 */
    const val RIFE_SUBDIR = "rife-v4.6"
    const val UPSCALE_SUBDIR = "realesr-general-x4v3"

    /** 本次构建是否执行了 externalNativeBuild（由 Gradle 探测 NDK/CMake 后写入） */
    val nativeBuilt: Boolean = BuildConfig.ENHANCE_NATIVE_BUILT

    @Volatile private var loaded = false
    @Volatile private var loadError: String? = null
    @Volatile private var opError: String? = null

    /** 加载 libenhance.so 并初始化；重复调用直接返回已加载状态 */
    @Synchronized
    fun init(): Boolean {
        if (loaded) return true
        if (!nativeBuilt) {
            loadError = "当前构建未包含原生增强库（构建机缺少 NDK/CMake，未执行 externalNativeBuild）"
            return false
        }
        return try {
            System.loadLibrary("enhance")
            if (nativeInit()) {
                loaded = true
                loadError = null
                true
            } else {
                loadError = "原生初始化失败"
                false
            }
        } catch (t: Throwable) {
            loadError = "加载 libenhance.so 失败：" + (t.message ?: t.javaClass.simpleName)
            log("init", t)
            false
        }
    }

    fun initOrThrow() {
        if (!init()) throw EnhanceException(loadError ?: "原生库不可用")
    }

    fun available(): Boolean = init()

    fun lastError(): String? = opError ?: loadError

    data class LoadAttempt(val modelDir: String, val useVulkan: Boolean)

    /**
     * 按候选目录给出加载尝试顺序。Vulkan 编译期关闭，这里永远只尝试 CPU。
     */
    fun loadModelAttempts(modelDirs: List<String>, vulkanCompiled: Boolean = false): List<LoadAttempt> {
        if (!vulkanCompiled) return modelDirs.map { LoadAttempt(it, false) }
        return modelDirs.flatMap { listOf(LoadAttempt(it, false), LoadAttempt(it, true)) }
    }

    fun loadModelSafe(kind: Int, modelDir: String, useVulkan: Boolean): Boolean = guard("加载模型") {
        loadModel(kind, modelDir, useVulkan)
    }

    /** Vulkan 编译期关闭，恒为 false */
    fun vulkanCompiledSafe(): Boolean = false

    fun backendSafe(kind: Int): Int = guard("查询后端") { backend(kind) }

    fun setThreadsSafe(n: Int) = guard("设置线程数") { setThreads(n) }

    fun effectiveThreadsSafe(): Int = guard("查询线程数") { effectiveThreads() }

    fun detectedCoresSafe(): Int = guard("查询核心数") { detectedCores() }

    fun fp16SupportedSafe(): Boolean = guard("查询 FP16 支持") { fp16Supported() }

    fun setFp16Safe(on: Boolean) = guard("设置 FP16") { setFp16(on) }

    fun fp16EnabledSafe(): Boolean = guard("查询 FP16 状态") { fp16Enabled() }

    fun fp16FallbackTriggeredSafe(): Boolean = guard("查询 FP16 回退") { fp16FallbackTriggered() }

    fun clearFp16FallbackSafe() = guard("清除 FP16 回退") { clearFp16Fallback() }

    fun setTileSizeSafe(px: Int) = guard("设置分块大小") { setTileSize(px) }

    /**
     * 补帧：a、b、out 必须是 direct ByteBuffer（RGBA，各 w*h*4 字节），t ∈ [0,1]。
     */
    fun interpolateSafe(a: ByteBuffer, b: ByteBuffer, t: Float, out: ByteBuffer, w: Int, h: Int): Boolean =
        guard("补帧") { interpolate(a, b, t, out, w, h) }

    /**
     * 超分：src、out 必须是 direct ByteBuffer（RGBA），out 容量需 >= (w*scale)*(h*scale)*4。
     */
    fun upscaleSafe(src: ByteBuffer, w: Int, h: Int, scale: Float, out: ByteBuffer): Boolean =
        guard("超分") { upscale(src, w, h, scale, out) }

    fun releaseSafe(kind: Int) = guard("释放模型") { release(kind) }

    private fun <T> guard(what: String, block: () -> T): T {
        initOrThrow()
        return try {
            block()
        } catch (e: EnhanceException) {
            opError = e.message
            throw e
        } catch (t: Throwable) {
            val msg = what + "失败：" + (t.message ?: t.javaClass.simpleName)
            opError = msg
            log(what, t)
            throw EnhanceException(msg, cause = t)
        }
    }

    private fun log(what: String, t: Throwable) {
        try {
            Log.e(TAG, what, t)
        } catch (_: Throwable) {
            // JVM 单测环境没有 android.util.Log，忽略
        }
    }

    private external fun nativeInit(): Boolean
    private external fun loadModel(kind: Int, modelDir: String, useVulkan: Boolean): Boolean
    private external fun backend(kind: Int): Int
    private external fun setThreads(n: Int)
    private external fun effectiveThreads(): Int
    private external fun detectedCores(): Int
    private external fun fp16Supported(): Boolean
    private external fun setFp16(on: Boolean)
    private external fun fp16Enabled(): Boolean
    private external fun fp16FallbackTriggered(): Boolean
    private external fun clearFp16Fallback()
    private external fun setTileSize(px: Int)
    private external fun interpolate(a: ByteBuffer, b: ByteBuffer, t: Float, out: ByteBuffer, w: Int, h: Int): Boolean
    private external fun upscale(src: ByteBuffer, w: Int, h: Int, scale: Float, out: ByteBuffer): Boolean
    private external fun release(kind: Int)
}
