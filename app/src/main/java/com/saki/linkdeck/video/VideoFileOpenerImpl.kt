// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 已下载文件的打开与分享）
package com.saki.linkdeck.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.saki.linkdeck.core.common.video.VideoFileOpener
import java.io.File

/** 用应用内 FileProvider 授权外部应用读取 filesDir/video 下的文件。 */
class VideoFileOpenerImpl : VideoFileOpener {

    override fun open(context: Context, path: String): Boolean = launch(context, path) { uri, mime ->
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    override fun share(context: Context, path: String): Boolean = launch(context, path) { uri, mime ->
        Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun launch(context: Context, path: String, build: (Uri, String) -> Intent): Boolean {
        val file = File(path)
        if (!file.isFile) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
            context.startActivity(Intent.createChooser(build(uri, mime), null))
            true
        }.getOrDefault(false)
    }
}
