// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.registry

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** 工具 Tab 的分组，顺序即列表顺序。 */
enum class ToolGroup(val title: String) {
    VIDEO("视频"),
    AUDIO("音频"),
    IMAGE("图片"),
    SYSTEM("系统"),
}

/**
 * 工具 Tab 里的一项工具。
 *
 * shell 只负责列出、搜索与打开；具体页面由各 ToolProvider 通过 content 自带，
 * 页面内用 onBack 返回列表，不依赖 shell 的导航实现。
 *
 * @param id 稳定 ID，全局唯一，建议「域.功能」，如 media.trim、enhance.upscale。
 * @param available false 时列表置灰并显示 unavailableReason，点击不打开页面。
 */
data class ToolEntry(
    val id: String,
    val title: String,
    val summary: String,
    val group: ToolGroup,
    val icon: ImageVector,
    val available: Boolean = true,
    val unavailableReason: String? = null,
    val content: @Composable (onBack: () -> Unit) -> Unit,
)
