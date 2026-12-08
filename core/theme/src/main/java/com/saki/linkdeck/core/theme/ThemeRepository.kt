// Modified by saki-LinkDeck, 2026-12-08: 新增（M0 内存实现）
package com.saki.linkdeck.core.theme

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 主题仓库接口（docs/ADR-theme-background.md §2.3）。
 * M0 提供内存实现，M1 换成 DataStore 实现。
 */
interface ThemeRepository {
    val state: Flow<ThemeState>
    suspend fun update(transform: ThemeState.() -> ThemeState)
    suspend fun resetToDefault()
}

class InMemoryThemeRepository(initial: ThemeState = ThemeState()) : ThemeRepository {

    private val _state = MutableStateFlow(initial)
    override val state: Flow<ThemeState> = _state.asStateFlow()

    override suspend fun update(transform: ThemeState.() -> ThemeState) {
        _state.value = _state.value.transform()
    }

    override suspend fun resetToDefault() {
        _state.value = ThemeState()
    }
}
