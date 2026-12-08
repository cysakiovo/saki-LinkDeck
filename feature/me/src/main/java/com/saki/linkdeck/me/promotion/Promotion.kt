// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.promotion

import androidx.compose.runtime.Composable
import com.saki.linkdeck.ui.screen.me.MeListItem
import com.saki.linkdeck.ui.screen.me.MeSection

data class PromotionItem(
    val id: String,
    val title: String,
    val description: String,
    val url: String,
    val sourceNote: String,
)

/**
 * C01 联盟推广位的数据源。
 *
 * TODO(用户): 待用户提供三条推广的文案、链接与来源说明后填入 items；
 * 在此之前保持空列表——空列表时 UI 不渲染任何入口，也不写任何占位链接。
 */
object PromotionRepository {
    val items: List<PromotionItem> = emptyList()

    fun hasItems(): Boolean = items.isNotEmpty()
}

/** 推广位列表组件：空列表时不渲染。 */
@Composable
fun PromotionSection(onOpen: (PromotionItem) -> Unit) {
    val items = PromotionRepository.items
    if (items.isEmpty()) return
    val rows: List<@Composable () -> Unit> = items.map { item ->
        val row: @Composable () -> Unit = {
            MeListItem(
                title = item.title,
                summary = item.description,
                onClick = { onOpen(item) },
            )
        }
        row
    }
    MeSection(items = rows)
}
