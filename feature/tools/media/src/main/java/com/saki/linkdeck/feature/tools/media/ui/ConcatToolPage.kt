// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.saki.linkdeck.feature.tools.media.core.EditSpec
import com.saki.linkdeck.feature.tools.media.core.ExportItem
import com.saki.linkdeck.feature.tools.media.core.ExportItemInput
import com.saki.linkdeck.feature.tools.media.core.ExportPathDecider
import com.saki.linkdeck.feature.tools.media.core.ExportRequest
import com.saki.linkdeck.feature.tools.media.core.MediaCollection
import com.saki.linkdeck.feature.tools.media.core.MediaProbe
import com.saki.linkdeck.feature.tools.media.core.MediaSourceInfo
import com.saki.linkdeck.feature.tools.media.core.MediaToolEngine
import com.saki.linkdeck.feature.tools.media.core.MediaToolErrors
import com.saki.linkdeck.feature.tools.media.core.OutputTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_SEGMENTS = 8

private data class ConcatEntry(val uri: Uri, val name: String, val info: MediaSourceInfo?)

@Composable
fun ConcatToolPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { MediaToolEngine(context.applicationContext) }
    val run = remember { ToolRunState() }
    val entries = remember { mutableStateListOf<ConcatEntry>() }
    var safUri by remember { mutableStateOf<Uri?>(null) }
    var useSaf by remember { mutableStateOf(false) }

    val visualPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { MediaProbe.queryDisplayName(context, uri) }
                val info = withContext(Dispatchers.IO) { MediaProbe.probe(context, uri) }
                entries.add(ConcatEntry(uri, name, info))
            }
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { MediaProbe.queryDisplayName(context, uri) }
                val info = withContext(Dispatchers.IO) { MediaProbe.probe(context, uri) }
                entries.add(ConcatEntry(uri, name, info))
            }
        }
    }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri: Uri? ->
        if (uri != null) {
            safUri = uri
            useSaf = true
        }
    }

    DisposableEffect(engine) {
        onDispose { engine.cancel() }
    }

    val snapshot = entries.toList()
    val decision = remember(snapshot) {
        ExportPathDecider.decide(
            snapshot.map { entry -> ExportItemInput(EditSpec.DEFAULT, entry.info) },
            "video/mp4",
        )
    }
    val saf = safUri
    val target: OutputTarget = if (useSaf && saf != null) {
        OutputTarget.SafTarget(saf)
    } else {
        OutputTarget.MediaStoreTarget(MediaCollection.MOVIES)
    }

    MediaToolScaffold(title = "多段拼接", onBack = onBack) { innerPadding ->
        AdaptiveToolBody(
            innerPadding = innerPadding,
            status = {
                SectionCard(title = "片段列表") {
                    if (entries.isEmpty()) {
                        EmptyHint(text = "还没有添加片段，至少需要两段。")
                    } else {
                        entries.forEachIndexed { index, entry ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = (index + 1).toString() + ". " + entry.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    val info = entry.info
                                    InfoText(
                                        text = if (info == null) {
                                            "媒体信息未知"
                                        } else {
                                            info.container.displayName + " · " + formatDuration(info.durationMs)
                                        },
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (index > 0) {
                                            val moved = entries.removeAt(index)
                                            entries.add(index - 1, moved)
                                        }
                                    },
                                ) { Text(text = "上移") }
                                TextButton(
                                    onClick = {
                                        if (index < entries.size - 1) {
                                            val moved = entries.removeAt(index)
                                            entries.add(index + 1, moved)
                                        }
                                    },
                                ) { Text(text = "下移") }
                                TextButton(onClick = { entries.removeAt(index) }) { Text(text = "移除") }
                            }
                        }
                    }
                    PrimaryAction(
                        text = "从相册添加",
                        enabled = entries.size < MAX_SEGMENTS && !run.running,
                        onClick = {
                            visualPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                            )
                        },
                    )
                    SecondaryAction(
                        text = "用文件管理器添加",
                        enabled = entries.size < MAX_SEGMENTS && !run.running,
                        onClick = { documentPicker.launch(arrayOf("video/*")) },
                    )
                }
                if (run.running) {
                    ProgressPanel(progress = run.progress, indeterminate = false, onCancel = { engine.cancel() })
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
                SectionCard(title = "说明") {
                    InfoText(text = "按列表顺序拼接为 MP4，最多 " + MAX_SEGMENTS.toString() + " 段。")
                    InfoText(text = "各段编码、分辨率、采样参数一致时走无损转封装，否则自动重编码。")
                }
                SectionCard(title = "导出路径") {
                    KeyValueRow(key = "计划", value = if (decision.isRemux) "无损转封装（remux）" else "重编码")
                    decision.reasons.forEach { reason -> InfoText(text = "· " + reason) }
                }
                SectionCard(title = "输出") {
                    val text = when (target) {
                        is OutputTarget.MediaStoreTarget -> "媒体库：" + target.collection.relativePath
                        is OutputTarget.SafTarget -> "自定义位置（SAF）"
                    }
                    KeyValueRow(key = "位置", value = text)
                    SecondaryAction(
                        text = "另存为（SAF）",
                        onClick = { createDocument.launch("LinkDeck-concat-" + System.currentTimeMillis().toString() + ".mp4") },
                    )
                    if (target is OutputTarget.SafTarget) {
                        SecondaryAction(text = "改回媒体库默认目录", onClick = { useSaf = false })
                    }
                }
                PrimaryAction(
                    text = if (run.running) "正在拼接…" else "开始拼接",
                    enabled = entries.size >= 2 && !run.running,
                    onClick = {
                        run.reset()
                        run.running = true
                        scope.launch {
                            try {
                                val outcome = engine.export(
                                    ExportRequest(
                                        items = entries.map { entry -> ExportItem(entry.uri, EditSpec.DEFAULT, entry.info) },
                                        target = target,
                                        displayName = "LinkDeck-concat-" + System.currentTimeMillis().toString() + ".mp4",
                                        mimeType = "video/mp4",
                                    ),
                                ) { progress -> run.progress = progress }
                                run.message = outcome.conversionSummary()
                            } catch (t: Throwable) {
                                run.error = MediaToolErrors.fromThrowable(t).userMessage
                            } finally {
                                run.running = false
                            }
                        }
                    },
                )
            },
        )
    }
}
