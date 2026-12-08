// Modified by saki-LinkDeck, 2026-12-08: 新增自绘弹幕层
package com.saki.linkdeck.feature.live.danmaku

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val DURATION_MS = 8_000L

/**
 * 自绘弹幕层：Canvas + 文本测量，按帧推进。
 * 只消费 [DanmakuLine]，同时在屏条数受 [maxOnScreen] 限制。
 */
@Composable
fun DanmakuLayer(
    lines: List<DanmakuLine>,
    opacity: Float,
    maxOnScreen: Int,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val current = rememberUpdatedState(lines)
    val starts = remember { mutableStateMapOf<Long, Long>() }
    var frameTime by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { now ->
                frameTime = now
                val latest = current.value
                val ids = latest.map { it.id }.toSet()
                starts.keys.retainAll { it in ids }
                for (line in latest) {
                    if (!starts.containsKey(line.id)) starts[line.id] = now
                }
            }
        }
    }
    val visible = lines.takeLast(maxOnScreen.coerceAtLeast(1))
    val style = remember { TextStyle(fontSize = 15.sp) }
    Canvas(modifier) {
        if (visible.isEmpty()) return@Canvas
        val laneHeight = 30.dp.toPx()
        val lanes = (size.height / laneHeight).toInt().coerceAtLeast(1)
        val travel = size.width + 800f
        val alpha = opacity.coerceIn(0f, 1f)
        visible.forEachIndexed { index, line ->
            val start = starts[line.id] ?: frameTime
            val elapsed = (frameTime - start).coerceAtLeast(0L)
            if (elapsed >= DURATION_MS) return@forEachIndexed
            val text = if (line.highlight) "【${line.text}】" else line.text
            val layout = measurer.measure(
                AnnotatedString(text),
                style = style.copy(color = Color(line.colorArgb)),
            )
            val progress = elapsed.toFloat() / DURATION_MS.toFloat()
            val x = size.width - travel * progress + (index % 3) * 48f
            val y = (index % lanes) * laneHeight
            drawText(layout, topLeft = Offset(x, y), alpha = alpha)
        }
    }
}
