// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.component.bottombar

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.ui.graphics.vector.ImageVector
import com.saki.linkdeck.core.ui.R

/**
 * Main pager destinations, shared by the bottom bar and the navigation rail.
 *
 * The order of the entries is the page order of the main pager.
 */
enum class MainDestination(
    @get:StringRes val label: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Video(R.string.tab_video, Icons.Filled.Videocam, Icons.Outlined.Videocam),
    Files(R.string.tab_files, Icons.Filled.Folder, Icons.Outlined.Folder),
    Live(R.string.tab_live, Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    Tools(R.string.tab_tools, Icons.Filled.Build, Icons.Outlined.Build),
    Photo(R.string.tab_photo, Icons.Filled.Photo, Icons.Outlined.Photo);

    /** Icon used by the Miuix bar/rail, which does not switch between two icon states. */
    val icon: ImageVector get() = unselectedIcon
}
