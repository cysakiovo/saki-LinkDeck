// Modified by saki-LinkDeck, 2026-12-08: renamed package
package com.saki.linkdeck.ui.screen.settings

import androidx.compose.runtime.Immutable
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.saki.linkdeck.ui.UiMode

@Immutable
data class SettingsUiState(
    val uiMode: String = UiMode.DEFAULT_VALUE,
    val checkUpdate: Boolean = true,
    val themeMode: Int = 0,
    val miuixMonet: Boolean = false,
    val keyColor: Int = 0,
    val colorStyle: String = PaletteStyle.TonalSpot.name,
    val colorSpec: String = ColorSpec.SpecVersion.Default.name,
    val enablePredictiveBack: Boolean = true,
    val enableSwipeDismiss: Boolean = true,
    val pagerInterceptionMode: Int = 1,
    val enableBlur: Boolean = true,
    val enableFloatingBottomBar: Boolean = true,
    val enableFloatingBottomBarBlur: Boolean = true,
    val pageScale: Float = 1.0f,
    val notificationEnabled: Boolean = true,
    val languageTag: String = "",
    val languageSupported: Boolean = false,
    val enhanceAvailable: Boolean = false,
    val enhanceThreads: Int = 4,
    val enhanceFp16: Boolean = false,
    val enhanceBackend: String = "auto",
    val cacheTotalBytes: Long = -1L,
    val cacheImageBytes: Long = 0L,
    val cacheDownloadBytes: Long = 0L,
    val cacheVideoTempBytes: Long = 0L,
    val historyCount: Int = 0,
    val busy: Boolean = false,
)

@Immutable
data class SettingsScreenActions(
    val onSetCheckUpdate: (Boolean) -> Unit,
    val onOpenTheme: () -> Unit,
    val onSetUiModeIndex: (Int) -> Unit,
    val onOpenAbout: () -> Unit,
    val onSetNotification: (Boolean) -> Unit = {},
    val onSetLanguageIndex: (Int) -> Unit = {},
    val onOpenUpdate: () -> Unit = {},
    val onClearCache: () -> Unit = {},
    val onClearHistory: () -> Unit = {},
    val onShareDiagnostics: () -> Unit = {},
    val onSaveDiagnostics: () -> Unit = {},
    val onSetEnhanceThreadsIndex: (Int) -> Unit = {},
    val onSetEnhanceFp16: (Boolean) -> Unit = {},
    val onSetEnhanceBackendIndex: (Int) -> Unit = {},
)
