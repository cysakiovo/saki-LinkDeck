// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.tools.LocalToolsBottomPadding
import com.saki.linkdeck.feature.tools.ToolsRefresh
import com.saki.linkdeck.feature.tools.enhance.DownloadProgress
import com.saki.linkdeck.feature.tools.enhance.ModelCatalog
import com.saki.linkdeck.feature.tools.enhance.ModelDownloader
import com.saki.linkdeck.feature.tools.enhance.ModelStore
import com.saki.linkdeck.ui.component.material.ExpressiveScaffold
import com.saki.linkdeck.ui.component.material.TonalCard
import com.saki.linkdeck.ui.component.material.TopBarBackButton
import com.saki.linkdeck.ui.component.material.expressiveTopAppBarColors
import kotlinx.coroutines.launch

/** AI 模型按需下载：许可与来源确认后才开始下载，落 context.filesDir/models。 */
@Composable
fun ModelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bottomPadding = LocalToolsBottomPadding.current
    val root = remember { ModelStore.root(context) }

    val loaded = remember { runCatching { ModelCatalog.load(context) } }
    val models = loaded.getOrElse { emptyList() }
    val loadError = loaded.exceptionOrNull()?.let {
        "模型清单读取失败：" + (it.message ?: it.javaClass.simpleName)
    }

    var pending by remember { mutableStateOf<ModelCatalog.Model?>(null) }
    var downloading by remember { mutableStateOf<ModelCatalog.Model?>(null) }
    var progress by remember { mutableStateOf<DownloadProgress?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val ready = remember(refreshTick, models) {
        models.associate { model -> model.subdir to ModelStore.modelFilesReady(root, model.subdir) }
    }

    fun startDownload(model: ModelCatalog.Model) {
        pending = null
        downloading = model
        progress = null
        message = null
        scope.launch {
            try {
                ModelDownloader.download(model, root) { p -> progress = p }
                message = model.title + " 已下载完成"
                ToolsRefresh.bump()
            } catch (t: Throwable) {
                message = "下载失败：" + (t.message ?: t.javaClass.simpleName)
            } finally {
                downloading = null
                progress = null
                refreshTick = refreshTick + 1
            }
        }
    }

    fun delete(model: ModelCatalog.Model) {
        ModelStore.deleteModel(root, model.subdir)
        refreshTick = refreshTick + 1
        ToolsRefresh.bump()
        message = model.title + " 已删除"
    }

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("模型管理") },
                navigationIcon = { TopBarBackButton(onClick = onBack) },
                colors = expressiveTopAppBarColors()
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPadding + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loadError != null) {
                Text(
                    text = loadError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            models.forEach { model ->
                val isReady = ready[model.subdir] == true
                TonalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(model.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "大小 " + (model.totalBytes / 1024L / 1024L).toString() +
                                " MB · 许可 " + model.licenseSpdx,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "来源 " + model.sourceUrl,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!model.licenseVerified) {
                            Text(
                                text = "该权重许可尚未核对，暂不提供下载",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (model.placeholder) {
                            Text(
                                text = "下载地址为占位，需替换为正式 Release / OSS 地址",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isReady) "已下载" else "未下载",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isReady) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (downloading == model) {
                                val p = progress
                                Text(
                                    text = "下载中 " + if (p == null) {
                                        ""
                                    } else {
                                        (p.fraction * 100f).toInt().toString() + "%"
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                LinearProgressIndicator(
                                    progress = { p?.fraction ?: 0f },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Button(
                                    onClick = { pending = model },
                                    enabled = downloading == null && model.licenseVerified
                                ) {
                                    Text(if (isReady) "重新下载" else "下载")
                                }
                                if (isReady) {
                                    OutlinedButton(
                                        onClick = { delete(model) },
                                        enabled = downloading == null
                                    ) {
                                        Text("删除")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val text = message
            if (!text.isNullOrEmpty()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TonalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("说明", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "模型不随 APK 打包，下载后存放于应用私有目录，删除应用即一并清除。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val confirmModel = pending
    if (confirmModel != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("下载 " + confirmModel.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("许可：" + confirmModel.licenseSpdx)
                    Text("许可链接：" + confirmModel.licenseUrl)
                    Text("来源：" + confirmModel.sourceUrl)
                    Text("大小：" + (confirmModel.totalBytes / 1024L / 1024L).toString() + " MB")
                    if (!confirmModel.licenseVerified) {
                        Text(
                            text = "该权重许可尚未核对，v1.0.0 暂不提供下载。",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = confirmModel.licenseNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    confirmModel.files.forEach { file ->
                        Text(
                            text = file.name + " · sha256 " + file.sha256.take(12) + "…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { startDownload(confirmModel) },
                    enabled = confirmModel.licenseVerified
                ) { Text(if (confirmModel.licenseVerified) "同意并下载" else "许可未核对，暂不可下载") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("取消") }
            }
        )
    }
}
