// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.screen.me

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saki.linkdeck.me.announcement.AnnouncementRepository
import com.saki.linkdeck.me.promotion.PromotionSection
import com.saki.linkdeck.core.ui.R
import com.saki.linkdeck.ui.LocalUiMode
import com.saki.linkdeck.ui.UiMode
import com.saki.linkdeck.ui.component.material.SegmentedColumn
import com.saki.linkdeck.ui.component.material.SegmentedListItem
import com.saki.linkdeck.ui.component.material.TopBarBackButton
import com.saki.linkdeck.ui.navigation3.LocalNavigator
import com.saki.linkdeck.ui.navigation3.Route
import com.saki.linkdeck.ui.theme.LocalEnableBlur
import com.saki.linkdeck.ui.util.BlurredBar
import com.saki.linkdeck.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private data class MeScreenActions(
    val onBack: () -> Unit,
    val onAnnouncement: () -> Unit,
    val onDisclaimer: () -> Unit,
    val onSettings: () -> Unit,
    val onAbout: () -> Unit,
    val onColorPalette: () -> Unit,
    val onPermissions: () -> Unit,
    val onPersonalize: () -> Unit,
    val announcementBadge: Boolean = false,
)

/**
 * "Me" page: the avatar entry of the main screen.
 *
 * Announcements and the disclaimer are placeholders in M0 (implemented in M6);
 * settings, about, color palette and permissions are the pages kept from the UI kit.
 */
@Composable
fun MeScreen() {
    val navigator = LocalNavigator.current
    val hasUnreadImportant by AnnouncementRepository.unreadImportant.collectAsStateWithLifecycle()
    val actions = MeScreenActions(
        onBack = dropUnlessResumed { navigator.pop() },
        onAnnouncement = dropUnlessResumed { navigator.push(Route.Announcement) },
        onDisclaimer = dropUnlessResumed { navigator.push(Route.Disclaimer) },
        onSettings = dropUnlessResumed { navigator.push(Route.Settings) },
        onAbout = dropUnlessResumed { navigator.push(Route.About) },
        onColorPalette = dropUnlessResumed { navigator.push(Route.ColorPalette) },
        onPermissions = dropUnlessResumed { navigator.push(Route.Permissions) },
        onPersonalize = dropUnlessResumed { navigator.push(Route.Personalize) },
        announcementBadge = hasUnreadImportant,
    )
    when (LocalUiMode.current) {
        UiMode.Miuix -> MeScreenMiuix(actions)
        UiMode.Material -> MeScreenMaterial(actions)
    }
}

@Composable
private fun MeItemMiuix(
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    icon: ImageVector,
    badge: Boolean = false,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = stringResource(titleRes),
        summary = stringResource(summaryRes),
        startAction = {
            Box(modifier = Modifier.padding(end = 6.dp)) {
                MiuixIcon(
                    imageVector = icon,
                    contentDescription = stringResource(titleRes),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
                if (badge) {
                    MeEntryBadge(modifier = Modifier.align(Alignment.TopEnd))
                }
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun MeScreenMiuix(actions: MeScreenActions) {
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    val barColor = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface

    MiuixScaffold(
        topBar = {
            BlurredBar(backdrop) {
                MiuixTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.me_title),
                    navigationIcon = {
                        MiuixIconButton(onClick = actions.onBack) {
                            val layoutDirection = LocalLayoutDirection.current
                            MiuixIcon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = null,
                                modifier = Modifier.graphicsLayer {
                                    if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                                },
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars
            .add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    MiuixCard(modifier = Modifier.padding(top = 12.dp).fillMaxWidth()) {
                        MeItemMiuix(
                            titleRes = R.string.me_announcement,
                            summaryRes = R.string.me_announcement_summary,
                            icon = Icons.Rounded.Campaign,
                            badge = actions.announcementBadge,
                            onClick = actions.onAnnouncement,
                        )
                        MeItemMiuix(
                            titleRes = R.string.me_disclaimer,
                            summaryRes = R.string.me_disclaimer_summary,
                            icon = Icons.Rounded.Gavel,
                            onClick = actions.onDisclaimer,
                        )
                    }
                }
                item {
                    MiuixCard(modifier = Modifier.padding(top = 12.dp).fillMaxWidth()) {
                        MeItemMiuix(
                            titleRes = R.string.me_settings,
                            summaryRes = R.string.me_settings_summary,
                            icon = Icons.Rounded.Settings,
                            onClick = actions.onSettings,
                        )
                        MeItemMiuix(
                            titleRes = R.string.me_about,
                            summaryRes = R.string.me_about_summary,
                            icon = Icons.Rounded.Info,
                            onClick = actions.onAbout,
                        )
                        MeItemMiuix(
                            titleRes = R.string.me_palette,
                            summaryRes = R.string.me_palette_summary,
                            icon = Icons.Rounded.Palette,
                            onClick = actions.onColorPalette,
                        )
                        MeItemMiuix(
                            titleRes = R.string.me_permission,
                            summaryRes = R.string.me_permission_summary,
                            icon = Icons.Rounded.Security,
                            onClick = actions.onPermissions,
                        )
                        MeItemMiuix(
                            titleRes = R.string.me_personalize,
                            summaryRes = R.string.me_personalize_summary,
                            icon = Icons.Rounded.Tune,
                            onClick = actions.onPersonalize,
                        )
                    }
                }
                item {
                    PromotionSection()
                }
            }
        }
    }
}

@Composable
private fun MeItemMaterial(
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    icon: ImageVector,
    badge: Boolean = false,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        headlineContent = { Text(text = stringResource(titleRes)) },
        supportingContent = { Text(text = stringResource(summaryRes)) },
        leadingContent = {
            Icon(imageVector = icon, contentDescription = stringResource(titleRes))
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (badge) {
                    MeEntryBadge(modifier = Modifier.padding(end = 6.dp))
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                )
            }
        },
    )
}

@Composable
private fun MeScreenMaterial(actions: MeScreenActions) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(text = stringResource(R.string.me_title)) },
                navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                windowInsets = WindowInsets.safeDrawing
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SegmentedColumn(
                    content = listOf(
                        {
                            MeItemMaterial(
                                titleRes = R.string.me_announcement,
                                summaryRes = R.string.me_announcement_summary,
                                icon = Icons.Rounded.Campaign,
                                badge = actions.announcementBadge,
                                onClick = actions.onAnnouncement,
                            )
                        },
                        {
                            MeItemMaterial(
                                titleRes = R.string.me_disclaimer,
                                summaryRes = R.string.me_disclaimer_summary,
                                icon = Icons.Rounded.Gavel,
                                onClick = actions.onDisclaimer,
                            )
                        },
                    ),
                )
            }
            item {
                SegmentedColumn(
                    content = listOf(
                        {
                            MeItemMaterial(
                                titleRes = R.string.me_settings,
                                summaryRes = R.string.me_settings_summary,
                                icon = Icons.Rounded.Settings,
                                onClick = actions.onSettings,
                            )
                        },
                        {
                            MeItemMaterial(
                                titleRes = R.string.me_about,
                                summaryRes = R.string.me_about_summary,
                                icon = Icons.Rounded.Info,
                                onClick = actions.onAbout,
                            )
                        },
                        {
                            MeItemMaterial(
                                titleRes = R.string.me_palette,
                                summaryRes = R.string.me_palette_summary,
                                icon = Icons.Rounded.Palette,
                                onClick = actions.onColorPalette,
                            )
                        },
                        {
                            MeItemMaterial(
                                titleRes = R.string.me_permission,
                                summaryRes = R.string.me_permission_summary,
                                icon = Icons.Rounded.Security,
                                onClick = actions.onPermissions,
                            )
                        },
                        {
                            MeItemMaterial(
                                titleRes = R.string.me_personalize,
                                summaryRes = R.string.me_personalize_summary,
                                icon = Icons.Rounded.Tune,
                                onClick = actions.onPersonalize,
                            )
                        },
                    ),
                )
            }
            item {
                PromotionSection()
            }
        }
    }
}

@Composable
private fun MeEntryBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .background(color = MaterialTheme.colorScheme.error, shape = CircleShape),
    )
}
