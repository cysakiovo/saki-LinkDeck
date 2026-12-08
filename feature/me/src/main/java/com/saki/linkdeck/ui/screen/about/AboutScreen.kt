// Modified by saki-LinkDeck, 2026-12-08: renamed package
package com.saki.linkdeck.ui.screen.about

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.core.common.BuildConfig
import com.saki.linkdeck.feature.me.R as MeR
import com.saki.linkdeck.me.about.AboutContent
import com.saki.linkdeck.ui.component.markdown.MarkdownContent
import com.saki.linkdeck.ui.navigation3.LocalNavigator
import com.saki.linkdeck.ui.navigation3.Route
import com.saki.linkdeck.ui.screen.me.MeListItem
import com.saki.linkdeck.ui.screen.me.MePageScaffold
import com.saki.linkdeck.ui.screen.me.MeSection
import com.saki.linkdeck.ui.screen.perf.PerfPage
import com.saki.linkdeck.ui.screen.update.UpdatePage

private enum class AboutSubPage { None, Licenses, Provenance, Update, Perf }

/** 关于页：版本与构建信息、许可、来源台账、免责声明、检查更新。版本号连点 7 次或长按进入性能跑分。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AboutScreen() {
    val navigator = LocalNavigator.current
    val uriHandler = LocalUriHandler.current
    var subPage by remember { mutableStateOf(AboutSubPage.None) }
    var tapCount by remember { mutableIntStateOf(0) }

    if (subPage == AboutSubPage.Licenses) {
        LicensesPage(onBack = { subPage = AboutSubPage.None })
        return
    }
    if (subPage == AboutSubPage.Provenance) {
        ProvenancePage(onBack = { subPage = AboutSubPage.None })
        return
    }
    if (subPage == AboutSubPage.Update) {
        UpdatePage(onBack = { subPage = AboutSubPage.None })
        return
    }
    if (subPage == AboutSubPage.Perf) {
        PerfPage(onBack = { subPage = AboutSubPage.None })
        return
    }

    val versionCard: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        tapCount += 1
                        if (tapCount >= 7) {
                            tapCount = 0
                            subPage = AboutSubPage.Perf
                        }
                    },
                    onLongClick = {
                        tapCount = 0
                        subPage = AboutSubPage.Perf
                    },
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(text = AboutContent.APP_NAME, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(MeR.string.me_about_version, BuildConfig.APP_VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(MeR.string.me_about_version_code, BuildConfig.APP_VERSION_CODE),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    val buildInfoRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_about_build_info),
            summary = stringResource(
                MeR.string.me_about_build_info_summary,
                BuildConfig.APP_APPLICATION_ID,
                AboutContent.MIN_SDK,
                AboutContent.TARGET_SDK,
            ),
            icon = Icons.Rounded.Info,
            enabled = false,
        )
    }
    val licensesRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_about_licenses),
            summary = stringResource(MeR.string.me_about_licenses_summary),
            icon = Icons.Rounded.VerifiedUser,
            onClick = { subPage = AboutSubPage.Licenses },
        )
    }
    val provenanceRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_about_provenance),
            summary = stringResource(MeR.string.me_about_provenance_summary),
            icon = Icons.Rounded.Description,
            onClick = { subPage = AboutSubPage.Provenance },
        )
    }
    val disclaimerRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_about_disclaimer),
            summary = stringResource(MeR.string.me_about_disclaimer_summary),
            icon = Icons.Rounded.Gavel,
            onClick = { navigator.push(Route.Disclaimer) },
        )
    }
    val updateRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_about_check_update),
            summary = stringResource(MeR.string.me_about_check_update_summary),
            icon = Icons.Rounded.SystemUpdate,
            onClick = { subPage = AboutSubPage.Update },
        )
    }
    val sourceRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_about_source),
            summary = stringResource(MeR.string.me_about_source_summary),
            icon = Icons.Rounded.Link,
            onClick = { uriHandler.openUri(AboutContent.SOURCE_URL) },
        )
    }

    MePageScaffold(title = stringResource(MeR.string.me_about_title), onBack = { navigator.pop() }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            versionCard()
            MeSection(items = listOf(buildInfoRow))
            MeSection(items = listOf(licensesRow, provenanceRow, disclaimerRow, updateRow, sourceRow))
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LicensesPage(onBack: () -> Unit) {
    val rows: List<@Composable () -> Unit> = AboutContent.licenses.map { entry ->
        val row: @Composable () -> Unit = {
            MeListItem(title = entry.name, summary = entry.license, enabled = false)
        }
        row
    }
    MePageScaffold(title = stringResource(MeR.string.me_about_licenses), onBack = onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            MeSection(items = rows)
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProvenancePage(onBack: () -> Unit) {
    val markdown = remember { AboutContent.provenanceSummary.joinToString("\n\n") { "- " + it } }
    MePageScaffold(title = stringResource(MeR.string.me_about_provenance), onBack = onBack) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Box(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                MarkdownContent(content = markdown, isMarkdown = true)
            }
        }
    }
}
