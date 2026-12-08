// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.inspector.frame.FrameExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A08 截帧：纯 Media3 FrameExtractor 取帧 → JPG。 */
object FrameGrabber {

    const val JPEG_QUALITY = 95

    @OptIn(markerClass = [UnstableApi::class])
    suspend fun grab(
        context: Context,
        uri: Uri,
        positionMs: Long,
        target: OutputTarget,
        displayName: String,
    ): Uri {
        val mediaItem = MediaItem.Builder().setUri(uri).build()
        val extractor = FrameExtractor.Builder(context, mediaItem).build()
        val temp = OutputPublisher.createTempFile(context, ".jpg")
        try {
            val bitmap: Bitmap = withContext(Dispatchers.IO) {
                extractor.getFrame(positionMs.coerceAtLeast(0L)).get().bitmap
            }
            withContext(Dispatchers.IO) {
                temp.outputStream().use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                        throw MediaToolException(MediaToolError.Unknown("无法编码 JPG"))
                    }
                }
            }
            return OutputPublisher.publish(context, temp, target, displayName, "image/jpeg")
        } catch (t: Throwable) {
            throw if (t is MediaToolException) t else MediaToolException(MediaToolErrors.fromThrowable(t))
        } finally {
            try {
                extractor.close()
            } catch (ignored: Throwable) {
                // 忽略
            }
            temp.delete()
        }
    }
}
