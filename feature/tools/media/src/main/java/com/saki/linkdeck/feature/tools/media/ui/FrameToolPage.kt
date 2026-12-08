// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.saki.linkdeck.feature.tools.media.core.FrameGrabber
import com.saki.linkdeck.feature.tools.media.core.MediaCollection
import com.saki.linkdeck.feature.tools.media.core.MediaProbe
import com.saki.linkdeck.feature.tools.media.core.MediaSourceInfo
import com.saki.linkdeck.feature.tools.media.core.MediaToolErrors
import com.saki.linkdeck.feature.tools.media.core.OutputTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FrameToolPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val run = remember { ToolRunState() }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("") }
    var sourceInfo by remember { mutableStateOf<MediaSourceInfo?>(null) }
    var probing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var safUri by remember { mutableStateOf<Uri?>(null) }
    var useSaf by remember { mutableStateOf(false) }

    val visualPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            sourceUri = uri
            positionMs = 0L
            run.reset()
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            sourceUri = uri
            positionMs = 0L
            run.reset()
        }
    }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri: Uri? ->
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

    val durationMs = sourceInfo?.durationMs ?: 0L
    val maxMs = if (durationMs > 0L) durationMs.toFloat() else 1000f
    val saf = safUri
    val target: OutputTarget = if (useSaf && saf != null) {
        OutputTarget.SafTarget(saf)
    } else {
        OutputTarget.MediaStoreTarget(MediaCollection.PICTURES)
    }

    MediaToolScaffold(title = "截帧导出", onBack = onBack) { innerPadding ->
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
                    onPickDocument = { documentPicker.launch(arrayOf("video/*")) },
                )
                if (run.running) {
                    ProgressPanel(progress = run.progress, indeterminate = true, onCancel = { })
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
                SectionCard(title = "截帧位置") {
                    LabeledSlider(
                        label = "时间点",
                        value = positionMs.toFloat(),
                        valueRange = 0f..maxMs,
                        valueText = formatDuration(positionMs),
                        enabled = durationMs > 0L,
                    ) { value -> positionMs = value.toLong() }
                    InfoText(text = "按时间点取最近的一帧，导出 JPG（质量 95）。")
                }
                SectionCard(title = "输出") {
                    val text = when (target) {
                        is OutputTarget.MediaStoreTarget -> "媒体库：" + target.collection.relativePath
                        is OutputTarget.SafTarget -> "自定义位置（SAF）"
                    }
                    KeyValueRow(key = "位置", value = text)
                    SecondaryAction(
                        text = "另存为（SAF）",
                        onClick = { createDocument.launch("LinkDeck-frame-" + System.currentTimeMillis().toString() + ".jpg") },
                    )
                    if (target is OutputTarget.SafTarget) {
                        SecondaryAction(text = "改回媒体库默认目录", onClick = { useSaf = false })
                    }
                }
                PrimaryAction(
                    text = if (run.running) "正在截帧…" else "导出这一帧",
                    enabled = sourceUri != null && !run.running,
                    onClick = {
                        val uri = sourceUri
                        if (uri != null) {
                            run.reset()
                            run.running = true
                            val name = "LinkDeck-frame-" + System.currentTimeMillis().toString() + ".jpg"
                            scope.launch {
                                try {
                                    FrameGrabber.grab(context, uri, positionMs, target, name)
                                    run.message = "已保存：" + name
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
