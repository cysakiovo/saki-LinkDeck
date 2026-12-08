// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** 安装更新包：ACTION_VIEW + 本模块自己的 FileProvider（只暴露 cacheDir/updates）。 */
object UpdateInstaller {
    const val AUTHORITY_SUFFIX = ".updateprovider"
    private const val APK_MIME = "application/vnd.android.package-archive"

    fun authority(context: Context): String = context.packageName + AUTHORITY_SUFFIX

    fun installIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun install(context: Context, file: File) {
        context.startActivity(installIntent(context, file))
    }
}
