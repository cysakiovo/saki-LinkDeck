// Modified by saki-LinkDeck, 2026-12-08: 从 ui/MainActivity.kt 移到 core:ui（底栏组件需要它）
package com.saki.linkdeck.ui.component.bottombar

import androidx.compose.runtime.staticCompositionLocalOf

val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> { error("LocalMainPagerState not provided") }
