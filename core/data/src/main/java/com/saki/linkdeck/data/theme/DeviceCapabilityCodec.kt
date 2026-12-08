// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import com.saki.linkdeck.core.theme.DeviceCapability
import com.saki.linkdeck.core.theme.GpuTier

/**
 * device_capability 的字符串编码（:core:data 不引入序列化依赖，用竖线分隔键值对）。
 * 形如：v1|runtime=1|render=1|mem=8000|gpu=MID|first=0|ts=1733650000000
 */
internal object DeviceCapabilityCodec {

    private const val VERSION = "v1"

    fun encode(capability: DeviceCapability): String = listOf(
        VERSION,
        "runtime=" + if (capability.runtimeShaderSupported) 1 else 0,
        "render=" + if (capability.renderEffectSupported) 1 else 0,
        "mem=" + capability.totalMemoryMb,
        "gpu=" + capability.gpuTier.name,
        "first=" + capability.firstFrameMs,
        "ts=" + capability.capturedAtMs,
    ).joinToString("|")

    fun decode(raw: String?): DeviceCapability? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|")
        if (parts.firstOrNull() != VERSION) return null
        val values = parts.drop(1).mapNotNull { part ->
            val index = part.indexOf('=')
            if (index <= 0) null else part.substring(0, index) to part.substring(index + 1)
        }.toMap()
        return DeviceCapability(
            runtimeShaderSupported = values["runtime"] == "1",
            renderEffectSupported = values["render"] == "1",
            totalMemoryMb = values["mem"]?.toIntOrNull() ?: 8000,
            gpuTier = GpuTier.entries.firstOrNull { it.name == values["gpu"] } ?: GpuTier.MID,
            firstFrameMs = values["first"]?.toIntOrNull() ?: 0,
            capturedAtMs = values["ts"]?.toLongOrNull() ?: 0L,
        )
    }
}
