// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.photo.session.MarkupGeometry
import com.saki.linkdeck.feature.photo.session.MarkupLayer
import com.saki.linkdeck.feature.photo.session.MosaicMode
import com.saki.linkdeck.feature.photo.session.ShapeKind

/** 标记工具。 */
enum class MarkupTool(val label: String) {
    Browse("浏览"),
    Brush("涂鸦"),
    Text("文字"),
    Shape("形状"),
    Mosaic("马赛克")
}

/** 画笔 / 文字 / 形状可选颜色（ARGB）。 */
val MARKUP_PALETTE: List<Pair<String, Int>> = listOf(
    "红" to 0xFFFF3B30.toInt(),
    "橙" to 0xFFFF9500.toInt(),
    "黄" to 0xFFFFCC00.toInt(),
    "绿" to 0xFF34C759.toInt(),
    "青" to 0xFF00C7BE.toInt(),
    "蓝" to 0xFF007AFF.toInt(),
    "紫" to 0xFFAF52DE.toInt(),
    "白" to 0xFFFFFFFF.toInt(),
    "黑" to 0xFF000000.toInt()
)

/** 系统字体族名（不内置字体文件）。 */
val MARKUP_FONTS: List<Pair<String, String>> = listOf(
    "黑体" to MarkupLayer.FONT_SANS,
    "宋体" to MarkupLayer.FONT_SERIF,
    "等宽" to MarkupLayer.FONT_MONO
)

/** 标记工具状态：当前工具与各项参数（全部归一化到 0..1）。 */
@Stable
class MarkupToolState {
    var tool by mutableStateOf(MarkupTool.Browse)
    var color by mutableStateOf(MARKUP_PALETTE[0].second)
    var stroke by mutableStateOf(0.008f)
    var opacity by mutableStateOf(1f)
    var text by mutableStateOf("文字")
    var fontSize by mutableStateOf(0.06f)
    var bold by mutableStateOf(false)
    var family by mutableStateOf(MarkupLayer.FONT_SANS)
    var shape by mutableStateOf(ShapeKind.Line)
    var filled by mutableStateOf(false)
    var mosaicMode by mutableStateOf(MosaicMode.Pixelate)
    var strength by mutableStateOf(0.5f)
}

/** 正在进行中的笔画草稿（像素坐标，仅用于叠加层预览）。 */
@Stable
class MarkupDraft {
    var active by mutableStateOf(false)
    var start by mutableStateOf(Offset.Zero)
    var current by mutableStateOf(Offset.Zero)
    var points by mutableStateOf<List<Offset>>(emptyList())

    fun begin(offset: Offset) {
        start = offset
        current = offset
        points = listOf(offset)
        active = true
    }

    fun extend(offset: Offset) {
        current = offset
        points = points + offset
    }

    fun end() {
        active = false
        points = emptyList()
    }
}

/** 把草稿换算成归一化的标记层；尺寸非法或内容为空时返回 null。 */
fun buildMarkupLayer(tool: MarkupToolState, draft: MarkupDraft, width: Float, height: Float): MarkupLayer? {
    if (width <= 0f || height <= 0f) return null
    return when (tool.tool) {
        MarkupTool.Brush -> {
            val points = draft.points.map { p -> MarkupGeometry.point(p.x / width, p.y / height) }
            if (points.isEmpty()) {
                null
            } else {
                MarkupLayer.Stroke(
                    points = points,
                    color = tool.color,
                    stroke = tool.stroke,
                    opacity = tool.opacity
                )
            }
        }
        MarkupTool.Shape -> MarkupLayer.Shape(
            kind = tool.shape,
            x0 = MarkupGeometry.clamp01(draft.start.x / width),
            y0 = MarkupGeometry.clamp01(draft.start.y / height),
            x1 = MarkupGeometry.clamp01(draft.current.x / width),
            y1 = MarkupGeometry.clamp01(draft.current.y / height),
            color = tool.color,
            stroke = tool.stroke,
            opacity = tool.opacity,
            filled = tool.filled
        )
        MarkupTool.Mosaic -> {
            val rect = MarkupGeometry.rectOf(
                MarkupGeometry.clamp01(draft.start.x / width),
                MarkupGeometry.clamp01(draft.start.y / height),
                MarkupGeometry.clamp01(draft.current.x / width),
                MarkupGeometry.clamp01(draft.current.y / height)
            )
            if (rect.isEmpty) {
                null
            } else {
                MarkupLayer.Mosaic(rect = rect, mode = tool.mosaicMode, strength = tool.strength)
            }
        }
        MarkupTool.Text -> {
            val text = tool.text.trim()
            if (text.isEmpty()) {
                null
            } else {
                MarkupLayer.Text(
                    text = text,
                    x = MarkupGeometry.clamp01(draft.start.x / width),
                    y = MarkupGeometry.clamp01(draft.start.y / height),
                    size = tool.fontSize,
                    family = tool.family,
                    bold = tool.bold,
                    color = tool.color,
                    opacity = tool.opacity
                )
            }
        }
        MarkupTool.Browse -> null
    }
}

/** 步进器：label + 减 / 当前值 / 加，风格与第一片的 chip 一致。 */
@Composable
fun PhotoStepper(
    label: String,
    value: String,
    enabled: Boolean = true,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(64.dp)
        )
        PhotoChip(text = "－", selected = false) { if (enabled) onMinus() }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(56.dp)
        )
        PhotoChip(text = "＋", selected = false) { if (enabled) onPlus() }
    }
}
