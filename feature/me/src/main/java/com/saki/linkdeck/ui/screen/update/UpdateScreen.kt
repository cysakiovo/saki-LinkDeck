// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.screen.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saki.linkdeck.data.settings.MeCacheManager
import com.saki.linkdeck.feature.me.R
import com.saki.linkdeck.me.update.UpdateController
import com.saki.linkdeck.me.update.UpdatePhase
import com.saki.linkdeck.me.update.UpdateState
import com.saki.linkdeck.ui.component.markdown.MarkdownContent
import com.saki.linkdeck.ui.screen.me.MeListItem
import com.saki.linkdeck.ui.screen.me.MePageScaffold
import com.saki.linkdeck.ui.screen.me.MeSection
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 应用内更新页：版本对比、变更日志、下载（前台服务 + 通知栏）、校验与安装。 */
@Composable
fun UpdatePage(onBack: () -> Unit) {
    val state by UpdateController.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (UpdateController.state.value.phase == UpdatePhase.Idle) {
            UpdateController.check(force = false)
            UpdateController.adoptExisting(context)
        }
    }
    MePageScaffold(title = stringResource(R.string.me_update_title), onBack = onBack) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()),
        ) {
            val rowVersion: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_current_version),
                    summary = UpdateController.currentVersion(),
                    enabled = false,
                )
            }
            val rowStatus: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_status),
                    summary = statusText(state),
                    enabled = false,
                )
            }
            val rowLastCheck: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_last_check),
                    summary = formatTime(state.lastCheckEpochMs),
                    enabled = false,
                )
            }
            val rowCache: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_cache_note),
                    summary = stringResource(R.string.me_update_cache_note_summary),
                    enabled = false,
                )
            }
            val rowNoSha: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_no_sha256),
                    summary = stringResource(R.string.me_update_no_sha256_summary),
                    enabled = false,
                )
            }
            val rowDegraded: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_degraded),
                    summary = stringResource(R.string.me_update_degraded_summary),
                    enabled = false,
                )
            }
            val rowCheck: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_check),
                    onClick = {
                        scope.launch {
                            UpdateController.check(force = true)
                            UpdateController.adoptExisting(context)
                        }
                    },
                )
            }
            val rowDownload: @Composable () -> Unit = {
                val release = state.release
                MeListItem(
                    title = stringResource(R.string.me_update_download),
                    summary = release?.apkAsset()?.name,
                    enabled = release?.apkAsset() != null,
                    onClick = { release?.let { UpdateController.startDownload(context, it) } },
                )
            }
            val rowIgnore: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_ignore),
                    summary = state.release?.tagName,
                    onClick = { scope.launch { UpdateController.ignoreCurrent() } },
                )
            }
            val rowUnignore: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_unignore) + " " + state.ignoredTag.orEmpty(),
                    onClick = { scope.launch { UpdateController.clearIgnored() } },
                )
            }
            val rowCancel: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_cancel),
                    onClick = { UpdateController.cancelDownload(context) },
                )
            }
            val rowInstall: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_install),
                    summary = state.file?.name,
                    onClick = { UpdateController.install(context) },
                )
            }
            val rowRedownload: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(R.string.me_update_redownload),
                    onClick = { UpdateController.removeDownloaded(context) },
                )
            }
            val rowRetry: @Composable () -> Unit = {
                val release = state.release
                MeListItem(
                    title = stringResource(R.string.me_update_retry),
                    onClick = {
                        if (release?.apkAsset() != null) {
                            UpdateController.startDownload(context, release)
                        } else {
                            scope.launch { UpdateController.check(force = true) }
                        }
                    },
                )
            }
            val infoRows: List<@Composable () -> Unit> = buildList {
                add(rowVersion)
                add(rowStatus)
                if (state.lastCheckEpochMs > 0L) add(rowLastCheck)
                if (state.fromCache || state.notModified) add(rowCache)
                if ((state.phase == UpdatePhase.Available || state.phase == UpdatePhase.ReadyToInstall) &&
                    !UpdateController.hasSha256(state.release)
                ) {
                    add(rowNoSha)
                }
                if (state.degraded) add(rowDegraded)
            }
            val actionRows: List<@Composable () -> Unit> = buildList {
                when (state.phase) {
                    UpdatePhase.Available -> {
                        add(rowDownload)
                        add(rowIgnore)
                        add(rowCheck)
                    }
                    UpdatePhase.Downloading -> add(rowCancel)
                    UpdatePhase.ReadyToInstall -> {
                        add(rowInstall)
                        add(rowRedownload)
                    }
                    UpdatePhase.Failed -> {
                        add(rowRetry)
                        add(rowCheck)
                    }
                    UpdatePhase.Idle,
                    UpdatePhase.Checking,
                    UpdatePhase.UpToDate,
                    -> add(rowCheck)
                }
                if (state.ignoredTag != null) add(rowUnignore)
            }
            MeSection(items = infoRows)
            if (state.phase == UpdatePhase.Downloading) {
                ProgressBlock(state)
            }
            MeSection(items = actionRows)
            val body = state.release?.body
            if (!body.isNullOrBlank()) {
                ChangelogBlock(body)
            }
        }
    }
}

@Composable
private fun statusText(state: UpdateState): String = when (state.phase) {
    UpdatePhase.Idle -> stringResource(R.string.me_update_status_idle)
    UpdatePhase.Checking -> stringResource(R.string.me_update_status_checking)
    UpdatePhase.Available -> stringResource(R.string.me_update_status_available) + " " + state.release?.tagName.orEmpty()
    UpdatePhase.UpToDate -> stringResource(R.string.me_update_status_up_to_date)
    UpdatePhase.Downloading -> stringResource(R.string.me_update_status_downloading)
    UpdatePhase.ReadyToInstall -> stringResource(R.string.me_update_status_ready)
    UpdatePhase.Failed -> stringResource(R.string.me_update_status_failed) + state.error?.let { ": $it" }.orEmpty()
}

@Composable
private fun ProgressBlock(state: UpdateState) {
    val fraction = if (state.totalBytes > 0L) {
        state.downloadedBytes.toFloat() / state.totalBytes.toFloat()
    } else {
        0f
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(
            text = MeCacheManager.formatBytes(state.downloadedBytes) + " / " + MeCacheManager.formatBytes(state.totalBytes),
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

@Composable
private fun ChangelogBlock(body: String) {
    Text(
        text = stringResource(R.string.me_update_changelog),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
    Box(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(horizontal = 16.dp)) {
        MarkdownContent(content = body, isMarkdown = true)
    }
}

private fun formatTime(epochMs: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(epochMs))
