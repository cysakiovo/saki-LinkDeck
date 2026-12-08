// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 位图打开能力（由 :core:data 注入，:core:theme 不持有 Context）。
 */
interface ImageBitmapOpener {
    suspend fun open(source: ImageSource, maxSizePx: Int): Bitmap?
}

/**
 * 背景图取色（docs/ADR-theme-background.md §2.3 / §3.5）。
 */
interface BackgroundAnalyzer {
    suspend fun analyze(source: ImageSource): BgPalette
}

/**
 * androidx.palette 实现：缩略图 64x64 → dominant/vibrant → 平均亮度。
 * 结果按 source 缓存（LruCache）；任何异常都退化为 Unspecified，绝不抛。
 */
class PaletteBackgroundAnalyzer(
    private val opener: ImageBitmapOpener,
    cacheSize: Int = DEFAULT_CACHE_SIZE,
) : BackgroundAnalyzer {

    private val cache = LruCache<String, BgPalette>(cacheSize)

    override suspend fun analyze(source: ImageSource): BgPalette {
        val key = source.cacheKey()
        cache.get(key)?.let { return it }
        val result = withContext(Dispatchers.Default) {
            runCatching { analyzeInternal(source) }.getOrDefault(BgPalette.Unspecified)
        }
        cache.put(key, result)
        return result
    }

    private suspend fun analyzeInternal(source: ImageSource): BgPalette {
        val bitmap = opener.open(source, THUMBNAIL_PX) ?: return BgPalette.Unspecified
        if (bitmap.width <= 0 || bitmap.height <= 0) return BgPalette.Unspecified
        val palette = Palette.from(bitmap)
            .maximumColorCount(16)
            .clearFilters()
            .generate()
        val dominantInt = palette.getDominantColor(0)
        if (dominantInt == 0) return BgPalette.Unspecified
        val vibrantInt = palette.getVibrantColor(dominantInt)
        val seedInt = (if (vibrantInt != 0) vibrantInt else dominantInt) or OPAQUE_MASK
        val luminance = averageLuminance(bitmap)
        return BgPalette(
            dominant = Color(dominantInt or OPAQUE_MASK),
            seed = Color(seedInt),
            luminance = luminance,
            isDark = luminance < 0.5f,
        )
    }

    private fun averageLuminance(bitmap: Bitmap): Float {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        var sum = 0f
        for (pixel in pixels) {
            val r = ((pixel shr 16) and 0xFF) / 255f
            val g = ((pixel shr 8) and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f
            sum += 0.2126f * r + 0.7152f * g + 0.0722f * b
        }
        return (sum / pixels.size).coerceIn(0f, 1f)
    }

    private companion object {
        const val DEFAULT_CACHE_SIZE = 8
        const val THUMBNAIL_PX = 64
        const val OPAQUE_MASK = -0x1000000
    }
}

private fun ImageSource.cacheKey(): String = when (this) {
    is ImageSource.LocalFile -> "local:" + relativePath
    is ImageSource.SafUri -> "saf:" + uri
    is ImageSource.BuiltIn -> "builtin:" + assetName
}
