// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.screen.disclaimer

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.dropUnlessResumed
import com.saki.linkdeck.feature.me.R
import com.saki.linkdeck.me.announcement.Announcement
import com.saki.linkdeck.me.announcement.AnnouncementRepository
import com.saki.linkdeck.me.disclaimer.DisclaimerContent
import com.saki.linkdeck.ui.component.markdown.MarkdownContent
import com.saki.linkdeck.ui.navigation3.LocalNavigator
import com.saki.linkdeck.ui.screen.me.MePageScaffold
import kotlinx.coroutines.launch

/** 「我的 → 免责声明」：随时重看内置文案。 */
@Composable
fun DisclaimerScreen() {
    val navigator = LocalNavigator.current
    val text = remember { DisclaimerContent.loadText() }
    MePageScaffold(
        title = stringResource(R.string.me_disclaimer_title),
        onBack = dropUnlessResumed { navigator.pop() },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (text == null) {
                Text(
                    text = stringResource(R.string.me_disclaimer_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    MarkdownContent(content = text, isMarkdown = true)
                }
            }
        }
    }
}

/**
 * 首次启动闸门：未同意当前版本免责声明时只显示确认弹窗，同意后才进入主界面。
 * 同意之后每个进程最多弹出一次未读的 important 公告。
 */
@Composable
fun DisclaimerGate(content: @Composable () -> Unit) {
    var accepted by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(Unit) { accepted = DisclaimerContent.acceptedVersion() }
    val current = accepted
    when {
        current == null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        DisclaimerContent.needsConsent(current) -> ConsentDialog(
            onAgree = {
                scope.launch {
                    DisclaimerContent.accept()
                    accepted = DisclaimerContent.CURRENT_VERSION
                }
            },
            onQuit = { (context as? Activity)?.finish() },
        )
        else -> {
            content()
            ImportantAnnouncementPopup()
        }
    }
}

@Composable
private fun ConsentDialog(onAgree: () -> Unit, onQuit: () -> Unit) {
    val text = remember { DisclaimerContent.loadText() }
    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.me_disclaimer_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Box(modifier = Modifier.padding(top = 12.dp).heightIn(max = 420.dp)) {
                    if (text == null) {
                        Text(
                            text = stringResource(R.string.me_disclaimer_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        MarkdownContent(content = text, isMarkdown = true)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onQuit) { Text(stringResource(R.string.me_disclaimer_quit)) }
                    Button(onClick = onAgree, modifier = Modifier.padding(start = 8.dp)) {
                        Text(stringResource(R.string.me_disclaimer_agree))
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportantAnnouncementPopup() {
    var attempted by rememberSaveable { mutableStateOf(false) }
    var item by remember { mutableStateOf<Announcement?>(null) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(Unit) {
        if (attempted) return@LaunchedEffect
        attempted = true
        AnnouncementRepository.refresh()
        item = AnnouncementRepository.firstUnreadImportant()
    }
    val current = item ?: return
    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(text = current.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = current.date,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Box(modifier = Modifier.padding(top = 12.dp).heightIn(max = 360.dp)) {
                    MarkdownContent(content = current.body, isMarkdown = true)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    val url = current.url
                    if (url != null) {
                        TextButton(onClick = { runCatching { uriHandler.openUri(url) } }) {
                            Text(stringResource(R.string.me_announcement_open_link))
                        }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                AnnouncementRepository.markRead(current.id)
                                item = null
                            }
                        },
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
                        Text(stringResource(R.string.me_announcement_ack))
                    }
                }
            }
        }
    }
}
