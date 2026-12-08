// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘 Slice 1 真实界面（替换占位）
package com.saki.linkdeck.feature.files

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saki.linkdeck.feature.files.data.DownloadTask
import com.saki.linkdeck.feature.files.data.TaskState
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.net.ProviderHttp
import java.util.Locale

/**
 * 文件/网盘页：粘贴框（多链接识别）→ 识别结果（按 Provider 分组）→ 文件树 → 任务列表 → 已完成列表。
 * 打开/分享用 MediaStore Uri，不使用 FileProvider。
 */
@Composable
fun FilesScreen(bottomInnerPadding: Dp) {
    val context = LocalContext.current
    val viewModel: FilesViewModel = viewModel(factory = FilesViewModel.factory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val notificationsGranted = remember { mutableStateOf(notificationsAllowed(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsGranted.value = granted || notificationsAllowed(context)
    }

    LaunchedEffect(Unit) {
        if (!notificationsAllowed(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val activeTasks = state.tasks.filter { task -> task.state != TaskState.COMPLETED }
    val completedTasks = state.tasks.filter { task -> task.state == TaskState.COMPLETED }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomInnerPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.files_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            OutlinedTextField(
                value = state.pasteText,
                onValueChange = viewModel::onPasteChange,
                label = { Text(text = stringResource(R.string.files_paste_hint)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::detect) {
                    Text(text = stringResource(R.string.files_detect))
                }
                OutlinedButton(onClick = viewModel::clearPaste) {
                    Text(text = stringResource(R.string.files_clear))
                }
                if (state.resolving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(R.string.files_resolving),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        if (!notificationsGranted.value) {
            item {
                Text(
                    text = stringResource(R.string.files_notification_permission),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        val errorCode = state.errorCode
        if (errorCode != null) {
            item {
                ErrorBanner(
                    code = errorCode,
                    detail = state.errorDetail,
                    onDismiss = viewModel::dismissError,
                )
            }
        }

        item {
            DetectedSection(
                groups = state.detectedGroups,
                onResolve = viewModel::resolve,
            )
        }

        val tree = state.tree
        if (tree != null) {
            item {
                TreeSection(
                    tree = tree,
                    onOpenDir = viewModel::openDir,
                    onUp = viewModel::up,
                    onClose = viewModel::closeTree,
                    onLoadMore = viewModel::loadMore,
                    onDownload = viewModel::download,
                )
            }
        }

        item {
            HorizontalDivider()
            Text(
                text = stringResource(R.string.files_tasks_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (activeTasks.isEmpty()) {
                Text(
                    text = stringResource(R.string.files_tasks_empty),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        items(items = activeTasks, key = { task -> task.id }) { task ->
            TaskRow(
                task = task,
                onPause = { viewModel.pause(task.id) },
                onResume = { viewModel.resume(task.id) },
                onCancel = { viewModel.cancel(task.id) },
                onRetry = { viewModel.retry(task.id) },
                onDelete = { viewModel.delete(task.id) },
            )
        }

        item {
            HorizontalDivider()
            Text(
                text = stringResource(R.string.files_completed_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (completedTasks.isEmpty()) {
                Text(
                    text = stringResource(R.string.files_completed_empty),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        items(items = completedTasks, key = { task -> task.id }) { task ->
            CompletedRow(
                task = task,
                onOpen = { openCompleted(context, task.finalUri) },
                onShare = { shareCompleted(context, task.finalUri) },
                onDelete = { viewModel.delete(task.id) },
            )
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun ErrorBanner(code: String, detail: String?, onDismiss: () -> Unit) {
    val base = stringResource(errorRes(code))
    val text = if (detail.isNullOrBlank()) base else base + " (" + detail + ")"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.files_dismiss))
            }
        }
    }
}

@Composable
private fun DetectedSection(groups: List<DetectedGroup>, onResolve: (DetectedLink) -> Unit) {
    Text(
        text = stringResource(R.string.files_detected_title),
        style = MaterialTheme.typography.titleMedium,
    )
    if (groups.isEmpty()) {
        Text(
            text = stringResource(R.string.files_detected_empty),
            style = MaterialTheme.typography.bodySmall,
        )
        return
    }
    groups.forEach { group ->
        Text(text = group.providerName, style = MaterialTheme.typography.titleSmall)
        if (!group.implemented) {
            // 需登录梯队：显示占位而不是消失（ADR D2/D3）
            Text(
                text = stringResource(R.string.files_unsupported_login),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        group.links.forEach { link ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ProviderHttp.redact(link.normalizedUrl),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (group.implemented) {
                    TextButton(onClick = { onResolve(link) }) {
                        Text(text = stringResource(R.string.files_resolve))
                    }
                }
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun TreeSection(
    tree: TreeUiState,
    onOpenDir: (RemoteNode) -> Unit,
    onUp: () -> Unit,
    onClose: () -> Unit,
    onLoadMore: () -> Unit,
    onDownload: (RemoteNode) -> Unit,
) {
    HorizontalDivider()
    Text(
        text = stringResource(R.string.files_tree_title) + " · " + tree.providerName,
        style = MaterialTheme.typography.titleMedium,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tree.path.size > 1) {
            IconButton(onClick = onUp) {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = stringResource(R.string.files_up),
                )
            }
        }
        Text(
            text = tree.path.joinToString(separator = " / ") { crumb -> crumb.name },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.files_close_tree),
            )
        }
    }
    if (tree.loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.files_loading),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    tree.nodes.forEach { node ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (node.isDir) Icons.Default.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                contentDescription = if (node.isDir) stringResource(R.string.files_folder) else null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!node.isDir) {
                    Text(
                        text = if (node.size > 0L) formatBytes(node.size) else stringResource(R.string.files_size_unknown),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (node.isDir) {
                TextButton(onClick = { onOpenDir(node) }) {
                    Text(text = stringResource(R.string.files_open_tree))
                }
            } else {
                TextButton(onClick = { onDownload(node) }) {
                    Text(text = stringResource(R.string.files_download))
                }
            }
        }
    }
    if (tree.nextCursor != null) {
        TextButton(onClick = onLoadMore) {
            Text(text = stringResource(R.string.files_load_more))
        }
    }
}

@Composable
private fun TaskRow(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = task.nodeName,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stateText(task.state) + " · " + sizeText(task),
            style = MaterialTheme.typography.bodySmall,
        )
        if (task.state == TaskState.RUNNING ||
            task.state == TaskState.QUEUED ||
            task.state == TaskState.PAUSED
        ) {
            LinearProgressIndicator(
                progress = { task.progress },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val errorCode = task.errorCode
        if (errorCode != null) {
            Text(
                text = stringResource(R.string.files_error_task) + " (" + errorCode + ")",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            when (task.state) {
                TaskState.RUNNING, TaskState.QUEUED -> {
                    TextButton(onClick = onPause) {
                        Text(text = stringResource(R.string.files_pause))
                    }
                    TextButton(onClick = onCancel) {
                        Text(text = stringResource(R.string.files_cancel))
                    }
                }
                TaskState.PAUSED -> {
                    TextButton(onClick = onResume) {
                        Text(text = stringResource(R.string.files_resume))
                    }
                    TextButton(onClick = onCancel) {
                        Text(text = stringResource(R.string.files_cancel))
                    }
                }
                TaskState.FAILED, TaskState.CANCELED -> {
                    TextButton(onClick = onRetry) {
                        Text(text = stringResource(R.string.files_retry))
                    }
                    TextButton(onClick = onDelete) {
                        Text(text = stringResource(R.string.files_delete))
                    }
                }
                TaskState.COMPLETED -> {
                    TextButton(onClick = onDelete) {
                        Text(text = stringResource(R.string.files_delete))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletedRow(
    task: DownloadTask,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = task.finalName ?: task.nodeName,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = task.providerName + " · " + sizeText(task),
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onOpen) {
                Text(text = stringResource(R.string.files_open))
            }
            TextButton(onClick = onShare) {
                Text(text = stringResource(R.string.files_share))
            }
            TextButton(onClick = onDelete) {
                Text(text = stringResource(R.string.files_delete))
            }
        }
    }
}

@Composable
private fun stateText(state: TaskState): String = when (state) {
    TaskState.QUEUED -> stringResource(R.string.files_state_queued)
    TaskState.RUNNING -> stringResource(R.string.files_state_running)
    TaskState.PAUSED -> stringResource(R.string.files_state_paused)
    TaskState.FAILED -> stringResource(R.string.files_state_failed)
    TaskState.COMPLETED -> stringResource(R.string.files_state_completed)
    TaskState.CANCELED -> stringResource(R.string.files_state_canceled)
}

@Composable
private fun sizeText(task: DownloadTask): String {
    val downloaded = formatBytes(task.downloadedBytes)
    val total = if (task.totalSize > 0L) {
        formatBytes(task.totalSize)
    } else {
        stringResource(R.string.files_size_unknown)
    }
    return downloaded + " / " + total
}

private fun errorRes(code: String): Int = when (code) {
    FilesViewModel.ERR_PASSCODE -> R.string.files_error_passcode
    FilesViewModel.ERR_LOGIN -> R.string.files_error_login
    FilesViewModel.ERR_CAPTCHA -> R.string.files_error_captcha
    FilesViewModel.ERR_RATE_LIMITED -> R.string.files_error_rate_limited
    FilesViewModel.ERR_EXPIRED -> R.string.files_error_expired
    FilesViewModel.ERR_UNSUPPORTED -> R.string.files_error_unsupported
    FilesViewModel.ERR_NETWORK -> R.string.files_error_network
    FilesViewModel.ERR_NO_PROVIDER -> R.string.files_error_no_provider
    else -> R.string.files_error_generic
}

private fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return bytes.toString() + " B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.size - 1) {
        value /= 1024.0
        index += 1
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}

private fun openCompleted(context: Context, uriString: String?) {
    val uri = uriString?.let { raw -> Uri.parse(raw) } ?: return
    val mime = context.contentResolver.getType(uri) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun shareCompleted(context: Context, uriString: String?) {
    val uri = uriString?.let { raw -> Uri.parse(raw) } ?: return
    val mime = context.contentResolver.getType(uri) ?: "*/*"
    val send = Intent(Intent.ACTION_SEND)
        .setType(mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val chooser = Intent.createChooser(send, null)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}
