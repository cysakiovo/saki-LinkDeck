// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.saki.linkdeck.core.theme.DeviceCapability
import com.saki.linkdeck.core.theme.GpuTier

/**
 * 设备能力一次性采集（docs/ADR-theme-background.md §4.2），缓存 7 天。
 */
object DeviceCapabilityCollector {

    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    fun collect(context: Context): DeviceCapability {
        val runtimeShader = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val renderEffect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        if (activityManager != null) {
            runCatching { activityManager.getMemoryInfo(memoryInfo) }
        }
        val totalMemoryMb = (memoryInfo.totalMem / (1024L * 1024L)).toInt()
        val gpuTier = when {
            runtimeShader && renderEffect -> GpuTier.HIGH
            renderEffect -> GpuTier.MID
            else -> GpuTier.LOW
        }
        return DeviceCapability(
            runtimeShaderSupported = runtimeShader,
            renderEffectSupported = renderEffect,
            totalMemoryMb = totalMemoryMb,
            gpuTier = gpuTier,
            // 首帧耗时 M1 未采集（需 JankStats / 首帧埋点），按「未知」处理，不参与降档。
            firstFrameMs = 0,
            capturedAtMs = System.currentTimeMillis(),
        )
    }

    fun isFresh(capability: DeviceCapability): Boolean {
        if (capability.capturedAtMs <= 0L) return false
        return System.currentTimeMillis() - capability.capturedAtMs < SEVEN_DAYS_MS
    }
}
