// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.enhance.EnhanceNative
import com.saki.linkdeck.feature.tools.LocalToolsBottomPadding
import com.saki.linkdeck.feature.tools.enhance.EnhanceBudget
import com.saki.linkdeck.feature.tools.enhance.EnhanceSettings
import com.saki.linkdeck.feature.tools.enhance.EnhanceTuning
import com.saki.linkdeck.ui.component.material.ExpressiveScaffold
import com.saki.linkdeck.ui.component.material.SwitchItem
import com.saki.linkdeck.ui.component.material.TonalCard
import com.saki.linkdeck.ui.component.material.TopBarBackButton
import com.saki.linkdeck.ui.component.material.expressiveTopAppBarColors

/** A16：线程数、FP16 开关与当前内存预算。 */
@Composable
fun EnhanceSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val nativeReady = remember { EnhanceNative.nativeBuilt && EnhanceNative.init() }
    val cores = remember(nativeReady) { if (nativeReady) EnhanceNative.detectedCoresSafe() else 0 }
    val fp16Supported = remember(nativeReady) { nativeReady && EnhanceNative.fp16SupportedSafe() }
    val fallback = remember(nativeReady) { nativeReady && EnhanceNative.fp16FallbackTriggeredSafe() }
    var threads by remember { mutableIntStateOf(EnhanceSettings.threadsChoice(context)) }
    var fp16 by remember { mutableStateOf(EnhanceSettings.fp16Requested(context)) }
    val budget = remember { EnhanceBudget.current(context) }
    val bottom = LocalToolsBottomPadding.current
    val options = remember(cores) {
        listOf(EnhanceTuning.THREADS_AUTO) + EnhanceTuning.threadOptions(cores).take(8)
    }

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("增强设置") },
                navigationIcon = { TopBarBackButton(onClick = onBack) },
                colors = expressiveTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(bottom = bottom + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TonalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("线程数", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            options.forEach { option ->
                                FilterChip(
                                    selected = threads == option,
                                    onClick = {
                                        threads = option
                                        EnhanceSettings.setThreadsChoice(context, option)
                                        EnhanceSettings.applyToNative(context)
                                    },
                                    label = { Text(EnhanceTuning.threadChoiceLabel(option)) }
                                )
                            }
                        }
                        Text(
                            text = if (nativeReady) {
                                "检测到 " + cores.toString() + " 个逻辑核，当前生效 " +
                                    EnhanceNative.effectiveThreadsSafe().toString() + " 线程"
                            } else {
                                "原生增强库不可用，设置将在下次任务时生效"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                SwitchItem(
                    title = "FP16 半精度",
                    summary = when {
                        !fp16Supported -> "当前设备或构建不支持 FP16"
                        fallback -> "已因误差超阈值自动回退 FP32"
                        else -> "开启后以半精度推理，速度更快、内存更省"
                    },
                    checked = fp16 && fp16Supported,
                    enabled = fp16Supported,
                    onCheckedChange = { value ->
                        fp16 = value
                        EnhanceSettings.setFp16Requested(context, value)
                        EnhanceSettings.applyToNative(context)
                    }
                )
            }
            item {
                TonalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("内存预算", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "当前预算 " + EnhanceBudget.describe(budget) +
                                "（按设备可用内存的 35% 推导，夹在 96–384 MB）",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "每像素系数仍为推算值，尚未在真机实测",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
