// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

/**
 * 玻璃档位解析（docs/ADR-theme-background.md §4.1 / §4.2）。
 */
object GlassLevelResolver {

    fun resolve(setting: GlassSetting, capability: DeviceCapability): GlassParams {
        val level = if (setting.mode == GlassMode.MANUAL) setting.manualLevel else autoLevel(capability)
        return GlassParams.of(level)
    }

    fun autoLevel(capability: DeviceCapability): GlassLevel {
        val memoryLevel = when {
            capability.totalMemoryMb >= 8000 -> GlassLevel.HIGH
            capability.totalMemoryMb >= 4000 -> GlassLevel.MEDIUM
            else -> GlassLevel.LOW
        }
        val gpuLevel = when (capability.gpuTier) {
            GpuTier.HIGH -> GlassLevel.HIGH
            GpuTier.MID -> GlassLevel.MEDIUM
            GpuTier.LOW -> GlassLevel.LOW
        }
        val frameLevel = when {
            capability.firstFrameMs <= 0 || capability.firstFrameMs <= 400 -> GlassLevel.HIGH
            capability.firstFrameMs <= 800 -> GlassLevel.MEDIUM
            else -> GlassLevel.LOW
        }
        var level = maxOf(memoryLevel, gpuLevel, frameLevel)
        if (!capability.runtimeShaderSupported && level < GlassLevel.MEDIUM) {
            level = GlassLevel.MEDIUM
        }
        if (!capability.renderEffectSupported && level < GlassLevel.LOW) {
            level = GlassLevel.LOW
        }
        return level
    }
}
