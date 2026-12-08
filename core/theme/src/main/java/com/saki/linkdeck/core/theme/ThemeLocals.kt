// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 主题 CompositionLocal（docs/ADR-theme-background.md §2.5）。
 * 拆成多个 Local：换背景只让 BackgroundHost 与玻璃着色失效，不整树重组。
 */
val LocalThemeState = staticCompositionLocalOf { ThemeState() }

val LocalBackgroundSpec = staticCompositionLocalOf<BackgroundSpec> {
    BackgroundSpec.Solid(BackgroundSpec.DEFAULT_SOLID)
}

val LocalGlassParams = staticCompositionLocalOf { GlassParams.OFF }

val LocalBgPalette = staticCompositionLocalOf { BgPalette.Unspecified }

val LocalDeviceCapability = staticCompositionLocalOf { DeviceCapability.UNKNOWN }

@Composable
fun LinkDeckThemeProvider(
    state: ThemeState,
    palette: BgPalette,
    capability: DeviceCapability,
    content: @Composable () -> Unit,
) {
    val params = remember(state.glass, capability) {
        GlassLevelResolver.resolve(state.glass, capability)
    }
    CompositionLocalProvider(
        LocalThemeState provides state,
        LocalBackgroundSpec provides state.background,
        LocalGlassParams provides params,
        LocalBgPalette provides palette,
        LocalDeviceCapability provides capability,
        content = content,
    )
}
