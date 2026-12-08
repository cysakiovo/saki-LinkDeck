// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.photo.picker.ColorPickerMath
import com.saki.linkdeck.feature.photo.picker.PickedColor

/**
 * B04 取色面板：显示当前取到的颜色（HEX / RGB / HSV，可复制）、最近取色记录，
 * 以及「用此颜色设为 App 背景纯色」。取色本身不是破坏性操作，不进操作日志。
 */
@Composable
fun ColorPickerPanel(
    picked: PickedColor?,
    history: List<PickedColor>,
    busy: Boolean,
    onCopy: (String) -> Unit,
    onSelectHistory: (PickedColor) -> Unit,
    onApplySolid: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "在预览图上点按或拖动取色，长按取 3×3 均值",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (picked == null) {
            Text(text = "还没有取色", style = MaterialTheme.typography.bodyMedium)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(picked.r, picked.g, picked.b))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    ColorValueRow("HEX", ColorPickerMath.hex(picked), onCopy)
                    ColorValueRow("RGB", ColorPickerMath.rgbText(picked), onCopy)
                    ColorValueRow("HSV", ColorPickerMath.hsvText(picked), onCopy)
                }
            }
        }
        if (history.isNotEmpty()) {
            Text(text = "最近取色", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                history.take(ColorPickerMath.HISTORY_LIMIT).forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(color.r, color.g, color.b))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                            .clickable { onSelectHistory(color) }
                    )
                }
            }
        }
        PhotoChip(
            text = "用此颜色设为 App 背景纯色",
            enabled = picked != null && !busy,
            onClick = onApplySolid
        )
    }
}

@Composable
private fun ColorValueRow(label: String, value: String, onCopy: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = { onCopy(value) }) { Text("复制") }
    }
}
