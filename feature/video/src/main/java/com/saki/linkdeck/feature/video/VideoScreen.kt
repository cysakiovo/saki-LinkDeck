// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频 Tab 界面）
package com.saki.linkdeck.feature.video

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saki.linkdeck.core.common.video.VideoDownloadManager
import com.saki.linkdeck.core.common.video.VideoEngineLocator
import com.saki.linkdeck.core.common.video.VideoInfo
import com.saki.linkdeck.core.network.VideoThumbnails
import java.util.Locale

@Composable
fun VideoScreen(bottomInnerPadding: Dp) {
    val viewModel: VideoViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var clipboardSuggestion by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val clip = readClipboard(context)
        if (clip.startsWith("http", ignoreCase = true)) clipboardSuggestion = clip
    }

    val activeTasks = tasks.filter { it.state != VideoDownloadManager.TaskState.Completed }
    val doneTasks = tasks.filter { it.state == VideoDownloadManager.TaskState.Completed }

    val opener = VideoEngineLocator.fileOpener()
    val openFailed = stringResource(R.string.video_open_failed)
    fun openFile(path: String) {
        if (opener?.open(context, path) != true) {
            Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFile(path: String) {
        if (opener?.share(context, path) != true) {
            Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = bottomInnerPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.video_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        item {
            UrlInputSection(
                url = uiState.url,
                isParsing = uiState.isParsing,
                suggestion = if (uiState.url.isBlank()) clipboardSuggestion else "",
                onUrlChange = viewModel::onUrlChange,
                onPaste = { viewModel.onUrlChange(clipboardSuggestion.ifBlank { readClipboard(context) }) },
                onParse = { viewModel.parse(context) },
            )
        }

        if (uiState.isParsing) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.video_parsing))
                }
            }
        }

        val errorKind = uiState.errorKind
        if (errorKind != null) {
            item { ErrorCard(kind = errorKind, detail = uiState.errorDetail) }
        }

        val info = uiState.info
        if (info != null) {
            item { ResultCard(info = info) }
            item {
                FormatSection(
                    options = uiState.options,
                    selectedId = uiState.selectedOptionId,
                    onSelect = viewModel::selectOption,
                    onDownload = viewModel::downloadSelected,
                )
            }
        }

        item { SectionTitle(text = stringResource(R.string.video_queue_title)) }
        if (activeTasks.isEmpty()) {
            item { EmptyHint(text = stringResource(R.string.video_queue_empty)) }
        } else {
            items(activeTasks, key = { it.id }) { task ->
                TaskRow(
                    task = task,
                    onPause = { VideoDownloadManager.pause(task.id) },
                    onResume = { VideoDownloadManager.resume(task.id) },
                    onCancel = { VideoDownloadManager.cancel(task.id) },
                    onRetry = { VideoDownloadManager.resume(task.id) },
                    onRemove = { VideoDownloadManager.remove(task.id) },
                )
            }
        }

        item { SectionTitle(text = stringResource(R.string.video_done_title)) }
        if (doneTasks.isEmpty()) {
            item { EmptyHint(text = stringResource(R.string.video_done_empty)) }
        } else {
            items(doneTasks, key = { it.id }) { task ->
                DoneRow(
                    task = task,
                    onOpen = { task.outputPath?.let { path -> openFile(path) } },
                    onShare = { task.outputPath?.let { path -> shareFile(path) } },
                    onDelete = { VideoDownloadManager.remove(task.id, deleteFile = true) },
                )
            }
        }
    }

    val pending = uiState.pendingDuplicate
    if (pending != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicate,
            title = { Text(text = stringResource(R.string.video_duplicate_title)) },
            text = { Text(text = stringResource(R.string.video_duplicate_message, pending.title)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDuplicate) {
                    Text(text = stringResource(R.string.video_duplicate_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDuplicate) {
                    Text(text = stringResource(R.string.video_duplicate_cancel))
                }
            },
        )
    }
}

@Composable
private fun UrlInputSection(
    url: String,
    isParsing: Boolean,
    suggestion: String,
    onUrlChange: (String) -> Unit,
    onPaste: () -> Unit,
    onParse: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = url,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.video_url_label)) },
            placeholder = { Text(text = stringResource(R.string.video_url_hint)) },
            singleLine = true,
        )
        if (suggestion.isNotBlank()) {
            Text(
                text = stringResource(R.string.video_clipboard_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onPaste) {
                Text(text = stringResource(R.string.video_paste))
            }
            Button(onClick = onParse, enabled = !isParsing) {
                Text(text = stringResource(R.string.video_parse))
            }
            if (url.isNotEmpty()) {
                TextButton(onClick = { onUrlChange("") }) {
                    Text(text = stringResource(R.string.video_clear))
                }
            }
        }
    }
}

@Composable
private fun ResultCard(info: VideoInfo) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Thumbnail(
                url = info.thumbnailUrl,
                modifier = Modifier
                    .size(width = 120.dp, height = 68.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.title.ifBlank { info.url },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val duration = info.durationSeconds?.let { seconds -> formatDuration(seconds) }
                if (duration != null) {
                    Text(
                        text = stringResource(R.string.video_duration, duration),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                val uploader = info.uploader
                if (!uploader.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.video_uploader, uploader),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (info.playlistCount > 1) {
                    Text(
                        text = stringResource(R.string.video_playlist_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun Thumbnail(url: String?, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = url) {
        value = if (url.isNullOrBlank()) null else VideoThumbnails.load(url)
    }
    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

@Composable
private fun FormatSection(
    options: List<VideoFormatOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDownload: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.video_format_title),
                style = MaterialTheme.typography.titleSmall,
            )
            options.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = option.id == selectedId,
                        onClick = { onSelect(option.id) },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val quality = if (option.isAudioOnly) {
                            stringResource(R.string.video_format_audio_only)
                        } else {
                            option.quality
                        }
                        Text(
                            text = quality + " · " + option.codec + " · " + option.container,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val extras = mutableListOf<String>()
                        val size = option.approxSizeBytes
                        extras += if (size != null) {
                            stringResource(R.string.video_format_size, formatSize(size))
                        } else {
                            stringResource(R.string.video_size_unknown)
                        }
                        if (option.needsMerge) extras += stringResource(R.string.video_format_merge)
                        if (option.isHls) extras += stringResource(R.string.video_format_hls)
                        Text(
                            text = extras.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Button(
                onClick = onDownload,
                enabled = selectedId != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.video_download))
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: VideoDownloadManager.Task,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = task.title.ifBlank { task.url },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (task.formatLabel.isNotBlank()) {
                Text(
                    text = task.formatLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when (task.state) {
                VideoDownloadManager.TaskState.Queued ->
                    Text(text = stringResource(R.string.video_state_queued))

                VideoDownloadManager.TaskState.Downloading -> {
                    val fraction = task.progress?.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        text = stringResource(R.string.video_state_downloading, downloadingDetail(task)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                VideoDownloadManager.TaskState.Merging -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(text = stringResource(R.string.video_state_merging))
                }

                VideoDownloadManager.TaskState.Paused ->
                    Text(text = stringResource(R.string.video_state_paused))

                VideoDownloadManager.TaskState.Failed ->
                    Text(
                        text = errorText(task.errorKind, task.errorMessage),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )

                VideoDownloadManager.TaskState.Cancelled ->
                    Text(text = stringResource(R.string.video_state_cancelled))

                VideoDownloadManager.TaskState.Completed ->
                    Text(text = stringResource(R.string.video_state_completed))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (task.state) {
                    VideoDownloadManager.TaskState.Queued,
                    VideoDownloadManager.TaskState.Downloading,
                    VideoDownloadManager.TaskState.Merging
                    -> {
                        TextButton(onClick = onPause) {
                            Text(text = stringResource(R.string.video_action_pause))
                        }
                        TextButton(onClick = onCancel) {
                            Text(text = stringResource(R.string.video_action_cancel))
                        }
                    }

                    VideoDownloadManager.TaskState.Paused -> {
                        TextButton(onClick = onResume) {
                            Text(text = stringResource(R.string.video_action_resume))
                        }
                        TextButton(onClick = onCancel) {
                            Text(text = stringResource(R.string.video_action_cancel))
                        }
                    }

                    VideoDownloadManager.TaskState.Failed -> {
                        TextButton(onClick = onRetry) {
                            Text(text = stringResource(R.string.video_action_retry))
                        }
                        TextButton(onClick = onRemove) {
                            Text(text = stringResource(R.string.video_action_delete))
                        }
                    }

                    VideoDownloadManager.TaskState.Cancelled -> {
                        TextButton(onClick = onResume) {
                            Text(text = stringResource(R.string.video_action_resume))
                        }
                        TextButton(onClick = onRemove) {
                            Text(text = stringResource(R.string.video_action_delete))
                        }
                    }

                    VideoDownloadManager.TaskState.Completed -> Unit
                }
            }
        }
    }
}

@Composable
private fun DoneRow(
    task: VideoDownloadManager.Task,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val size = task.outputSizeBytes
            val subtitle = if (size != null) {
                task.formatLabel + " · " + formatSize(size)
            } else {
                task.formatLabel
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpen) {
                    Text(text = stringResource(R.string.video_action_open))
                }
                TextButton(onClick = onShare) {
                    Text(text = stringResource(R.string.video_action_share))
                }
                TextButton(onClick = onDelete) {
                    Text(text = stringResource(R.string.video_action_delete))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ErrorCard(kind: String, detail: String?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = errorText(kind, detail),
            modifier = Modifier.padding(12.dp),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun errorText(kind: String?, detail: String?): String {
    val message = detail.orEmpty().ifBlank { "-" }
    return when (kind) {
        "no_network" -> stringResource(R.string.video_error_no_network)
        "unsupported_site" -> stringResource(R.string.video_error_unsupported_site)
        "drm" -> stringResource(R.string.video_error_drm)
        "login_required" -> stringResource(R.string.video_error_login_required)
        "engine_unavailable" -> stringResource(R.string.video_error_engine_unavailable)
        "merge_failed" -> stringResource(R.string.video_error_merge_failed, message)
        "empty_url" -> stringResource(R.string.video_error_empty_url)
        "parse_failed" -> stringResource(R.string.video_error_parse_failed, message)
        else -> stringResource(R.string.video_error_unknown, message)
    }
}

@Composable
private fun downloadingDetail(task: VideoDownloadManager.Task): String {
    val progress = task.progress ?: return "…"
    val parts = mutableListOf<String>()
    if (progress.partCount > 1) {
        parts += stringResource(
            R.string.video_part_progress,
            progress.partIndex + 1,
            progress.partCount,
        )
    }
    val fraction = progress.fraction
    if (fraction != null) {
        parts += stringResource(R.string.video_percent, (fraction * 100).toInt())
    }
    return parts.joinToString(" ").ifBlank { "…" }
}

private fun readClipboard(context: Context): String {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return ""
    val clip = manager.primaryClip ?: return ""
    if (clip.itemCount <= 0) return ""
    return clip.getItemAt(0).coerceToText(context).toString()
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    val pattern = if (index == 0) "%.0f %s" else "%.1f %s"
    return String.format(Locale.US, pattern, value, units[index])
}

private fun formatDuration(seconds: Long): String {
    val total = seconds.coerceAtLeast(0L)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val secs = total % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, secs)
    }
}
