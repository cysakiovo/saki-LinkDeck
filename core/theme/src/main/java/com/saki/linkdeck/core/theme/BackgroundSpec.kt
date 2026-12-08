// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 背景描述（docs/ADR-theme-background.md §2.2）。
 */
@Immutable
sealed interface BackgroundSpec {

    @Immutable
    data class Solid(val color: Color) : BackgroundSpec

    @Immutable
    data class Gradient(
        val colors: List<Color>,
        val angleDeg: Float = 135f,
    ) : BackgroundSpec

    @Immutable
    data class Image(
        val source: ImageSource,
        val blurRadius: Dp = 0.dp,
        val dim: Float = 0f,
        val brightness: Float = 0f,
        val saturation: Float = 0f,
        val scale: Float = 1f,
        val focusX: Float = 0.5f,
        val focusY: Float = 0.5f,
    ) : BackgroundSpec

    companion object {
        const val SCHEMA_VERSION = 1
        val DEFAULT_SOLID = Color(0xFF101418)
        val PRESETS: List<Gradient> = listOf(
            Gradient(listOf(Color(0xFF1B2A49), Color(0xFF3A6073))),
            Gradient(listOf(Color(0xFF2C3E50), Color(0xFF4CA1AF))),
            Gradient(listOf(Color(0xFF232526), Color(0xFF414345))),
            Gradient(listOf(Color(0xFF3A1C71), Color(0xFFD76D77), Color(0xFFAF85))),
            Gradient(listOf(Color(0xFF134E5E), Color(0xFF71B280))),
            Gradient(listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))),
        )
    }
}

/**
 * 背景图片来源（docs/ADR-theme-background.md §2.2）。
 */
@Immutable
sealed interface ImageSource {

    /** filesDir/theme/bg/<relativePath> 下的应用私有文件。 */
    @Immutable
    data class LocalFile(val relativePath: String) : ImageSource

    /** 已 takePersistableUriPermission 的 SAF Uri。 */
    @Immutable
    data class SafUri(val uri: String) : ImageSource

    /** assets/wallpapers/<assetName>。M1 未随包提供内置壁纸。 */
    @Immutable
    data class BuiltIn(val assetName: String) : ImageSource
}
