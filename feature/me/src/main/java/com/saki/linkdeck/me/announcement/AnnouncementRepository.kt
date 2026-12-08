// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.announcement

import com.saki.linkdeck.core.common.BuildConfig
import com.saki.linkdeck.core.common.templateApp
import com.saki.linkdeck.data.settings.MePreferenceStore
import com.saki.linkdeck.data.update.UrlConnectionTextFetcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

enum class AnnouncementSource { None, Primary, Mirror, Cache, Builtin }

data class AnnouncementState(
    val loading: Boolean = false,
    val items: List<Announcement> = emptyList(),
    val source: AnnouncementSource = AnnouncementSource.None,
    val error: String? = null,
)

/**
 * 公告仓库：双源（主源 raw.githubusercontent → 镜像 jsDelivr）→ 上次缓存 → 内置 assets。
 *
 * 匿名请求，不带任何 token / Cookie；已读 id 存 DataStore（readAnnouncementIds），旧公告不删 id。
 */
object AnnouncementRepository {
    const val PRIMARY_URL = "https://raw.githubusercontent.com/cysakiovo/saki-LinkDeck/main/announcements.json"
    const val MIRROR_URL = "https://cdn.jsdelivr.net/gh/cysakiovo/saki-LinkDeck@main/announcements.json"
    const val ASSET_NAME = "announcements.json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AnnouncementState())
    val state: StateFlow<AnnouncementState> = _state.asStateFlow()

    private val _readIds = MutableStateFlow<Set<String>>(emptySet())
    val readIds: StateFlow<Set<String>> = _readIds.asStateFlow()

    val unreadImportant: StateFlow<Boolean> = combine(_state, _readIds) { state, read ->
        state.items.any { it.important && it.id !in read }
    }.stateIn(scope, SharingStarted.Eagerly, false)

    private var refreshing = false

    fun currentVersion(): String = BuildConfig.APP_VERSION_NAME

    fun isUnread(id: String): Boolean = id !in _readIds.value

    fun firstUnreadImportant(): Announcement? =
        _state.value.items.firstOrNull { it.important && it.id !in _readIds.value }

    suspend fun refresh() {
        if (refreshing) return
        refreshing = true
        try {
            _state.update { it.copy(loading = true, error = null) }
            val remote = fetchRemote()
            if (remote != null) MePreferenceStore.saveAnnouncementCache(remote.first)
            val candidates = listOfNotNull(
                remote,
                MePreferenceStore.announcementCacheJson()?.let { it to AnnouncementSource.Cache },
                readAsset()?.let { it to AnnouncementSource.Builtin },
            )
            var chosen: Pair<List<Announcement>, AnnouncementSource>? = null
            for ((text, source) in candidates) {
                val parsed = AnnouncementParser.parse(text) ?: continue
                chosen = parsed to source
                break
            }
            val visible = chosen?.let { (items, _) ->
                AnnouncementParser.sortByDateDesc(
                    AnnouncementParser.filterByVersion(items, currentVersion()),
                )
            }.orEmpty()
            _readIds.value = MePreferenceStore.readAnnouncementIds()
            _state.value = AnnouncementState(
                loading = false,
                items = visible,
                source = chosen?.second ?: AnnouncementSource.None,
                error = if (chosen == null) "announcement unavailable" else null,
            )
        } finally {
            refreshing = false
        }
    }

    suspend fun markRead(id: String) {
        MePreferenceStore.markAnnouncementRead(id)
        _readIds.update { it + id }
    }

    private suspend fun fetchRemote(): Pair<String, AnnouncementSource>? {
        val sources = listOf(
            PRIMARY_URL to AnnouncementSource.Primary,
            MIRROR_URL to AnnouncementSource.Mirror,
        )
        for ((url, source) in sources) {
            val text = runCatching {
                withContext(Dispatchers.IO) { UrlConnectionTextFetcher.get(url).body }
            }.getOrNull()
            if (!text.isNullOrBlank()) return text to source
        }
        return null
    }

    private fun readAsset(): String? = runCatching {
        templateApp.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
    }.getOrNull()
}
