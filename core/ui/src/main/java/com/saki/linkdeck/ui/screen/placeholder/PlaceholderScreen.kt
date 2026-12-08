// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.screen.placeholder

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.saki.linkdeck.core.ui.R
import com.saki.linkdeck.ui.LocalUiMode
import com.saki.linkdeck.ui.UiMode
import com.saki.linkdeck.ui.component.material.TonalCard
import com.saki.linkdeck.ui.component.material.TopBarBackButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Placeholder page: a title plus a "under development" hint.
 *
 * Used as the content of a main pager tab ([bottomInnerPadding] is the space
 * taken by the bottom bar) and as a secondary page when [onBack] is provided.
 */
@Composable
fun PlaceholderPager(
    @StringRes titleRes: Int,
    bottomInnerPadding: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> PlaceholderMiuix(titleRes, bottomInnerPadding, onBack)
        UiMode.Material -> PlaceholderMaterial(titleRes, bottomInnerPadding, onBack)
    }
}

@Composable
private fun PlaceholderMiuix(
    @StringRes titleRes: Int,
    bottomInnerPadding: Dp,
    onBack: (() -> Unit)?,
) {
    val scrollBehavior = MiuixScrollBehavior()
    MiuixScaffold(
        topBar = {
            MiuixTopAppBar(
                color = MiuixTheme.colorScheme.surface,
                title = stringResource(titleRes),
                navigationIcon = {
                    if (onBack != null) {
                        MiuixIconButton(onClick = onBack) {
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
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars
            .add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(bottom = bottomInnerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiuixText(
                    text = stringResource(titleRes),
                    color = MiuixTheme.colorScheme.onBackground,
                )
                MiuixText(
                    text = stringResource(R.string.developing),
                    color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun PlaceholderMaterial(
    @StringRes titleRes: Int,
    bottomInnerPadding: Dp,
    onBack: (() -> Unit)?,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(titleRes)) },
                navigationIcon = {
                    if (onBack != null) {
                        TopBarBackButton(onClick = onBack)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(bottom = bottomInnerPadding),
            contentAlignment = Alignment.Center,
        ) {
            TonalCard(modifier = Modifier.padding(horizontal = 24.dp)) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.developing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
