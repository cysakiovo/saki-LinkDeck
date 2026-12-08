// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.photo.background.BackgroundImageParams

/**
 * 「设为 App 背景」的参数确认框。
 * 默认值与个性化页（BackgroundSpec.Image 的默认值）一致：模糊 0dp / 压暗 0 / 亮度 0 / 饱和度 0。
 * 预览用 Compose 侧的模糊 + 颜色矩阵 + 黑色遮罩即时呈现（不改动位图）。
 */
@Composable
fun BackgroundParamsDialog(
    preview: ImageBitmap?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (BackgroundImageParams) -> Unit
) {
    var blurValue by remember { mutableStateOf(0f) }
    var dimValue by remember { mutableStateOf(0f) }
    var brightnessValue by remember { mutableStateOf(0f) }
    var saturationValue by remember { mutableStateOf(0f) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("设为 App 背景") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "当前图片（含已应用的操作）会导出为 JPEG（最长边 4096）并登记为 App 背景。",
                    style = MaterialTheme.typography.bodySmall
                )
                if (preview != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = preview,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            colorFilter = previewFilter(brightnessValue, saturationValue),
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(blurValue.dp)
                        )
                        if (dimValue > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = dimValue.coerceIn(0f, 1f)))
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                ParamSlider(
                    label = "模糊半径",
                    value = blurValue,
                    range = 0f..40f,
                    valueText = blurValue.toInt().toString() + "dp"
                ) { blurValue = it }
                ParamSlider(
                    label = "压暗",
                    value = dimValue,
                    range = 0f..1f,
                    valueText = (dimValue * 100).toInt().toString() + "%"
                ) { dimValue = it }
                ParamSlider(
                    label = "亮度",
                    value = brightnessValue,
                    range = -0.5f..0.5f,
                    valueText = (brightnessValue * 100).toInt().toString() + "%"
                ) { brightnessValue = it }
                ParamSlider(
                    label = "饱和度",
                    value = saturationValue,
                    range = -0.5f..0.5f,
                    valueText = (saturationValue * 100).toInt().toString() + "%"
                ) { saturationValue = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    onConfirm(
                        BackgroundImageParams(
                            blurRadius = blurValue.dp,
                            dim = dimValue,
                            brightness = brightnessValue,
                            saturation = saturationValue
                        )
                    )
                }
            ) { Text("应用") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun ParamSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            Text(text = valueText, style = MaterialTheme.typography.labelMedium)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

/** 与主题背景渲染同口径：亮度 ±50% 平移、饱和度 ±50% 矩阵；两者都为 0 时不挂滤镜。 */
private fun previewFilter(brightness: Float, saturation: Float): ColorFilter? {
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
        0f, 0f, 0f, 1f, 0f
    )
    values[4] += translate
    values[9] += translate
    values[14] += translate
    return ColorFilter.colorMatrix(ColorMatrix(values))
}
