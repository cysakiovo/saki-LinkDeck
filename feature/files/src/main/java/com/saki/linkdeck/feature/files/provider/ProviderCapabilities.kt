// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘能力声明
package com.saki.linkdeck.feature.files.provider

import com.saki.linkdeck.feature.files.provider.model.ChecksumKind

/**
 * Provider 能力声明（ADR-003 §2.4）。
 * [implemented] 为 false 时 UI 必须显示「暂不支持」占位，而不是把入口藏掉。
 */
data class ProviderCapabilities(
    val requiresLogin: Boolean,
    val anonymousListDir: Boolean,
    val requiresTempSave: Boolean,
    val mayRequireTempSave: Boolean,
    val maxConnections: Int,
    val requiresCaptcha: Boolean,
    val supportsFolder: Boolean,
    val supportsRange: Boolean,
    val checksumKind: ChecksumKind,
    val implemented: Boolean,
) {
    companion object {
        /** 需登录梯队（v1.0.0 只落占位）：不实现任何实际能力。 */
        fun plannedLoginOnly(maxConnections: Int = 1): ProviderCapabilities = ProviderCapabilities(
            requiresLogin = true,
            anonymousListDir = false,
            requiresTempSave = false,
            mayRequireTempSave = false,
            maxConnections = maxConnections,
            requiresCaptcha = false,
            supportsFolder = true,
            supportsRange = false,
            checksumKind = ChecksumKind.NONE,
            implemented = false,
        )
    }
}
