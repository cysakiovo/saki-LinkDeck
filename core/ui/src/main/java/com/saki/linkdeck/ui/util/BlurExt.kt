// Modified by saki-LinkDeck, 2026-12-08: renamed package
// Modified by saki-LinkDeck, 2026-12-08: M1 接入 LocalGlassParams 四档；backdrop 底色改透明
package com.saki.linkdeck.ui.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.core.theme.LocalGlassParams
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.shader.isRenderEffectSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun rememberBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || !isRenderEffectSupported()) return null
    return rememberLayerBackdrop {
        drawRect(Color.Transparent)
        drawContent()
    }
}

@Composable
fun BlurredBar(
    backdrop: LayerBackdrop?,
    blurActive: Boolean = true,
    content: @Composable () -> Unit
) {
    val glass = LocalGlassParams.current
    val surface = MiuixTheme.colorScheme.surface
    val density = LocalDensity.current
    val useBlur = blurActive && backdrop != null && glass.usesBackdrop && glass.blurSigma > 0.dp
    Box(
        modifier = if (useBlur) {
            Modifier.textureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                blurRadius = with(density) { glass.blurSigma.toPx() },
                colors = BlurColors(
                    blendColors = listOf(BlendColorEntry(color = surface.copy(alpha = 0.87f)))
                ),
            )
        } else {
            Modifier.background(surface)
        }
    ) {
        content()
    }
}
