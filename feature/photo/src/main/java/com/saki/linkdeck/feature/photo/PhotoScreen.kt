// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.photo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saki.linkdeck.ui.screen.placeholder.PlaceholderPager

@Composable
fun PhotoScreen(bottomInnerPadding: Dp) {
    val viewModel: PhotoViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    PlaceholderPager(titleRes = uiState.titleRes, bottomInnerPadding = bottomInnerPadding)
}
