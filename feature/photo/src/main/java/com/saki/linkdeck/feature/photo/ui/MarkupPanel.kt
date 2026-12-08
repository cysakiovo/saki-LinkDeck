// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.photo.session.MosaicMode
import com.saki.linkdeck.feature.photo.session.PhotoOp
import com.saki.linkdeck.feature.photo.session.ShapeKind
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val ARROW_HEAD_RADIANS = 0.45f
private const val MIN_STROKE = 0.002f
private const val MAX_STROKE = 0.05f
private const val MIN_OPACITY = 0.1f
private const val MIN_FONT_SIZE = 0.02f
private const val MAX_FONT_SIZE = 0.2f
private const val MIN_STRENGTH = 0.1f

private fun markupPercent(value: Float): String = (value * 100f).toInt().toString() + "%"

/**
 * 标记面板：工具选择、画笔 / 文字 / 形状 / 马赛克参数，以及标记图层列表（调顺序 / 删除）。
 *
 * 落笔后的标记都记成可重放的 op；本面板只改工具状态，不直接碰位图。
 */
@Composable
fun MarkupPanel(
    tool: MarkupToolState,
    layers: List<PhotoOp.Markup>,
    busy: Boolean,
    onRemove: (Long) -> Unit,
    onMove: (Long, Int) -> Unit
) {
    val current = tool.tool
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MarkupTool.entries.forEach { item ->
                PhotoChip(text = item.label, selected = current == item) { tool.tool = item }
            }
        }
        if (current == MarkupTool.Brush || current == MarkupTool.Text || current == MarkupTool.Shape) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MARKUP_PALETTE.forEach { entry ->
                    PhotoChip(text = entry.first, selected = tool.color == entry.second) {
                        tool.color = entry.second
                    }
                }
            }
        }
        when (current) {
            MarkupTool.Browse -> {
                Text(
                    text = "选一个工具后在图片上拖动；标记会作为图层记入操作日志，可撤销 / 重做",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            MarkupTool.Brush -> {
                PhotoStepper(
                    label = "线宽",
                    value = markupPercent(tool.stroke),
                    onMinus = { tool.stroke = (tool.stroke - 0.002f).coerceIn(MIN_STROKE, MAX_STROKE) },
                    onPlus = { tool.stroke = (tool.stroke + 0.002f).coerceIn(MIN_STROKE, MAX_STROKE) }
                )
                PhotoStepper(
                    label = "透明度",
                    value = markupPercent(tool.opacity),
                    onMinus = { tool.opacity = (tool.opacity - 0.1f).coerceIn(MIN_OPACITY, 1f) },
                    onPlus = { tool.opacity = (tool.opacity + 0.1f).coerceIn(MIN_OPACITY, 1f) }
                )
                Text(text = "在图片上拖动涂鸦，松手落笔", style = MaterialTheme.typography.bodyMedium)
            }
            MarkupTool.Text -> {
                OutlinedTextField(
                    value = tool.text,
                    onValueChange = { value -> tool.text = value },
                    label = { Text("文字内容") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PhotoStepper(
                    label = "字号",
                    value = markupPercent(tool.fontSize),
                    onMinus = { tool.fontSize = (tool.fontSize - 0.01f).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE) },
                    onPlus = { tool.fontSize = (tool.fontSize + 0.01f).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MARKUP_FONTS.forEach { entry ->
                        PhotoChip(text = entry.first, selected = tool.family == entry.second) {
                            tool.family = entry.second
                        }
                    }
                    PhotoChip(text = "加粗", selected = tool.bold) { tool.bold = !tool.bold }
                }
                Text(text = "在图片上点一下放置文字（系统字体）", style = MaterialTheme.typography.bodyMedium)
            }
            MarkupTool.Shape -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShapeKind.entries.forEach { kind ->
                        PhotoChip(text = kind.label, selected = tool.shape == kind) { tool.shape = kind }
                    }
                    PhotoChip(text = "填充", selected = tool.filled) { tool.filled = !tool.filled }
                }
                PhotoStepper(
                    label = "线宽",
                    value = markupPercent(tool.stroke),
                    onMinus = { tool.stroke = (tool.stroke - 0.002f).coerceIn(MIN_STROKE, MAX_STROKE) },
                    onPlus = { tool.stroke = (tool.stroke + 0.002f).coerceIn(MIN_STROKE, MAX_STROKE) }
                )
                PhotoStepper(
                    label = "透明度",
                    value = markupPercent(tool.opacity),
                    onMinus = { tool.opacity = (tool.opacity - 0.1f).coerceIn(MIN_OPACITY, 1f) },
                    onPlus = { tool.opacity = (tool.opacity + 0.1f).coerceIn(MIN_OPACITY, 1f) }
                )
            }
            MarkupTool.Mosaic -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MosaicMode.entries.forEach { mode ->
                        PhotoChip(text = mode.label, selected = tool.mosaicMode == mode) {
                            tool.mosaicMode = mode
                        }
                    }
                }
                PhotoStepper(
                    label = "强度",
                    value = markupPercent(tool.strength),
                    onMinus = { tool.strength = (tool.strength - 0.1f).coerceIn(MIN_STRENGTH, 1f) },
                    onPlus = { tool.strength = (tool.strength + 0.1f).coerceIn(MIN_STRENGTH, 1f) }
                )
                Text(text = "在图片上拖出一个矩形区域", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(
            text = if (layers.isEmpty()) "标记图层：还没有" else "标记图层（" + layers.size + "，自上而下依次叠加）",
            style = MaterialTheme.typography.labelLarge
        )
        layers.forEachIndexed { index, item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = (index + 1).toString() + ". " + item.layer.label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                PhotoChip(text = "↑", selected = false) {
                    if (!busy && index > 0) onMove(item.id, -1)
                }
                PhotoChip(text = "↓", selected = false) {
                    if (!busy && index < layers.size - 1) onMove(item.id, 1)
                }
                PhotoChip(text = "删", selected = false) {
                    if (!busy) onRemove(item.id)
                }
            }
        }
    }
}

/** 进行中笔画的叠加预览（像素坐标，与 [MarkupRenderer] 的落笔效果保持一致的几何）。 */
@Composable
fun MarkupOverlay(
    tool: MarkupToolState,
    draft: MarkupDraft,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (!draft.active) return@Canvas
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val color = Color(tool.color).copy(alpha = tool.opacity)
        val strokePx = (tool.stroke * min(width, height)).coerceAtLeast(1f)
        val start = draft.start
        val end = draft.current
        when (tool.tool) {
            MarkupTool.Brush -> {
                val points = draft.points
                if (points.size <= 1) {
                    drawCircle(color = color, radius = strokePx / 2f, center = start)
                } else {
                    val path = Path()
                    path.moveTo(points[0].x, points[0].y)
                    for (i in 1 until points.size) {
                        path.lineTo(points[i].x, points[i].y)
                    }
                    drawPath(path = path, color = color, style = Stroke(width = strokePx, cap = StrokeCap.Round))
                }
            }
            MarkupTool.Shape -> {
                val topLeft = Offset(min(start.x, end.x), min(start.y, end.y))
                val boxSize = Size(abs(end.x - start.x), abs(end.y - start.y))
                val style: DrawStyle = if (tool.filled) Fill else Stroke(width = strokePx)
                when (tool.shape) {
                    ShapeKind.Line -> {
                        drawLine(color = color, start = start, end = end, strokeWidth = strokePx)
                    }
                    ShapeKind.Rect -> {
                        drawRect(color = color, topLeft = topLeft, size = boxSize, style = style)
                    }
                    ShapeKind.Circle -> {
                        drawOval(color = color, topLeft = topLeft, size = boxSize, style = style)
                    }
                    ShapeKind.Arrow -> {
                        val angle = atan2(end.y - start.y, end.x - start.x)
                        val head = (strokePx * 4f).coerceAtLeast(6f)
                        val left = Offset(
                            end.x - head * cos(angle - ARROW_HEAD_RADIANS),
                            end.y - head * sin(angle - ARROW_HEAD_RADIANS)
                        )
                        val right = Offset(
                            end.x - head * cos(angle + ARROW_HEAD_RADIANS),
                            end.y - head * sin(angle + ARROW_HEAD_RADIANS)
                        )
                        drawLine(color = color, start = start, end = end, strokeWidth = strokePx)
                        drawLine(color = color, start = end, end = left, strokeWidth = strokePx)
                        drawLine(color = color, start = end, end = right, strokeWidth = strokePx)
                    }
                }
            }
            MarkupTool.Mosaic -> {
                val topLeft = Offset(min(start.x, end.x), min(start.y, end.y))
                val boxSize = Size(abs(end.x - start.x), abs(end.y - start.y))
                drawRect(color = Color.White, topLeft = topLeft, size = boxSize, style = Stroke(width = 2f))
            }
            MarkupTool.Text -> Unit
            MarkupTool.Browse -> Unit
        }
    }
}
