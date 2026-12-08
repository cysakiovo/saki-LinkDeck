// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.tools.media.core.ColorSpec
import com.saki.linkdeck.feature.tools.media.core.EditSpec
import com.saki.linkdeck.feature.tools.media.core.ExportDecision
import com.saki.linkdeck.feature.tools.media.core.ExportItem
import com.saki.linkdeck.feature.tools.media.core.ExportItemInput
import com.saki.linkdeck.feature.tools.media.core.ExportPathDecider
import com.saki.linkdeck.feature.tools.media.core.ExportRequest
import com.saki.linkdeck.feature.tools.media.core.GeometryMath
import com.saki.linkdeck.feature.tools.media.core.MediaCollection
import com.saki.linkdeck.feature.tools.media.core.MediaProbe
import com.saki.linkdeck.feature.tools.media.core.MediaSourceInfo
import com.saki.linkdeck.feature.tools.media.core.MediaToolEngine
import com.saki.linkdeck.feature.tools.media.core.MediaToolErrors
import com.saki.linkdeck.feature.tools.media.core.OutputTarget
import com.saki.linkdeck.feature.tools.media.core.WatermarkPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 单文件编辑类工具（A01–A05、A07、A09、A10）共用的控件开关。 */
enum class MediaControl {
    TRIM,
    EXACT_TRIM,
    CROP,
    ROTATE_FLIP,
    TARGET_HEIGHT,
    COLOR,
    SPEED,
    VOLUME,
    MUTE,
    WATERMARK,
}

data class EditToolConfig(
    val title: String,
    val summary: String,
    val controls: List<MediaControl> = emptyList(),
    val outputMimeType: String = "video/mp4",
    val outputSuffix: String = ".mp4",
    val collection: MediaCollection = MediaCollection.MOVIES,
    val baseSpec: EditSpec = EditSpec.DEFAULT,
    val notes: List<String> = emptyList(),
)

private fun buildOutputName(prefix: String, suffix: String): String {
    val withoutExt = prefix.substringBeforeLast('.', prefix)
    val clean = withoutExt.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' }.take(32)
    val stem = if (clean.isBlank()) "media" else clean
    return "LinkDeck-" + stem + "-" + System.currentTimeMillis().toString() + suffix
}

private fun positionLabel(position: WatermarkPosition): String = when (position) {
    WatermarkPosition.TOP_LEFT -> "左上"
    WatermarkPosition.TOP_RIGHT -> "右上"
    WatermarkPosition.BOTTOM_LEFT -> "左下"
    WatermarkPosition.BOTTOM_RIGHT -> "右下"
    WatermarkPosition.CENTER -> "居中"
}

@Composable
fun EditToolPage(config: EditToolConfig, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { MediaToolEngine(context.applicationContext) }
    val run = remember { ToolRunState() }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("") }
    var sourceInfo by remember { mutableStateOf<MediaSourceInfo?>(null) }
    var probing by remember { mutableStateOf(false) }
    var spec by remember { mutableStateOf(config.baseSpec) }
    var safUri by remember { mutableStateOf<Uri?>(null) }
    var useSaf by remember { mutableStateOf(false) }

    val visualPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            sourceUri = uri
            spec = config.baseSpec
            run.reset()
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            sourceUri = uri
            spec = config.baseSpec
            run.reset()
        }
    }
    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(config.outputMimeType),
    ) { uri: Uri? ->
        if (uri != null) {
            safUri = uri
            useSaf = true
        }
    }

    LaunchedEffect(sourceUri) {
        val uri = sourceUri ?: return@LaunchedEffect
        probing = true
        sourceName = withContext(Dispatchers.IO) { MediaProbe.queryDisplayName(context, uri) }
        sourceInfo = withContext(Dispatchers.IO) { MediaProbe.probe(context, uri) }
        probing = false
    }

    DisposableEffect(engine) {
        onDispose { engine.cancel() }
    }

    val decision = remember(spec, sourceInfo, config.outputMimeType) {
        ExportPathDecider.decide(listOf(ExportItemInput(spec, sourceInfo)), config.outputMimeType)
    }
    val saf = safUri
    val outputTarget: OutputTarget = if (useSaf && saf != null) {
        OutputTarget.SafTarget(saf)
    } else {
        OutputTarget.MediaStoreTarget(config.collection)
    }

    MediaToolScaffold(title = config.title, onBack = onBack) { innerPadding ->
        AdaptiveToolBody(
            innerPadding = innerPadding,
            status = {
                SourceCard(
                    name = sourceName,
                    info = sourceInfo,
                    probing = probing,
                    onPickVisual = {
                        visualPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                        )
                    },
                    onPickDocument = { documentPicker.launch(arrayOf("video/*", "audio/*")) },
                )
                DecisionCard(decision = decision)
                OutputCard(
                    target = outputTarget,
                    onCreateDocument = { createDocument.launch(buildOutputName(sourceName, config.outputSuffix)) },
                    onResetMediaStore = { useSaf = false },
                )
                if (run.running) {
                    ProgressPanel(
                        progress = run.progress,
                        indeterminate = false,
                        onCancel = { engine.cancel() },
                    )
                }
                val error = run.error
                if (error != null) {
                    ErrorPanel(message = error, onDismiss = { run.error = null })
                }
                val message = run.message
                if (message != null) {
                    ResultPanel(message = message)
                }
            },
            controls = {
                if (config.notes.isNotEmpty()) {
                    SectionCard(title = "说明") {
                        config.notes.forEach { note -> InfoText(text = note) }
                    }
                }
                if (MediaControl.TRIM in config.controls) {
                    TrimControls(
                        durationMs = sourceInfo?.durationMs ?: 0L,
                        spec = spec,
                        showExactTrim = MediaControl.EXACT_TRIM in config.controls,
                        onChange = { spec = it },
                    )
                }
                if (MediaControl.CROP in config.controls) {
                    CropControls(spec = spec, onChange = { spec = it })
                }
                if (MediaControl.ROTATE_FLIP in config.controls || MediaControl.TARGET_HEIGHT in config.controls) {
                    TransformControls(
                        spec = spec,
                        showRotation = MediaControl.ROTATE_FLIP in config.controls,
                        showTargetHeight = MediaControl.TARGET_HEIGHT in config.controls,
                        onChange = { spec = it },
                    )
                }
                if (MediaControl.COLOR in config.controls) {
                    ColorControls(spec = spec, onChange = { spec = it })
                }
                if (MediaControl.SPEED in config.controls || MediaControl.VOLUME in config.controls || MediaControl.MUTE in config.controls) {
                    SpeedControls(
                        spec = spec,
                        showSpeed = MediaControl.SPEED in config.controls,
                        showVolume = MediaControl.VOLUME in config.controls,
                        showMute = MediaControl.MUTE in config.controls,
                        onChange = { spec = it },
                    )
                }
                if (MediaControl.WATERMARK in config.controls) {
                    WatermarkControls(spec = spec, onChange = { spec = it })
                }
                PrimaryAction(
                    text = if (run.running) "正在导出…" else "开始导出",
                    enabled = sourceUri != null && !run.running,
                    onClick = {
                        val uri = sourceUri
                        if (uri != null) {
                            run.reset()
                            run.running = true
                            scope.launch {
                                try {
                                    val outcome = engine.export(
                                        ExportRequest(
                                            items = listOf(ExportItem(uri, spec, sourceInfo)),
                                            target = outputTarget,
                                            displayName = buildOutputName(sourceName, config.outputSuffix),
                                            mimeType = config.outputMimeType,
                                        ),
                                    ) { progress -> run.progress = progress }
                                    run.message = outcome.conversionSummary()
                                } catch (t: Throwable) {
                                    run.error = MediaToolErrors.fromThrowable(t).userMessage
                                } finally {
                                    run.running = false
                                }
                            }
                        }
                    },
                )
            },
        )
    }
}

@Composable
internal fun SourceCard(
    name: String,
    info: MediaSourceInfo?,
    probing: Boolean,
    onPickVisual: () -> Unit,
    onPickDocument: () -> Unit,
) {
    SectionCard(title = "输入") {
        if (name.isBlank()) {
            EmptyHint(text = "还没有选择文件")
        } else {
            KeyValueRow(key = "文件", value = name)
            val source = info
            if (probing) {
                InfoText(text = "正在读取媒体信息…")
            } else if (source == null) {
                InfoText(text = "读取不到媒体信息，导出将按重编码处理。")
            } else {
                KeyValueRow(key = "容器", value = source.container.displayName)
                KeyValueRow(key = "时长", value = formatDuration(source.durationMs))
                if (source.width > 0 && source.height > 0) {
                    KeyValueRow(key = "分辨率", value = source.width.toString() + " × " + source.height.toString())
                }
                val videoMime = source.videoMime
                if (videoMime != null) {
                    KeyValueRow(key = "视频", value = videoMime)
                }
                val audioMime = source.audioMime
                if (audioMime != null) {
                    KeyValueRow(key = "音频", value = audioMime)
                }
                KeyValueRow(key = "大小", value = formatBytes(source.fileSizeBytes))
            }
        }
        PrimaryAction(text = "从相册选择视频", enabled = !probing, onClick = onPickVisual)
        SecondaryAction(text = "用文件管理器选择", enabled = !probing, onClick = onPickDocument)
    }
}

@Composable
private fun DecisionCard(decision: ExportDecision) {
    SectionCard(title = "导出路径") {
        KeyValueRow(key = "计划", value = if (decision.isRemux) "无损转封装（remux）" else "重编码")
        decision.reasons.forEach { reason -> InfoText(text = "· " + reason) }
        InfoText(
            text = if (decision.trimLossless) {
                "裁剪尽量无损：优先 MP4 edit list / 关键帧对齐。"
            } else {
                "裁剪按逐帧精确处理。"
            },
        )
    }
}

@Composable
private fun OutputCard(
    target: OutputTarget,
    onCreateDocument: () -> Unit,
    onResetMediaStore: () -> Unit,
) {
    SectionCard(title = "输出") {
        val text = when (target) {
            is OutputTarget.MediaStoreTarget -> "媒体库：" + target.collection.relativePath
            is OutputTarget.SafTarget -> "自定义位置（SAF）"
        }
        KeyValueRow(key = "位置", value = text)
        SecondaryAction(text = "另存为（SAF）", onClick = onCreateDocument)
        if (target is OutputTarget.SafTarget) {
            SecondaryAction(text = "改回媒体库默认目录", onClick = onResetMediaStore)
        }
    }
}

@Composable
private fun TrimControls(
    durationMs: Long,
    spec: EditSpec,
    showExactTrim: Boolean,
    onChange: (EditSpec) -> Unit,
) {
    SectionCard(title = "时间范围") {
        val maxMs = if (durationMs > 0L) durationMs.toFloat() else 1000f
        val start = spec.timeRange.startMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        val endRaw = spec.timeRange.endMs
        val end = if (endRaw <= 0L) durationMs else endRaw.coerceIn(0L, durationMs.coerceAtLeast(0L))
        LabeledSlider(
            label = "起点",
            value = start.toFloat(),
            valueRange = 0f..maxMs,
            valueText = formatDuration(start),
            enabled = durationMs > 0L,
        ) { value ->
            onChange(spec.copy(timeRange = spec.timeRange.copy(startMs = value.toLong())))
        }
        LabeledSlider(
            label = "终点",
            value = end.toFloat(),
            valueRange = 0f..maxMs,
            valueText = if (endRaw <= 0L && durationMs > 0L) "结尾" else formatDuration(end),
            enabled = durationMs > 0L,
        ) { value ->
            onChange(spec.copy(timeRange = spec.timeRange.copy(endMs = value.toLong())))
        }
        if (showExactTrim) {
            SwitchRow(label = "精确到帧（需要重编码）", checked = spec.exactTrim) { value ->
                onChange(spec.copy(exactTrim = value))
            }
        }
        InfoText(text = "未开启精确裁剪时优先走无损路径。")
    }
}

@Composable
private fun CropControls(spec: EditSpec, onChange: (EditSpec) -> Unit) {
    SectionCard(title = "画面裁切") {
        val crop = spec.crop
        LabeledSlider(
            label = "左边界",
            value = crop.left,
            valueRange = 0f..0.9f,
            valueText = percentText(crop.left),
        ) { value -> onChange(spec.copy(crop = crop.copy(left = value))) }
        LabeledSlider(
            label = "右边界",
            value = crop.right,
            valueRange = 0.1f..1f,
            valueText = percentText(crop.right),
        ) { value -> onChange(spec.copy(crop = crop.copy(right = value))) }
        LabeledSlider(
            label = "上边界",
            value = crop.top,
            valueRange = 0f..0.9f,
            valueText = percentText(crop.top),
        ) { value -> onChange(spec.copy(crop = crop.copy(top = value))) }
        LabeledSlider(
            label = "下边界",
            value = crop.bottom,
            valueRange = 0.1f..1f,
            valueText = percentText(crop.bottom),
        ) { value -> onChange(spec.copy(crop = crop.copy(bottom = value))) }
        SecondaryAction(text = "重置裁切") { onChange(spec.copy(crop = spec.crop.copy(left = 0f, top = 0f, right = 1f, bottom = 1f))) }
    }
}

@Composable
private fun TransformControls(
    spec: EditSpec,
    showRotation: Boolean,
    showTargetHeight: Boolean,
    onChange: (EditSpec) -> Unit,
) {
    SectionCard(title = "旋转 / 翻转 / 缩放") {
        if (showRotation) {
            Text(text = "旋转", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(0, 1, 2, 3).forEach { turns ->
                    FilterChip(
                        selected = spec.rotationQuarterTurns == turns,
                        onClick = { onChange(spec.copy(rotationQuarterTurns = turns)) },
                        label = { Text(text = (turns * 90).toString() + "°") },
                    )
                }
            }
            SwitchRow(label = "水平翻转", checked = spec.flipHorizontal) { value ->
                onChange(spec.copy(flipHorizontal = value))
            }
            SwitchRow(label = "垂直翻转", checked = spec.flipVertical) { value ->
                onChange(spec.copy(flipVertical = value))
            }
        }
        if (showTargetHeight) {
            LabeledSlider(
                label = "目标高度",
                value = spec.targetHeight.toFloat(),
                valueRange = 0f..2160f,
                valueText = if (spec.targetHeight <= 0) "保持原高度" else spec.targetHeight.toString() + " px",
            ) { value ->
                val height = value.roundToInt()
                onChange(spec.copy(targetHeight = if (height < 16) 0 else GeometryMath.even(height)))
            }
            InfoText(text = "宽度按原始宽高比自动计算，并对齐到偶数像素。")
        }
    }
}

@Composable
private fun ColorControls(spec: EditSpec, onChange: (EditSpec) -> Unit) {
    SectionCard(title = "调色") {
        val color = spec.color
        LabeledSlider(
            label = "亮度",
            value = color.brightness,
            valueRange = -1f..1f,
            valueText = twoDecimals(color.brightness),
        ) { value -> onChange(spec.copy(color = color.copy(brightness = round2(value)))) }
        LabeledSlider(
            label = "对比度",
            value = color.contrast,
            valueRange = 0f..2f,
            valueText = twoDecimals(color.contrast),
        ) { value -> onChange(spec.copy(color = color.copy(contrast = round2(value)))) }
        LabeledSlider(
            label = "饱和度",
            value = color.saturation,
            valueRange = 0f..2f,
            valueText = twoDecimals(color.saturation),
        ) { value -> onChange(spec.copy(color = color.copy(saturation = round2(value)))) }
        LabeledSlider(
            label = "色相",
            value = color.hueDegrees,
            valueRange = -180f..180f,
            valueText = color.hueDegrees.roundToInt().toString() + "°",
        ) { value -> onChange(spec.copy(color = color.copy(hueDegrees = value))) }
        SecondaryAction(text = "重置调色") { onChange(spec.copy(color = ColorSpec())) }
    }
}

@Composable
private fun SpeedControls(
    spec: EditSpec,
    showSpeed: Boolean,
    showVolume: Boolean,
    showMute: Boolean,
    onChange: (EditSpec) -> Unit,
) {
    SectionCard(title = "变速与音量") {
        if (showSpeed) {
            LabeledSlider(
                label = "速度",
                value = spec.speed,
                valueRange = 0.25f..4f,
                valueText = twoDecimals(spec.speed) + "x",
            ) { value -> onChange(spec.copy(speed = round2(value))) }
            InfoText(text = "变速会同时处理音高（保持音高），音视频一起重编码。")
        }
        if (showVolume) {
            LabeledSlider(
                label = "音量",
                value = spec.volume,
                valueRange = 0f..2f,
                valueText = twoDecimals(spec.volume) + "x",
            ) { value -> onChange(spec.copy(volume = round2(value))) }
        }
        if (showMute) {
            SwitchRow(label = "静音（移除音轨）", checked = spec.mute) { value ->
                onChange(spec.copy(mute = value))
            }
        }
    }
}

@Composable
private fun WatermarkControls(spec: EditSpec, onChange: (EditSpec) -> Unit) {
    SectionCard(title = "文字水印") {
        val mark = spec.watermark
        OutlinedTextField(
            value = mark.text,
            onValueChange = { value -> onChange(spec.copy(watermark = mark.copy(text = value))) },
            label = { Text(text = "水印文字") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(text = "位置", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(WatermarkPosition.TOP_LEFT, WatermarkPosition.TOP_RIGHT, WatermarkPosition.CENTER).forEach { position ->
                FilterChip(
                    selected = mark.position == position,
                    onClick = { onChange(spec.copy(watermark = mark.copy(position = position))) },
                    label = { Text(text = positionLabel(position)) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(WatermarkPosition.BOTTOM_LEFT, WatermarkPosition.BOTTOM_RIGHT).forEach { position ->
                FilterChip(
                    selected = mark.position == position,
                    onClick = { onChange(spec.copy(watermark = mark.copy(position = position))) },
                    label = { Text(text = positionLabel(position)) },
                )
            }
        }
        LabeledSlider(
            label = "字号（占画面高度）",
            value = mark.sizeFraction,
            valueRange = 0.02f..0.2f,
            valueText = percentText(mark.sizeFraction),
        ) { value -> onChange(spec.copy(watermark = mark.copy(sizeFraction = round2(value)))) }
        LabeledSlider(
            label = "不透明度",
            value = mark.opacity,
            valueRange = 0.1f..1f,
            valueText = percentText(mark.opacity),
        ) { value -> onChange(spec.copy(watermark = mark.copy(opacity = round2(value)))) }
        InfoText(text = "只使用系统字体，不内置字体文件；字号按输出高度自适应。")
    }
}
