// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.screen.announcement

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.saki.linkdeck.feature.me.R
import com.saki.linkdeck.me.announcement.Announcement
import com.saki.linkdeck.me.announcement.AnnouncementRepository
import com.saki.linkdeck.me.announcement.AnnouncementSource
import com.saki.linkdeck.ui.component.markdown.MarkdownContent
import com.saki.linkdeck.ui.navigation3.LocalNavigator
import com.saki.linkdeck.ui.screen.me.MeListItem
import com.saki.linkdeck.ui.screen.me.MePageScaffold
import com.saki.linkdeck.ui.screen.me.MeSection
import kotlinx.coroutines.launch

/** 公告列表页 + 详情页（详情用页内状态实现，不新增导航路由）。 */
@Composable
fun AnnouncementScreen() {
    val navigator = LocalNavigator.current
    val state by AnnouncementRepository.state.collectAsStateWithLifecycle()
    val readIds by AnnouncementRepository.readIds.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val snapshot = AnnouncementRepository.state.value
        if (snapshot.items.isEmpty() && !snapshot.loading) AnnouncementRepository.refresh()
    }
    val selected = state.items.firstOrNull { it.id == selectedId }
    if (selected != null) {
        AnnouncementDetailPage(item = selected, onBack = { selectedId = null })
        return
    }
    MePageScaffold(
        title = stringResource(R.string.me_announcement_title),
        onBack = dropUnlessResumed { navigator.pop() },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()),
        ) {
            if (state.items.isEmpty()) {
                Text(
                    text = if (state.loading) {
                        stringResource(R.string.me_common_loading)
                    } else {
                        stringResource(R.string.me_announcement_empty)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                val rows: List<@Composable () -> Unit> = state.items.map { item ->
                    val row: @Composable () -> Unit = {
                        MeListItem(
                            title = item.title,
                            summary = if (item.important) {
                                item.date + " · " + stringResource(R.string.me_announcement_important_tag)
                            } else {
                                item.date
                            },
                            badge = item.id !in readIds,
                            onClick = {
                                selectedId = item.id
                                scope.launch { AnnouncementRepository.markRead(item.id) }
                            },
                        )
                    }
                    row
                }
                MeSection(items = rows)
                Text(
                    text = stringResource(R.string.me_announcement_source, sourceLabel(state.source)),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun sourceLabel(source: AnnouncementSource): String = when (source) {
    AnnouncementSource.Primary -> stringResource(R.string.me_announcement_source_primary)
    AnnouncementSource.Mirror -> stringResource(R.string.me_announcement_source_mirror)
    AnnouncementSource.Cache -> stringResource(R.string.me_announcement_source_cache)
    AnnouncementSource.Builtin -> stringResource(R.string.me_announcement_source_builtin)
    AnnouncementSource.None -> stringResource(R.string.me_announcement_source_none)
}

@Composable
private fun AnnouncementDetailPage(item: Announcement, onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    MePageScaffold(title = item.title, onBack = onBack) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(text = item.date, style = MaterialTheme.typography.labelMedium)
            Box(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                MarkdownContent(content = item.body, isMarkdown = true)
            }
            val url = item.url
            if (url != null) {
                MeListItem(
                    title = stringResource(R.string.me_announcement_open_link),
                    summary = url,
                    onClick = { runCatching { uriHandler.openUri(url) } },
                )
            }
        }
    }
}
