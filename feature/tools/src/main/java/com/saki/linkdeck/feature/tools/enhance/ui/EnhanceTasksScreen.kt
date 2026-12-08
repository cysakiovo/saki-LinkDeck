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
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saki.linkdeck.feature.tools.LocalToolsBottomPadding
import com.saki.linkdeck.feature.tools.enhance.EnhanceService
import com.saki.linkdeck.feature.tools.enhance.EnhanceTask
import com.saki.linkdeck.ui.component.material.ExpressiveScaffold
import com.saki.linkdeck.ui.component.material.TonalCard
import com.saki.linkdeck.ui.component.material.TopBarBackButton
import com.saki.linkdeck.ui.component.material.expressiveTopAppBarColors

/** A17：应用内进度页（前台服务 + 通知栏，不做悬浮窗）。 */
@Composable
fun EnhanceTasksScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val task by EnhanceTask.state.collectAsStateWithLifecycle()
    val bottomPadding = LocalToolsBottomPadding.current

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("增强任务") },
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
            TonalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("当前任务", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "模式：" + modeLabel(task.mode),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "阶段：" + task.stage,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "进度：" + (task.progress * 100f).toInt().toString() + "%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { task.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val message = task.message
                    if (!message.isNullOrEmpty()) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val error = task.error
                    if (!error.isNullOrEmpty()) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (task.degraded) {
                        Text(
                            text = "已降级为普通后台任务继续执行",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    val outputPath = task.outputPath
                    if (!outputPath.isNullOrEmpty()) {
                        Text(
                            text = "输出文件：" + outputPath,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val outputUri = task.outputUri
                    if (!outputUri.isNullOrEmpty()) {
                        Text(
                            text = "相册 URI：" + outputUri,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (task.running) {
                            OutlinedButton(onClick = { EnhanceService.cancel(context) }) {
                                Text("取消任务")
                            }
                        } else {
                            OutlinedButton(onClick = { EnhanceTask.idle() }) {
                                Text("清除状态")
                            }
                        }
                    }
                }
            }

            TonalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("说明", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "长任务以前台服务加通知栏运行，不做悬浮窗；到达系统后台时限时自动降级为普通后台任务续跑。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun modeLabel(mode: EnhanceTask.Mode): String = when (mode) {
    EnhanceTask.Mode.IMAGE -> "图片超分"
    EnhanceTask.Mode.VIDEO -> "视频增强"
    EnhanceTask.Mode.IDLE -> "空闲"
}
