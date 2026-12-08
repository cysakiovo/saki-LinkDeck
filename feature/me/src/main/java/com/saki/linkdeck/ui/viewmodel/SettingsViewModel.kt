// Modified by saki-LinkDeck, 2026-12-08: renamed package
package com.saki.linkdeck.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.saki.linkdeck.data.repository.SettingsRepository
import com.saki.linkdeck.data.repository.SettingsRepositoryImpl
import com.saki.linkdeck.data.settings.MeCacheManager
import com.saki.linkdeck.data.settings.MePreferenceStore
import com.saki.linkdeck.me.settings.EnhanceAvailability
import com.saki.linkdeck.me.settings.HistoryCleaner
import com.saki.linkdeck.me.settings.LanguageSwitcher
import com.saki.linkdeck.ui.screen.settings.SettingsUiState
import com.saki.linkdeck.ui.theme.ColorMode

class SettingsViewModel(
    private val repo: SettingsRepository = SettingsRepositoryImpl()
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            refreshM6Extras()
            val checkUpdate = repo.checkUpdate
            val themeMode = repo.themeMode
            val miuixMonet = repo.miuixMonet
            val keyColor = repo.keyColor
            val enablePredictiveBack = repo.enablePredictiveBack
            val enableSwipeDismiss = repo.enableSwipeDismiss
            val pagerInterceptionMode = repo.pagerInterceptionMode
            val enableBlur = repo.enableBlur
            val enableFloatingBottomBar = repo.enableFloatingBottomBar
            val enableFloatingBottomBarBlur = repo.enableFloatingBottomBarBlur
            val pageScale = repo.pageScale
            val colorStyle = repo.colorStyle
            val colorSpec = repo.colorSpec
            val uiMode = repo.uiMode

            _uiState.update {
                it.copy(
                    uiMode = uiMode,
                    checkUpdate = checkUpdate,
                    themeMode = themeMode,
                    miuixMonet = miuixMonet,
                    keyColor = keyColor,
                    enablePredictiveBack = enablePredictiveBack,
                    enableSwipeDismiss = enableSwipeDismiss,
                    pagerInterceptionMode = pagerInterceptionMode,
                    enableBlur = enableBlur,
                    enableFloatingBottomBar = enableFloatingBottomBar,
                    enableFloatingBottomBarBlur = enableFloatingBottomBarBlur,
                    pageScale = pageScale,
                    colorStyle = colorStyle,
                    colorSpec = colorSpec,
                )
            }
        }
    }

    fun setCheckUpdate(enabled: Boolean) {
        repo.checkUpdate = enabled
        _uiState.update { it.copy(checkUpdate = enabled) }
    }

    fun setUiMode(mode: String) {
        val oldMode = repo.uiMode
        val currentThemeMode = repo.themeMode

        val newThemeMode = when (oldMode) {
            "material" if mode == "miuix" -> {
                val colorMode = ColorMode.fromValue(currentThemeMode)
                val baseMode = if (colorMode == ColorMode.DARK_AMOLED) 2 else currentThemeMode
                if (repo.miuixMonet && !colorMode.isMonet) {
                    ColorMode.fromValue(baseMode).toMonetMode()
                } else if (!repo.miuixMonet && colorMode.isMonet) {
                    ColorMode.fromValue(baseMode).toNonMonetMode()
                } else baseMode
            }

            "miuix" if mode == "material" -> {
                val colorMode = ColorMode.fromValue(currentThemeMode)
                if (colorMode.isMonet) {
                    colorMode.toNonMonetMode()
                } else currentThemeMode
            }

            else -> currentThemeMode
        }

        repo.uiMode = mode
        repo.themeMode = newThemeMode
        _uiState.update { it.copy(uiMode = mode, themeMode = newThemeMode) }
    }

    fun setThemeMode(mode: Int) {
        val currentUiMode = repo.uiMode
        val effectiveMode = if (currentUiMode == "miuix" && _uiState.value.miuixMonet) {
            mode + 3
        } else {
            mode
        }
        repo.themeMode = effectiveMode
        _uiState.update { it.copy(themeMode = effectiveMode) }
    }

    fun setColorMode(mode: ColorMode) {
        repo.themeMode = mode.value
        _uiState.update { it.copy(themeMode = mode.value) }
    }

    fun setMiuixMonet(enabled: Boolean) {
        val currentThemeMode = repo.themeMode
        val colorMode = ColorMode.fromValue(currentThemeMode)
        val newThemeMode = if (enabled) {
            if (!colorMode.isMonet) colorMode.toMonetMode() else currentThemeMode
        } else {
            if (colorMode.isMonet) colorMode.toNonMonetMode() else currentThemeMode
        }
        repo.miuixMonet = enabled
        repo.themeMode = newThemeMode
        _uiState.update { it.copy(miuixMonet = enabled, themeMode = newThemeMode) }
    }

    fun setKeyColor(color: Int) {
        repo.keyColor = color
        _uiState.update { it.copy(keyColor = color) }
    }

    fun setColorStyle(style: String) {
        repo.colorStyle = style
        _uiState.update { it.copy(colorStyle = style) }
    }

    fun setColorSpec(spec: String) {
        repo.colorSpec = spec
        _uiState.update { it.copy(colorSpec = spec) }
    }

    fun setEnablePredictiveBack(enabled: Boolean) {
        repo.enablePredictiveBack = enabled
        _uiState.update { it.copy(enablePredictiveBack = enabled) }
    }

    fun setEnableSwipeDismiss(enabled: Boolean) {
        repo.enableSwipeDismiss = enabled
        _uiState.update { it.copy(enableSwipeDismiss = enabled) }
    }

    fun setPagerInterceptionMode(mode: Int) {
        val effectiveMode = mode.coerceIn(0, 2)
        repo.pagerInterceptionMode = effectiveMode
        _uiState.update { it.copy(pagerInterceptionMode = effectiveMode) }
    }

    fun setEnableBlur(enabled: Boolean) {
        repo.enableBlur = enabled
        _uiState.update { it.copy(enableBlur = enabled) }
    }

    fun setEnableFloatingBottomBar(enabled: Boolean) {
        repo.enableFloatingBottomBar = enabled
        _uiState.update { it.copy(enableFloatingBottomBar = enabled) }
    }

    fun setEnableFloatingBottomBarBlur(enabled: Boolean) {
        repo.enableFloatingBottomBarBlur = enabled
        _uiState.update { it.copy(enableFloatingBottomBarBlur = enabled) }
    }

    fun setPageScale(scale: Float) {
        repo.pageScale = scale
        _uiState.update { it.copy(pageScale = scale) }
    }


    private fun refreshM6Extras() {
        viewModelScope.launch {
            val notification = runCatching { MePreferenceStore.notificationEnabled() }.getOrDefault(true)
            val language = runCatching { MePreferenceStore.languageTag() }.getOrDefault("")
            val threads = runCatching { MePreferenceStore.enhanceThreads() }.getOrDefault(4)
            val fp16 = runCatching { MePreferenceStore.enhanceFp16() }.getOrDefault(false)
            val backend = runCatching { MePreferenceStore.enhanceBackend() }.getOrDefault("auto")
            val enhanceReady = withContext(Dispatchers.IO) { EnhanceAvailability.isReady() }
            val stats = runCatching { MeCacheManager.stats() }.getOrNull()
            val history = runCatching { HistoryCleaner.count() }.getOrDefault(0)
            _uiState.update {
                it.copy(
                    notificationEnabled = notification,
                    languageTag = language,
                    languageSupported = LanguageSwitcher.isSupported(),
                    enhanceAvailable = enhanceReady,
                    enhanceThreads = threads,
                    enhanceFp16 = fp16,
                    enhanceBackend = backend,
                    cacheTotalBytes = stats?.totalBytes ?: -1L,
                    cacheImageBytes = stats?.imageBytes ?: 0L,
                    cacheDownloadBytes = stats?.downloadBytes ?: 0L,
                    cacheVideoTempBytes = stats?.videoTempBytes ?: 0L,
                    historyCount = history,
                )
            }
        }
    }

    fun setNotificationEnabled(enabled: Boolean) {
        _uiState.update { it.copy(notificationEnabled = enabled) }
        viewModelScope.launch { runCatching { MePreferenceStore.setNotificationEnabled(enabled) } }
    }

    fun setLanguageTag(tag: String) {
        _uiState.update { it.copy(languageTag = tag) }
        viewModelScope.launch {
            runCatching { MePreferenceStore.setLanguageTag(tag) }
            runCatching { LanguageSwitcher.apply(tag) }
        }
    }

    fun setEnhanceThreads(threads: Int) {
        val clamped = threads.coerceIn(1, 16)
        _uiState.update { it.copy(enhanceThreads = clamped) }
        viewModelScope.launch { runCatching { MePreferenceStore.setEnhanceThreads(clamped) } }
    }

    fun setEnhanceFp16(enabled: Boolean) {
        _uiState.update { it.copy(enhanceFp16 = enabled) }
        viewModelScope.launch { runCatching { MePreferenceStore.setEnhanceFp16(enabled) } }
    }

    fun setEnhanceBackend(backend: String) {
        _uiState.update { it.copy(enhanceBackend = backend) }
        viewModelScope.launch { runCatching { MePreferenceStore.setEnhanceBackend(backend) } }
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            val stats = runCatching { MeCacheManager.stats() }.getOrNull()
            val history = runCatching { HistoryCleaner.count() }.getOrDefault(0)
            _uiState.update {
                it.copy(
                    cacheTotalBytes = stats?.totalBytes ?: -1L,
                    cacheImageBytes = stats?.imageBytes ?: 0L,
                    cacheDownloadBytes = stats?.downloadBytes ?: 0L,
                    cacheVideoTempBytes = stats?.videoTempBytes ?: 0L,
                    historyCount = history,
                )
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            runCatching { MeCacheManager.clear() }
            val stats = runCatching { MeCacheManager.stats() }.getOrNull()
            _uiState.update {
                it.copy(
                    busy = false,
                    cacheTotalBytes = stats?.totalBytes ?: -1L,
                    cacheImageBytes = stats?.imageBytes ?: 0L,
                    cacheDownloadBytes = stats?.downloadBytes ?: 0L,
                    cacheVideoTempBytes = stats?.videoTempBytes ?: 0L,
                )
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            runCatching { HistoryCleaner.clear() }
            _uiState.update {
                it.copy(
                    busy = false,
                    historyCount = runCatching { HistoryCleaner.count() }.getOrDefault(0),
                )
            }
        }
    }
}
