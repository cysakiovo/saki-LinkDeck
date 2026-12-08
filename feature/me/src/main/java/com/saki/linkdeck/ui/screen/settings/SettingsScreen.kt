// Modified by saki-LinkDeck, 2026-12-08: renamed package
package com.saki.linkdeck.ui.screen.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saki.linkdeck.core.common.BuildConfig
import com.saki.linkdeck.data.settings.MeCacheManager
import com.saki.linkdeck.feature.me.R as MeR
import com.saki.linkdeck.me.diagnostics.DiagnosticsCollector
import com.saki.linkdeck.me.settings.EnhanceAvailability
import com.saki.linkdeck.me.settings.LanguageSwitcher
import com.saki.linkdeck.ui.LocalUiMode
import com.saki.linkdeck.ui.UiMode
import com.saki.linkdeck.ui.component.dialog.rememberConfirmDialog
import com.saki.linkdeck.ui.navigation3.Navigator
import com.saki.linkdeck.ui.navigation3.Route
import com.saki.linkdeck.ui.screen.me.MeDropdownItem
import com.saki.linkdeck.ui.screen.me.MeListItem
import com.saki.linkdeck.ui.screen.me.MePageScaffold
import com.saki.linkdeck.ui.screen.me.MeSection
import com.saki.linkdeck.ui.screen.me.MeSwitchItem
import com.saki.linkdeck.ui.screen.update.UpdatePage
import com.saki.linkdeck.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

private const val SHARE_TEXT_LIMIT = 60_000

@Composable
fun SettingPager(
    navigator: Navigator,
    bottomInnerPadding: Dp
) {
    val viewModel = viewModel<SettingsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showUpdate by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    if (showUpdate) {
        UpdatePage(onBack = { showUpdate = false })
        return
    }

    val actions = SettingsScreenActions(
        onSetCheckUpdate = viewModel::setCheckUpdate,
        onOpenTheme = { navigator.push(Route.Personalize) },
        onSetUiModeIndex = { index ->
            viewModel.setUiMode(if (index == 0) UiMode.Miuix.value else UiMode.Material.value)
        },
        onOpenAbout = { navigator.push(Route.About) },
        onSetNotification = viewModel::setNotificationEnabled,
        onSetLanguageIndex = { index ->
            viewModel.setLanguageTag(LanguageSwitcher.TAGS.getOrElse(index) { LanguageSwitcher.TAG_SYSTEM })
        },
        onOpenUpdate = { showUpdate = true },
        onClearCache = viewModel::clearCache,
        onClearHistory = viewModel::clearHistory,
        onSetEnhanceThreadsIndex = { index ->
            viewModel.setEnhanceThreads(EnhanceAvailability.THREAD_OPTIONS.getOrElse(index) { 4 })
        },
        onSetEnhanceFp16 = viewModel::setEnhanceFp16,
        onSetEnhanceBackendIndex = { index ->
            viewModel.setEnhanceBackend(EnhanceAvailability.BACKEND_OPTIONS.getOrElse(index) { "auto" })
        },
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> SettingPagerMiuix(uiState, actions, bottomInnerPadding)
        UiMode.Material -> SettingPagerMaterial(uiState, actions, bottomInnerPadding)
    }
}

/** 设置页正文。两种 UI 模式共用同一份条目，由 MeSection / MeListItem 各自渲染。 */
@Composable
internal fun SettingsContent(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pending = remember { mutableStateOf<(() -> Unit)?>(null) }
    val confirmDialog = rememberConfirmDialog(onConfirm = { pending.value?.invoke() })

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val report = DiagnosticsCollector.buildReport(context)
                val stream = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
                stream.use { it.write(report.toByteArray()) }
                true
            }.getOrDefault(false)
            Toast.makeText(
                context,
                if (ok) MeR.string.me_settings_diag_saved else MeR.string.me_settings_diag_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val shareDiagnostics: () -> Unit = {
        scope.launch {
            val report = runCatching { DiagnosticsCollector.buildReport(context) }.getOrNull()
            if (report == null) {
                Toast.makeText(context, MeR.string.me_settings_diag_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "saki-LinkDeck " + BuildConfig.APP_VERSION_NAME)
                putExtra(Intent.EXTRA_TEXT, report.take(SHARE_TEXT_LIMIT))
            }
            val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }
                .onFailure { Toast.makeText(context, MeR.string.me_settings_diag_failed, Toast.LENGTH_SHORT).show() }
        }
    }

    val uiModeRow: @Composable () -> Unit = {
        MeDropdownItem(
            title = stringResource(MeR.string.me_settings_ui_mode),
            summary = stringResource(MeR.string.me_settings_ui_mode_summary),
            icon = Icons.Rounded.ViewCarousel,
            items = UiMode.entries.map { it.name },
            selectedIndex = if (uiState.uiMode == UiMode.Material.value) 1 else 0,
            onItemSelected = actions.onSetUiModeIndex,
        )
    }
    val themeRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_settings_theme),
            summary = stringResource(MeR.string.me_settings_theme_summary),
            icon = Icons.Rounded.Palette,
            onClick = actions.onOpenTheme,
        )
    }
    val languageLabels = listOf(
        stringResource(MeR.string.me_settings_language_system),
        stringResource(MeR.string.me_settings_language_zh_hans),
        stringResource(MeR.string.me_settings_language_zh_hant),
        stringResource(MeR.string.me_settings_language_en),
    )
    val languageRow: @Composable () -> Unit = {
        MeDropdownItem(
            title = stringResource(MeR.string.me_settings_language),
            summary = if (uiState.languageSupported) {
                stringResource(MeR.string.me_settings_language_summary)
            } else {
                stringResource(MeR.string.me_settings_language_unsupported)
            },
            icon = Icons.Rounded.Language,
            items = languageLabels,
            selectedIndex = LanguageSwitcher.TAGS.indexOf(uiState.languageTag).coerceAtLeast(0),
            enabled = uiState.languageSupported,
            onItemSelected = actions.onSetLanguageIndex,
        )
    }
    val notificationRow: @Composable () -> Unit = {
        MeSwitchItem(
            title = stringResource(MeR.string.me_settings_notification),
            summary = stringResource(MeR.string.me_settings_notification_summary),
            icon = Icons.Rounded.Notifications,
            checked = uiState.notificationEnabled,
            onCheckedChange = actions.onSetNotification,
        )
    }

    val cacheRow: @Composable () -> Unit = {
        val clearTitle = stringResource(MeR.string.me_settings_cache_clear_title)
        val clearMessage = stringResource(MeR.string.me_settings_cache_clear_message)
        val confirmText = stringResource(MeR.string.me_common_confirm)
        val cancelText = stringResource(MeR.string.me_common_cancel)
        MeListItem(
            title = stringResource(MeR.string.me_settings_cache),
            summary = if (uiState.cacheTotalBytes < 0L) {
                stringResource(MeR.string.me_settings_cache_calculating)
            } else {
                stringResource(
                    MeR.string.me_settings_cache_summary,
                    MeCacheManager.formatBytes(uiState.cacheTotalBytes),
                    MeCacheManager.formatBytes(uiState.cacheImageBytes),
                    MeCacheManager.formatBytes(uiState.cacheDownloadBytes),
                    MeCacheManager.formatBytes(uiState.cacheVideoTempBytes),
                )
            },
            icon = Icons.Rounded.CleaningServices,
            enabled = !uiState.busy,
            onClick = {
                pending.value = actions.onClearCache
                confirmDialog.showConfirm(
                    title = clearTitle,
                    content = clearMessage,
                    confirm = confirmText,
                    dismiss = cancelText,
                )
            },
        )
    }
    val historyRow: @Composable () -> Unit = {
        val clearTitle = stringResource(MeR.string.me_settings_history_clear_title)
        val clearMessage = stringResource(MeR.string.me_settings_history_clear_message)
        val confirmText = stringResource(MeR.string.me_common_confirm)
        val cancelText = stringResource(MeR.string.me_common_cancel)
        MeListItem(
            title = stringResource(MeR.string.me_settings_history),
            summary = stringResource(MeR.string.me_settings_history_summary, uiState.historyCount),
            icon = Icons.Rounded.DeleteSweep,
            enabled = !uiState.busy,
            onClick = {
                pending.value = actions.onClearHistory
                confirmDialog.showConfirm(
                    title = clearTitle,
                    content = clearMessage,
                    confirm = confirmText,
                    dismiss = cancelText,
                )
            },
        )
    }

    val diagShareRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_settings_diag_share),
            summary = stringResource(MeR.string.me_settings_diag_share_summary),
            icon = Icons.Rounded.Share,
            onClick = shareDiagnostics,
        )
    }
    val diagSaveRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_settings_diag_save),
            summary = stringResource(MeR.string.me_settings_diag_save_summary),
            icon = Icons.Rounded.Save,
            onClick = { saver.launch("saki-LinkDeck-diagnostics.txt") },
        )
    }

    val enhanceDisabledRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_settings_enhance),
            summary = stringResource(MeR.string.me_settings_enhance_unavailable),
            icon = Icons.Rounded.Tune,
            enabled = false,
        )
    }
    val enhanceThreadsRow: @Composable () -> Unit = {
        MeDropdownItem(
            title = stringResource(MeR.string.me_settings_enhance_threads),
            summary = stringResource(MeR.string.me_settings_enhance_threads_summary),
            icon = Icons.Rounded.Tune,
            items = EnhanceAvailability.THREAD_OPTIONS.map { it.toString() },
            selectedIndex = EnhanceAvailability.THREAD_OPTIONS.indexOf(uiState.enhanceThreads).coerceAtLeast(0),
            onItemSelected = actions.onSetEnhanceThreadsIndex,
        )
    }
    val enhanceFp16Row: @Composable () -> Unit = {
        MeSwitchItem(
            title = stringResource(MeR.string.me_settings_enhance_fp16),
            summary = stringResource(MeR.string.me_settings_enhance_fp16_summary),
            icon = Icons.Rounded.Tune,
            checked = uiState.enhanceFp16,
            onCheckedChange = actions.onSetEnhanceFp16,
        )
    }
    val enhanceBackendRow: @Composable () -> Unit = {
        MeDropdownItem(
            title = stringResource(MeR.string.me_settings_enhance_backend),
            summary = stringResource(MeR.string.me_settings_enhance_backend_summary),
            icon = Icons.Rounded.Tune,
            items = EnhanceAvailability.BACKEND_OPTIONS,
            selectedIndex = EnhanceAvailability.BACKEND_OPTIONS.indexOf(uiState.enhanceBackend).coerceAtLeast(0),
            onItemSelected = actions.onSetEnhanceBackendIndex,
        )
    }
    val enhanceRows: List<@Composable () -> Unit> = if (uiState.enhanceAvailable) {
        listOf(enhanceThreadsRow, enhanceFp16Row, enhanceBackendRow)
    } else {
        listOf(enhanceDisabledRow)
    }

    val updateRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_settings_update),
            summary = stringResource(MeR.string.me_settings_update_summary),
            icon = Icons.Rounded.SystemUpdate,
            onClick = actions.onOpenUpdate,
        )
    }
    val aboutRow: @Composable () -> Unit = {
        MeListItem(
            title = stringResource(MeR.string.me_settings_about),
            summary = stringResource(MeR.string.me_settings_about_summary),
            icon = Icons.Rounded.Info,
            onClick = actions.onOpenAbout,
        )
    }

    MePageScaffold(title = stringResource(MeR.string.me_settings_title), onBack = null) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(bottom = bottomInnerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            MeSection(
                title = stringResource(MeR.string.me_settings_section_general),
                items = listOf(uiModeRow, themeRow, languageRow, notificationRow),
            )
            MeSection(
                title = stringResource(MeR.string.me_settings_section_storage),
                items = listOf(cacheRow, historyRow),
            )
            MeSection(
                title = stringResource(MeR.string.me_settings_section_diagnostics),
                items = listOf(diagShareRow, diagSaveRow),
            )
            MeSection(
                title = stringResource(MeR.string.me_settings_section_enhance),
                items = enhanceRows,
            )
            MeSection(
                title = stringResource(MeR.string.me_settings_section_about),
                items = listOf(updateRow, aboutRow),
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
