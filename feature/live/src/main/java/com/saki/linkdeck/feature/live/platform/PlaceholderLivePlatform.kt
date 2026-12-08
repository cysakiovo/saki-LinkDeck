// Modified by saki-LinkDeck, 2026-12-08: 新增占位直播平台
package com.saki.linkdeck.feature.live.platform

/** 占位平台：只声明不支持，UI 按 capabilities 降级，不实现任何请求。 */
class PlaceholderLivePlatform(
    override val id: String,
    override val displayName: String,
    note: String,
) : LivePlatform {

    override val capabilities: LiveCapabilities = LiveCapabilities(notes = note)
}
