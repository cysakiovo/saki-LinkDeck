// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 背景层（docs/ADR-theme-background.md §3.1 / §3.2 / §3.4）。
 *
 * 必须挂在 MainActivity 的 layerBackdrop 作用域内部（pagerContent 的 Box 内、HorizontalPager 之下）。
 * 图片缺失 / 没有 ImageLoader / 没有 store 时一律回退纯色，绝不崩溃。
 */
@Composable
fun BackgroundHost(
    spec: BackgroundSpec = LocalBackgroundSpec.current,
    palette: BgPalette = LocalBgPalette.current,
    modifier: Modifier = Modifier,
    imageLoader: ImageLoader? = null,
    store: BackgroundImageStore? = null,
    autoMask: Boolean = LocalThemeState.current.autoMask,
) {
    when (spec) {
        is BackgroundSpec.Solid -> SolidBackground(spec.color, modifier)
        is BackgroundSpec.Gradient -> GradientBackground(spec, modifier)
        is BackgroundSpec.Image -> ImageBackground(spec, palette, autoMask, imageLoader, store, modifier)
    }
}

@Composable
private fun SolidBackground(color: Color, modifier: Modifier) {
    val animated by animateColorAsState(
        targetValue = color,
        animationSpec = tween(durationMillis = 200),
        label = "backgroundSolid",
    )
    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawRect(animated) }
    )
}

@Composable
private fun GradientBackground(spec: BackgroundSpec.Gradient, modifier: Modifier) {
    val colors = remember(spec.colors) {
        spec.colors.ifEmpty { listOf(BackgroundSpec.DEFAULT_SOLID) }
    }
    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                val (start, end) = gradientEndpoints(size, spec.angleDeg)
                drawRect(brush = Brush.linearGradient(colors = colors, start = start, end = end))
            }
    )
}

@Composable
private fun ImageBackground(
    spec: BackgroundSpec.Image,
    palette: BgPalette,
    autoMask: Boolean,
    imageLoader: ImageLoader?,
    store: BackgroundImageStore?,
    modifier: Modifier,
) {
    val source = spec.source
    val context = LocalContext.current
    // 离线预模糊只做屏幕长边的 1/4（§3.4）。
    val maxSizePx = remember(context) {
        val metrics = context.resources.displayMetrics
        (max(metrics.widthPixels, metrics.heightPixels) / 4).coerceAtLeast(64)
    }
    val baseUri = remember(source, store) { store?.resolve(source) }
    val preparedUri by produceState<Uri?>(
        initialValue = baseUri,
        baseUri,
        spec.blurRadius,
        maxSizePx,
    ) {
        value = baseUri
        if (baseUri != null && store != null && spec.blurRadius > 0.dp) {
            value = runCatching {
                store.prepareBlurred(source, spec.blurRadius, maxSizePx)
            }.getOrNull() ?: baseUri
        }
    }
    val model: Uri? = preparedUri ?: baseUri
    if (model == null || imageLoader == null) {
        SolidBackground(BackgroundSpec.DEFAULT_SOLID, modifier)
        return
    }
    // 可读性兜底（§3.4）：背景偏亮且用户没关自动遮罩时，遮罩不低于 0.35。
    val dim = if (autoMask && palette.isSpecified && palette.luminance > 0.35f) {
        max(spec.dim, 0.35f)
    } else {
        spec.dim
    }
    val colorFilter = remember(spec.brightness, spec.saturation) {
        brightnessSaturationFilter(spec.brightness, spec.saturation)
    }
    Box(
        modifier
            .fillMaxSize()
            .background(BackgroundSpec.DEFAULT_SOLID)
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = spec.scale.coerceIn(1f, 3f)
                    val maxTranslationX = (scale - 1f) / 2f * size.width
                    val maxTranslationY = (scale - 1f) / 2f * size.height
                    scaleX = scale
                    scaleY = scale
                    translationX = ((0.5f - spec.focusX) * size.width * scale)
                        .coerceIn(-maxTranslationX, maxTranslationX)
                    translationY = ((0.5f - spec.focusY) * size.height * scale)
                        .coerceIn(-maxTranslationY, maxTranslationY)
                },
        )
        if (dim > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dim.coerceIn(0f, 1f)))
            )
        }
    }
}

/** angleDeg（0° = 从左到右，顺时针）换算为线性渐变起止点。 */
private fun gradientEndpoints(size: Size, angleDeg: Float): Pair<Offset, Offset> {
    val radians = Math.toRadians(angleDeg.toDouble())
    val dx = cos(radians).toFloat()
    val dy = sin(radians).toFloat()
    val halfWidth = size.width / 2f
    val halfHeight = size.height / 2f
    val length = abs(halfWidth * dx) + abs(halfHeight * dy)
    val center = Offset(halfWidth, halfHeight)
    val delta = Offset(dx * length, dy * length)
    return (center - delta) to (center + delta)
}

/** 亮度 ±50% / 饱和度 ±50%（§3.4）；两者都为 0 时返回 null（不挂 ColorFilter）。 */
private fun brightnessSaturationFilter(brightness: Float, saturation: Float): ColorFilter? {
    if (brightness == 0f && saturation == 0f) return null
    val s = 1f + saturation.coerceIn(-1f, 1f)
    val translate = brightness.coerceIn(-0.5f, 0.5f) * 255f
    val lr = 0.2126f
    val lg = 0.7152f
    val lb = 0.0722f
    val values = floatArrayOf(
        lr * (1f - s) + s, lg * (1f - s), lb * (1f - s), 0f, 0f,
        lr * (1f - s), lg * (1f - s) + s, lb * (1f - s), 0f, 0f,
        lr * (1f - s), lg * (1f - s), lb * (1f - s) + s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    values[4] += translate
    values[9] += translate
    values[14] += translate
    return ColorFilter.colorMatrix(ColorMatrix(values))
}
