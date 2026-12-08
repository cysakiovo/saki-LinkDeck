// Modified by saki-LinkDeck, 2026-12-08: 新增弹幕行模型
package com.saki.linkdeck.feature.live.danmaku

/** 弹幕层只消费这一种统一结构，不关心来源平台。 */
data class DanmakuLine(
    val id: Long,
    val text: String,
    val colorArgb: Int,
    val highlight: Boolean = false,
)
