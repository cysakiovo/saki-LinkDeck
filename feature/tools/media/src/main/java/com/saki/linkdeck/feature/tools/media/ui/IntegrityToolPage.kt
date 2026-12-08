// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.saki.linkdeck.feature.tools.media.core.IntegrityAnalyzer
import com.saki.linkdeck.feature.tools.media.core.IntegrityReport
import com.saki.linkdeck.feature.tools.media.core.MediaProbe
import com.saki.linkdeck.feature.tools.media.core.MediaToolErrors
import com.saki.linkdeck.feature.tools.media.core.TrackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun IntegrityToolPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val run = remember { ToolRunState() }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<IntegrityReport?>(null) }

    val visualPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            sourceUri = uri
            report = null
            run.reset()
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            sourceUri = uri
            report = null
            run.reset()
        }
    }

    LaunchedEffect(sourceUri) {
        val uri = sourceUri ?: return@LaunchedEffect
        sourceName = withContext(Dispatchers.IO) { MediaProbe.queryDisplayName(context, uri) }
    }

    MediaToolScaffold(title = "完整性校验", onBack = onBack) { innerPadding ->
        AdaptiveToolBody(
            innerPadding = innerPadding,
            status = {
                SectionCard(title = "输入") {
                    if (sourceName.isBlank()) {
                        EmptyHint(text = "还没有选择文件")
                    } else {
                        KeyValueRow(key = "文件", value = sourceName)
                    }
                    PrimaryAction(
                        text = "从相册选择视频",
                        enabled = !run.running,
                        onClick = {
                            visualPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                            )
                        },
                    )
                    SecondaryAction(
                        text = "用文件管理器选择",
                        enabled = !run.running,
                        onClick = { documentPicker.launch(arrayOf("video/*", "audio/*")) },
                    )
                }
                val current = report
                if (current != null) {
                    SectionCard(title = "校验结果") {
                        KeyValueRow(key = "容器", value = current.container.displayName)
                        KeyValueRow(
                            key = "Media3 覆盖",
                            value = if (current.containerSupported) "已覆盖" else "未覆盖",
                        )
                        KeyValueRow(key = "时长", value = formatDuration(current.durationMs))
                        KeyValueRow(key = "大小", value = formatBytes(current.fileSizeBytes))
                        KeyValueRow(
                            key = "总码率",
                            value = if (current.overallBitRate > 0) {
                                (current.overallBitRate / 1000).toString() + " kbps"
                            } else {
                                "未知"
                            },
                        )
                        current.tracks.forEach { track -> TrackBlock(track = track) }
                        if (current.issues.isEmpty()) {
                            InfoText(text = "未发现明显问题。")
                        } else {
                            current.issues.forEach { issue -> InfoText(text = "· " + issue) }
                        }
                        val note = current.unsupportedNote
                        if (note != null) {
                            InfoText(text = note)
                        }
                    }
                }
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
                SectionCard(title = "说明") {
                    InfoText(text = "读取容器、编码、分辨率、帧率、时长与码率。")
                    InfoText(text = "已覆盖容器：" + IntegrityAnalyzer.SUPPORTED_CONTAINERS_TEXT)
                    InfoText(text = "未覆盖的容器会明确标出，仅按文件头识别，不保证可解码。")
                }
                PrimaryAction(
                    text = if (run.running) "正在校验…" else "开始校验",
                    enabled = sourceUri != null && !run.running,
                    onClick = {
                        val uri = sourceUri
                        if (uri != null) {
                            run.reset()
                            run.running = true
                            scope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        MediaProbe.inspect(context, uri, sourceName)
                                    }
                                    report = result
                                    run.message = if (result.isClean) "校验完成，未发现问题。" else "校验完成，发现 " + result.issues.size.toString() + " 项问题。"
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
private fun TrackBlock(track: TrackInfo) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "轨道 " + track.index.toString() + "：" + track.mimeType,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (track.isVideo) {
            InfoText(
                text = "分辨率 " + track.width.toString() + " × " + track.height.toString() +
                    "，帧率 " + twoDecimals(track.frameRate) + " fps",
            )
        }
        if (track.isAudio) {
            InfoText(
                text = "采样率 " + track.sampleRate.toString() + " Hz，声道 " + track.channelCount.toString(),
            )
        }
        if (track.bitRate > 0) {
            InfoText(text = "码率 " + (track.bitRate / 1000).toString() + " kbps")
        }
        if (track.durationUs > 0L) {
            InfoText(text = "轨道时长 " + formatDuration(track.durationUs / 1000L))
        }
    }
}
