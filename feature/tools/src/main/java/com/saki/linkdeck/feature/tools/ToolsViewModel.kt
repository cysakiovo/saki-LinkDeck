// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools

import androidx.lifecycle.ViewModel
import com.saki.linkdeck.core.ui.R
import com.saki.linkdeck.feature.tools.registry.ToolEntry
import com.saki.linkdeck.feature.tools.registry.ToolGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ToolsUiState(
    val titleRes: Int = R.string.tab_tools,
    val query: String = "",
    val openedId: String? = null
)

class ToolsViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ToolsUiState())
    val uiState: StateFlow<ToolsUiState> = _uiState.asStateFlow()

    fun onQueryChange(value: String) {
        _uiState.value = _uiState.value.copy(query = value)
    }

    fun open(id: String?) {
        _uiState.value = _uiState.value.copy(openedId = id)
    }
}

internal sealed interface ToolsRow {

    data class Header(val group: ToolGroup, val count: Int) : ToolsRow

    data class Tool(val entry: ToolEntry) : ToolsRow
}

internal fun toolsRowKey(row: ToolsRow): String = when (row) {
    is ToolsRow.Header -> "h:" + row.group.name
    is ToolsRow.Tool -> "t:" + row.entry.id
}

/** 按 ToolGroup 分组，并按标题 / 摘要做大小写不敏感搜索。 */
internal fun buildToolsRows(entries: List<ToolEntry>, query: String): List<ToolsRow> {
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) {
        entries
    } else {
        entries.filter {
            it.title.lowercase().contains(q) || it.summary.lowercase().contains(q)
        }
    }
    val out = ArrayList<ToolsRow>()
    ToolGroup.entries.forEach { group ->
        val list = filtered.filter { it.group == group }
        if (list.isNotEmpty()) {
            out.add(ToolsRow.Header(group, list.size))
            list.forEach { out.add(ToolsRow.Tool(it)) }
        }
    }
    return out
}
