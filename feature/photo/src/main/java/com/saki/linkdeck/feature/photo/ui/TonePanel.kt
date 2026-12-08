// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.photo.session.AdjustParams
import com.saki.linkdeck.feature.photo.session.FilterPreset
import com.saki.linkdeck.feature.photo.session.PhotoOp
import com.saki.linkdeck.feature.photo.session.ToneSpec

private class ToneParam(
    val label: String,
    val step: Float,
    val degrees: Boolean,
    val get: (AdjustParams) -> Float,
    val set: (AdjustParams, Float) -> AdjustParams
)

private val TONE_PARAMS: List<ToneParam> = listOf(
    ToneParam("亮度", 0.05f, false, { p -> p.brightness }, { p, v -> p.copy(brightness = v) }),
    ToneParam("对比度", 0.05f, false, { p -> p.contrast }, { p, v -> p.copy(contrast = v) }),
    ToneParam("饱和度", 0.05f, false, { p -> p.saturation }, { p, v -> p.copy(saturation = v) }),
    ToneParam("色相", 5f, true, { p -> p.hue }, { p, v -> p.copy(hue = v) }),
    ToneParam("曝光", 0.05f, false, { p -> p.exposure }, { p, v -> p.copy(exposure = v) }),
    ToneParam("色温", 0.05f, false, { p -> p.temperature }, { p, v -> p.copy(temperature = v) }),
    ToneParam("色调", 0.05f, false, { p -> p.tint }, { p, v -> p.copy(tint = v) })
)

private fun percent(value: Float): String = (value * 100f).toInt().toString() + "%"

/**
 * 调色与滤镜链面板：新增步骤、逐项开关 / 调参 / 调顺序 / 删除。
 *
 * 所有操作都只是往操作日志里追加可重放的 op，不保存位图快照。
 */
@Composable
fun TonePanel(
    steps: List<PhotoOp.Tone>,
    busy: Boolean,
    onAdd: (ToneSpec) -> Unit,
    onUpdate: (Long, ToneSpec?, Boolean?) -> Unit,
    onRemove: (Long) -> Unit,
    onMove: (Long, Int) -> Unit
) {
    var expanded by remember { mutableStateOf<Long?>(null) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = if (steps.isEmpty()) {
                "滤镜链：还没有步骤，先加一个"
            } else {
                "滤镜链（" + steps.size + " 步，自上而下依次生效）"
            },
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PhotoChip(text = "＋基础调色", selected = false) {
                if (!busy) onAdd(ToneSpec.Adjust(AdjustParams.Neutral))
            }
            FilterPreset.entries.forEach { preset ->
                PhotoChip(text = "＋" + preset.label, selected = false) {
                    if (!busy) onAdd(ToneSpec.Preset(preset, 1f))
                }
            }
        }
        steps.forEachIndexed { index, step ->
            val isExpanded = expanded == step.id
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = (index + 1).toString() + ". " + step.spec.label +
                            (if (step.enabled) "" else "（关）"),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    PhotoChip(text = if (isExpanded) "收起" else "调参", selected = isExpanded) {
                        expanded = if (isExpanded) null else step.id
                    }
                    PhotoChip(text = if (step.enabled) "关" else "开", selected = false) {
                        if (!busy) onUpdate(step.id, null, !step.enabled)
                    }
                    PhotoChip(text = "↑", selected = false) {
                        if (!busy && index > 0) onMove(step.id, -1)
                    }
                    PhotoChip(text = "↓", selected = false) {
                        if (!busy && index < steps.size - 1) onMove(step.id, 1)
                    }
                    PhotoChip(text = "删", selected = false) {
                        if (!busy) {
                            if (expanded == step.id) expanded = null
                            onRemove(step.id)
                        }
                    }
                }
                if (isExpanded) {
                    when (val spec = step.spec) {
                        is ToneSpec.Adjust -> {
                            TONE_PARAMS.forEach { param ->
                                val value = param.get(spec.params)
                                PhotoStepper(
                                    label = param.label,
                                    value = if (param.degrees) {
                                        value.toInt().toString() + "°"
                                    } else {
                                        percent(value)
                                    },
                                    enabled = !busy,
                                    onMinus = {
                                        onUpdate(
                                            step.id,
                                            ToneSpec.Adjust(param.set(spec.params, value - param.step).clamped()),
                                            null
                                        )
                                    },
                                    onPlus = {
                                        onUpdate(
                                            step.id,
                                            ToneSpec.Adjust(param.set(spec.params, value + param.step).clamped()),
                                            null
                                        )
                                    }
                                )
                            }
                        }
                        is ToneSpec.Preset -> {
                            val intensity = spec.intensity
                            PhotoStepper(
                                label = "强度",
                                value = percent(intensity),
                                enabled = !busy,
                                onMinus = {
                                    onUpdate(
                                        step.id,
                                        ToneSpec.Preset(spec.filter, (intensity - 0.1f).coerceIn(0f, 1f)),
                                        null
                                    )
                                },
                                onPlus = {
                                    onUpdate(
                                        step.id,
                                        ToneSpec.Preset(spec.filter, (intensity + 0.1f).coerceIn(0f, 1f)),
                                        null
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
