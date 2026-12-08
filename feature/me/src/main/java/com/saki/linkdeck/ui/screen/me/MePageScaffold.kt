// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.screen.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.ui.LocalUiMode
import com.saki.linkdeck.ui.UiMode
import com.saki.linkdeck.ui.component.material.SegmentedColumn
import com.saki.linkdeck.ui.component.material.SegmentedDropdownItem
import com.saki.linkdeck.ui.component.material.SegmentedListItem
import com.saki.linkdeck.ui.component.material.SegmentedSwitchItem
import com.saki.linkdeck.ui.component.material.TopBarBackButton
import com.saki.linkdeck.ui.theme.LocalEnableBlur
import com.saki.linkdeck.ui.util.BlurredBar
import com.saki.linkdeck.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「我的」模块的通用页面骨架：Miuix / Material 双实现，沿用现有液态玻璃顶栏与主题色。
 *
 * content 收到的是脚手架的 innerPadding，由调用方自己决定滚动容器。
 */
@Composable
fun MePageScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (LocalUiMode.current == UiMode.Material) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = { if (onBack != null) TopBarBackButton(onBack) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    windowInsets = WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                )
            },
            containerColor = MaterialTheme.colorScheme.surface,
        ) { innerPadding ->
            content(innerPadding)
        }
    } else {
        val scrollBehavior = MiuixScrollBehavior()
        val backdrop = rememberBlurBackdrop(LocalEnableBlur.current)
        val barColor = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface
        MiuixScaffold(
            topBar = {
                BlurredBar(backdrop) {
                    MiuixTopAppBar(
                        color = barColor,
                        title = title,
                        navigationIcon = {
                            if (onBack != null) MiuixIconButton(onClick = onBack) {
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
                content(innerPadding)
            }
        }
    }
}

/** 分组容器：Miuix 用 Card，Material 用 SegmentedColumn。 */
@Composable
fun MeSection(
    items: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
    title: String = "",
) {
    if (items.isEmpty()) return
    if (LocalUiMode.current == UiMode.Material) {
        SegmentedColumn(
            modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            title = title,
            content = items,
        )
    } else {
        MiuixCard(modifier = modifier.padding(top = 12.dp).fillMaxWidth()) {
            items.forEach { it() }
        }
    }
}

/** 箭头条目。禁用时点击无效，原因写在 summary 里。 */
@Composable
fun MeListItem(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    badge: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit = { },
) {
    if (LocalUiMode.current == UiMode.Material) {
        SegmentedListItem(
            onClick = if (enabled) onClick else null,
            enabled = enabled,
            headlineContent = { Text(title) },
            supportingContent = { if (summary != null) Text(summary) },
            leadingContent = { if (icon != null) Icon(icon, contentDescription = title) },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (badge) MeRedDot()
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            },
        )
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            ArrowPreference(
                title = title,
                summary = summary.orEmpty(),
                startAction = {
                    if (icon != null) {
                        MiuixIcon(
                            imageVector = icon,
                            contentDescription = title,
                            modifier = Modifier.padding(end = 6.dp),
                            tint = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                },
                onClick = if (enabled) onClick else { },
            )
            if (badge) MeRedDot(modifier = Modifier.align(Alignment.TopEnd))
        }
    }
}

/** 开关条目。禁用时点击无效，原因写在 summary 里。 */
@Composable
fun MeSwitchItem(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (LocalUiMode.current == UiMode.Material) {
        SegmentedSwitchItem(
            icon = icon,
            title = title,
            summary = summary,
            checked = checked,
            enabled = enabled,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
        )
    } else {
        SwitchPreference(
            title = title,
            summary = summary.orEmpty(),
            startAction = {
                if (icon != null) {
                    MiuixIcon(
                        imageVector = icon,
                        contentDescription = title,
                        modifier = Modifier.padding(end = 6.dp),
                        tint = MiuixTheme.colorScheme.onBackground,
                    )
                }
            },
            checked = checked,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
        )
    }
}

/** 下拉条目。 */
@Composable
fun MeDropdownItem(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    items: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    onItemSelected: (Int) -> Unit,
) {
    if (LocalUiMode.current == UiMode.Material) {
        SegmentedDropdownItem(
            icon = icon,
            title = title,
            summary = summary,
            items = items,
            enabled = enabled,
            selectedIndex = selectedIndex,
            onItemSelected = { if (enabled) onItemSelected(it) },
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            summary = summary.orEmpty(),
            items = items,
            startAction = {
                if (icon != null) {
                    MiuixIcon(
                        imageVector = icon,
                        contentDescription = title,
                        modifier = Modifier.padding(end = 6.dp),
                        tint = MiuixTheme.colorScheme.onBackground,
                    )
                }
            },
            selectedIndex = selectedIndex,
            onSelectedIndexChange = { if (enabled) onItemSelected(it) },
        )
    }
}

@Composable
private fun MeRedDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(end = 4.dp)
            .size(8.dp)
            .background(MaterialTheme.colorScheme.error, CircleShape),
    )
}
