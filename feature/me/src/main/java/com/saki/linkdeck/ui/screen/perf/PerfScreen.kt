// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.screen.perf

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.feature.me.R as MeR
import com.saki.linkdeck.me.perf.PerfBenchmark
import com.saki.linkdeck.me.perf.PerfResult
import com.saki.linkdeck.ui.screen.me.MeListItem
import com.saki.linkdeck.ui.screen.me.MePageScaffold
import com.saki.linkdeck.ui.screen.me.MeSection
import kotlinx.coroutines.launch

/** 隐藏入口：性能跑分。仅本地计算，不联网。 */
@Composable
fun PerfPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PerfResult?>(null) }
    var failed by remember { mutableStateOf(false) }

    val runRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_about_perf_run),
            summary = if (running) stringResource(MeR.string.me_about_perf_running) else null,
            icon = Icons.Rounded.Speed,
            enabled = !running,
            onClick = {
                running = true
                failed = false
                scope.launch {
                    val outcome = runCatching { PerfBenchmark.run(context) }.getOrNull()
                    result = outcome
                    failed = outcome == null
                    running = false
                }
            },
        )
    }
    val resultRows: List<@Composable () -> Unit> = buildList<@Composable () -> Unit> {
        val current = result
        if (current != null) {
            val durationRow: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(MeR.string.me_about_perf_duration),
                    summary = stringResource(MeR.string.me_about_perf_duration_value, current.durationMs),
                    enabled = false,
                )
            }
            val intRow: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(MeR.string.me_about_perf_int),
                    summary = stringResource(MeR.string.me_about_perf_int_value, current.integerIterationsPerMs),
                    enabled = false,
                )
            }
            val shaRow: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(MeR.string.me_about_perf_sha),
                    summary = stringResource(MeR.string.me_about_perf_sha_value, current.sha256MBps),
                    enabled = false,
                )
            }
            val memRow: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(MeR.string.me_about_perf_mem),
                    summary = stringResource(MeR.string.me_about_perf_mem_value, current.memAvailMB),
                    enabled = false,
                )
            }
            add(durationRow)
            add(intRow)
            add(shaRow)
            add(memRow)
        }
        if (failed) {
            val failRow: @Composable () -> Unit = {
                MeListItem(
                    title = stringResource(MeR.string.me_about_perf_failed),
                    enabled = false,
                )
            }
            add(failRow)
        }
    }

    MePageScaffold(title = stringResource(MeR.string.me_about_perf_title), onBack = onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            MeSection(items = listOf(runRow))
            MeSection(items = resultRows)
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
