// Modified by saki-LinkDeck, 2026-12-08: renamed package
package com.saki.linkdeck.ui.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/** Miuix 模式入口。正文与 Material 模式共用 [SettingsContent]，条目由 MeSection / MeListItem 渲染。 */
@Composable
fun SettingPagerMiuix(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    SettingsContent(uiState = uiState, actions = actions, bottomInnerPadding = bottomInnerPadding)
}
