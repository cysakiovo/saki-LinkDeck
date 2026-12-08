// Modified by saki-LinkDeck, 2026-12-08: renamed package
package com.saki.linkdeck.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.saki.linkdeck.ui.UiMode
import com.saki.linkdeck.ui.theme.AppSettings

@Immutable
data class MainActivityUiState(
    val appSettings: AppSettings,
    val pageScale: Float,
    val enableBlur: Boolean,
    val enableFloatingBottomBar: Boolean,
    val enableFloatingBottomBarBlur: Boolean,
    val enableSwipeDismiss: Boolean,
    val pagerInterceptionMode: Int,
    val uiMode: UiMode,
)
