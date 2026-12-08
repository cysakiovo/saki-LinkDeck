// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import androidx.compose.runtime.Immutable

enum class GpuTier { HIGH, MID, LOW }

/**
 * 设备能力一次性采集结果（docs/ADR-theme-background.md §4.2）。
 * AUTO 档位取内存 / GPU / 首帧三项里最差的一档。
 */
@Immutable
data class DeviceCapability(
    val runtimeShaderSupported: Boolean,
    val renderEffectSupported: Boolean,
    val totalMemoryMb: Int,
    val gpuTier: GpuTier,
    val firstFrameMs: Int,
    val capturedAtMs: Long = 0L,
) {
    companion object {
        /** 未采集时的保守默认：AUTO 落到「中」档。 */
        val UNKNOWN = DeviceCapability(
            runtimeShaderSupported = true,
            renderEffectSupported = true,
            totalMemoryMb = 8000,
            gpuTier = GpuTier.MID,
            firstFrameMs = 0,
            capturedAtMs = 0L,
        )
    }
}
