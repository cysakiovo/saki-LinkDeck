// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saki.linkdeck.feature.photo.PhotoViewModel
import com.saki.linkdeck.feature.photo.session.NormalizedRect
import com.saki.linkdeck.feature.photo.session.PhotoOp
import com.saki.linkdeck.feature.photo.session.summary
import com.saki.linkdeck.photo.crop.ImageCropper
import com.saki.linkdeck.photo.crop.ImageCropperState
import com.saki.linkdeck.photo.crop.model.AspectRatio
import com.saki.linkdeck.photo.crop.model.OutlineType
import com.saki.linkdeck.photo.crop.model.RectCropShape
import com.saki.linkdeck.photo.crop.model.aspectRatios
import com.saki.linkdeck.photo.crop.rememberImageCropperState
import com.saki.linkdeck.photo.crop.settings.CropDefaults
import com.saki.linkdeck.photo.crop.settings.CropOutlineProperty
import com.saki.linkdeck.photo.crop.settings.CropType
import kotlinx.coroutines.withTimeoutOrNull

private enum class EditorPanel { Crop, Transform, Resize, Tone, Markup, Format, Exif, Picker }

/** 修图编辑器入口：选图 -> 预览 -> 工具 -> 导出。 */
@Composable
fun PhotoEditor(bottomInnerPadding: Dp, modifier: Modifier = Modifier) {
    val viewModel: PhotoViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var panel by remember { mutableStateOf<EditorPanel?>(null) }
    val markupTool = remember { MarkupToolState() }
    val draft = remember { MarkupDraft() }
    var showBackgroundDialog by remember { mutableStateOf(false) }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.onPicked(context, uris)
    }
    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { uri ->
        if (uri != null) viewModel.exportToUri(context, uri)
    }

    val result = state.result
    if (panel == EditorPanel.Crop && result != null) {
        CropEditor(
            image = result,
            onCancel = { panel = null },
            onConfirm = { rect ->
                panel = null
                viewModel.applyOp(context, PhotoOp.Crop(rect))
            }
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomInnerPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    pickLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) { Text("选图") }
            TextButton(
                onClick = { viewModel.undo(context) },
                enabled = state.canUndo && !state.busy
            ) { Text("撤销") }
            TextButton(
                onClick = { viewModel.redo(context) },
                enabled = state.canRedo && !state.busy
            ) { Text("重做") }
            TextButton(
                onClick = { viewModel.resetOps(context) },
                enabled = state.ops.isNotEmpty() && !state.busy
            ) { Text("重置") }
        }

        if (state.queue.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { viewModel.select(context, state.index - 1) },
                    enabled = state.index > 0 && !state.busy
                ) { Text("上一张") }
                Text(
                    text = (state.index + 1).toString() + " / " + state.queue.size,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                TextButton(
                    onClick = { viewModel.select(context, state.index + 1) },
                    enabled = state.index < state.queue.size - 1 && !state.busy
                ) { Text("下一张") }
            }
        }

        val message = state.message
        if (message != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { viewModel.clearMessage() }) { Text("知道了") }
            }
        }

        if (state.busy) {
            PhotoProgressBar(
                progress = state.progress,
                label = state.progressLabel,
                onCancel = { viewModel.cancel() }
            )
        }

        if (showBackgroundDialog) {
            BackgroundParamsDialog(
                preview = result,
                busy = state.busy,
                onDismiss = { showBackgroundDialog = false },
                onConfirm = { params ->
                    showBackgroundDialog = false
                    viewModel.setAsAppBackground(context, params)
                }
            )
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (result != null) {
                val ratio = result.width.toFloat() / result.height.toFloat().coerceAtLeast(1f)
                val boxW = maxWidth
                val boxH = maxHeight
                val imageW: Dp
                val imageH: Dp
                if (boxW / ratio <= boxH) {
                    imageW = boxW
                    imageH = boxW / ratio
                } else {
                    imageH = boxH
                    imageW = boxH * ratio
                }
                val markupActive = panel == EditorPanel.Markup &&
                    markupTool.tool != MarkupTool.Browse && !state.busy
                Box(modifier = Modifier.size(imageW, imageH)) {
                    Image(
                        bitmap = result,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (panel == EditorPanel.Markup) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(markupActive, markupTool.tool) {
                                    if (!markupActive) return@pointerInput
                                    fun commit() {
                                        val layer = buildMarkupLayer(
                                            markupTool,
                                            draft,
                                            size.width.toFloat(),
                                            size.height.toFloat()
                                        )
                                        draft.end()
                                        if (layer != null) viewModel.addMarkup(context, layer)
                                    }
                                    if (markupTool.tool == MarkupTool.Text) {
                                        detectTapGestures { offset ->
                                            draft.begin(offset)
                                            commit()
                                        }
                                    } else {
                                        detectDragGestures(
                                            onDragStart = { offset -> draft.begin(offset) },
                                            onDrag = { change, _ ->
                                                draft.extend(change.position)
                                            },
                                            onDragEnd = { commit() },
                                            onDragCancel = { draft.end() }
                                        )
                                    }
                                }
                        ) {
                            MarkupOverlay(
                                tool = markupTool,
                                draft = draft,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (panel == EditorPanel.Picker && !state.busy) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(result) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        fun pick(x: Float, y: Float, average: Boolean) {
                                            viewModel.pickColor(x / w, y / h, average)
                                        }
                                        var dragging = false
                                        val finished = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                            var change = down
                                            while (change.pressed) {
                                                val event = awaitPointerEvent()
                                                change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                val dx = change.position.x - down.position.x
                                                val dy = change.position.y - down.position.y
                                                val slop = viewConfiguration.touchSlop
                                                if (!dragging && dx * dx + dy * dy > slop * slop) dragging = true
                                                if (dragging) pick(change.position.x, change.position.y, false)
                                                change.consume()
                                            }
                                            true
                                        }
                                        if (finished == null) {
                                            pick(down.position.x, down.position.y, true)
                                            viewModel.commitPickedColor()
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                change.consume()
                                                if (!change.pressed) break
                                            }
                                        } else {
                                            if (!dragging) pick(down.position.x, down.position.y, false)
                                            viewModel.commitPickedColor()
                                        }
                                    }
                                }
                        )
                    }
                }
            } else {
                Text("点「选图」添加照片", style = MaterialTheme.typography.bodyMedium)
            }
        }

        val sourceSize = state.sourceSize
        val resultSize = state.resultSize
        if (sourceSize != null && resultSize != null) {
            Text(
                text = "源 " + sourceSize.width + "x" + sourceSize.height +
                    " → 结果 " + resultSize.width + "x" + resultSize.height +
                    (if (state.downsampled) "（预览已降采样）" else ""),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }
        if (state.ops.isNotEmpty()) {
            Text(
                text = state.ops.joinToString(separator = " → ") { op -> op.summary() },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PhotoChip(text = "裁剪", selected = panel == EditorPanel.Crop) {
                panel = if (panel == EditorPanel.Crop) null else EditorPanel.Crop
            }
            PhotoChip(text = "旋转翻转", selected = panel == EditorPanel.Transform) {
                panel = if (panel == EditorPanel.Transform) null else EditorPanel.Transform
            }
            PhotoChip(text = "调整尺寸", selected = panel == EditorPanel.Resize) {
                panel = if (panel == EditorPanel.Resize) null else EditorPanel.Resize
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PhotoChip(text = "格式压缩", selected = panel == EditorPanel.Format) {
                panel = if (panel == EditorPanel.Format) null else EditorPanel.Format
            }
            PhotoChip(text = "EXIF", selected = panel == EditorPanel.Exif) {
                panel = if (panel == EditorPanel.Exif) null else EditorPanel.Exif
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PhotoChip(text = "调色滤镜", selected = panel == EditorPanel.Tone) {
                panel = if (panel == EditorPanel.Tone) null else EditorPanel.Tone
            }
            PhotoChip(text = "标记", selected = panel == EditorPanel.Markup) {
                panel = if (panel == EditorPanel.Markup) null else EditorPanel.Markup
            }
            PhotoChip(text = "取色", selected = panel == EditorPanel.Picker) {
                panel = if (panel == EditorPanel.Picker) null else EditorPanel.Picker
            }
            if (state.queue.size > 1) {
                PhotoChip(text = "应用到全部") { viewModel.applyToAll(context) }
            }
        }

        val currentPanel = panel
        if (currentPanel != null && currentPanel != EditorPanel.Crop) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (currentPanel == EditorPanel.Transform) {
                    TransformPanel(onApply = { op -> viewModel.applyOp(context, op) })
                }
                if (currentPanel == EditorPanel.Resize) {
                    ResizePanel(
                        width = resultSize?.width ?: 0,
                        height = resultSize?.height ?: 0,
                        onApply = { op -> viewModel.applyOp(context, op) }
                    )
                }
                if (currentPanel == EditorPanel.Format) {
                    FormatPanel(
                        format = state.format,
                        quality = state.quality,
                        targetKb = state.targetKb,
                        onFormat = { value -> viewModel.setFormat(value) },
                        onQuality = { value -> viewModel.setQuality(value) },
                        onTargetKb = { value -> viewModel.setTargetKb(value) }
                    )
                }
                if (currentPanel == EditorPanel.Exif) {
                    ExifPanel(
                        entries = state.exif,
                        hasGps = state.hasGps,
                        policy = state.exifPolicy,
                        overrides = state.exifOverrides,
                        removed = state.exifRemoved,
                        onPolicy = { value -> viewModel.setExifPolicy(value) },
                        onOverride = { tag, value -> viewModel.setExifOverride(tag, value) },
                        onRemove = { tag -> viewModel.markExifRemoved(tag) },
                        onRestore = { tag -> viewModel.restoreExif(tag) }
                    )
                }
                if (currentPanel == EditorPanel.Tone) {
                    TonePanel(
                        steps = state.toneSteps,
                        busy = state.busy,
                        onAdd = { spec -> viewModel.addTone(context, spec) },
                        onUpdate = { id, spec, enabled ->
                            viewModel.updateTone(context, id, spec, enabled)
                        },
                        onRemove = { id -> viewModel.removeStep(context, id) },
                        onMove = { id, delta -> viewModel.moveStep(context, id, delta) }
                    )
                }
                if (currentPanel == EditorPanel.Markup) {
                    MarkupPanel(
                        tool = markupTool,
                        layers = state.markups,
                        busy = state.busy,
                        onRemove = { id -> viewModel.removeStep(context, id) },
                        onMove = { id, delta -> viewModel.moveStep(context, id, delta) }
                    )
                }
                if (currentPanel == EditorPanel.Picker) {
                    ColorPickerPanel(
                        picked = state.pickedColor,
                        history = state.colorHistory,
                        busy = state.busy,
                        onCopy = { text ->
                            clipboard.setText(AnnotatedString(text))
                            viewModel.postMessage("已复制 " + text)
                        },
                        onSelectHistory = { color -> viewModel.selectHistoryColor(color) },
                        onApplySolid = { viewModel.setSolidBackgroundFromPicked() }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PhotoChip(text = "保存到相册") { viewModel.exportToGallery(context) }
            PhotoChip(text = "另存为") { saveLauncher.launch(viewModel.suggestedName(context)) }
            PhotoChip(text = "分享") {
                viewModel.share(context) { intent -> context.startActivity(intent) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PhotoChip(
                text = "设为 App 背景",
                enabled = result != null && !state.busy
            ) { showBackgroundDialog = true }
            if (state.canRestoreBackground) {
                PhotoChip(
                    text = "恢复之前的背景",
                    enabled = !state.busy
                ) { viewModel.restorePreviousBackground() }
            }
        }

        val lastExport = state.lastExport
        if (lastExport != null) {
            Text(
                text = "已导出 " + lastExport.width + "x" + lastExport.height +
                    "，" + lastExport.bytes + " 字节，质量 " + lastExport.qualityUsed +
                    (if (lastExport.downsampled) "，已降采样" else ""),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }
    }
}

/** 全屏裁剪：vendored ImageCropper 只负责交互，确认时读取归一化矩形写入操作日志。 */
@Composable
private fun CropEditor(
    image: ImageBitmap,
    onCancel: () -> Unit,
    onConfirm: (NormalizedRect) -> Unit
) {
    val cropState: ImageCropperState = rememberImageCropperState()
    var free by remember { mutableStateOf(true) }
    var ratioIndex by remember { mutableStateOf(2) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) { Text("取消") }
            Text(
                text = "裁剪",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    val rect = cropState.normalizedCropRect()
                    if (rect != null) {
                        onConfirm(NormalizedRect(rect.left, rect.top, rect.right, rect.bottom))
                    }
                }
            ) { Text("完成") }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PhotoChip(text = "自由", selected = free) { free = true }
            PhotoChip(text = "1:1", selected = !free && ratioIndex == 3) {
                free = false
                ratioIndex = 3
            }
            PhotoChip(text = "16:9", selected = !free && ratioIndex == 4) {
                free = false
                ratioIndex = 4
            }
            PhotoChip(text = "3:2", selected = !free && ratioIndex == 6) {
                free = false
                ratioIndex = 6
            }
        }
        ImageCropper(
            modifier = Modifier.fillMaxWidth().weight(1f),
            imageBitmap = image,
            cropStyle = CropDefaults.style(),
            cropProperties = CropDefaults.properties(
                cropType = CropType.Dynamic,
                cropOutlineProperty = CropOutlineProperty(
                    outlineType = OutlineType.Rect,
                    cropOutline = RectCropShape(0, "Rect")
                ),
                aspectRatio = if (free) AspectRatio.Original else aspectRatios[ratioIndex].aspectRatio,
                fixedAspectRatio = !free
            ),
            state = cropState,
            crop = false,
            onCropStart = {},
            onZoomChange = {},
            onCropSuccess = {}
        )
    }
}
