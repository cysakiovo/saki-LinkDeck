// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.unit.Dp
import com.saki.linkdeck.core.theme.BackgroundImageStore
import com.saki.linkdeck.core.theme.ImageBitmapOpener
import com.saki.linkdeck.core.theme.ImageBlur
import com.saki.linkdeck.core.theme.ImageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 背景图片存储实现（docs/ADR-theme-background.md §3.3 / §3.4）。
 *
 * 目录：filesDir/theme/bg/（原图）、filesDir/theme/bg/blur/（离线预模糊缓存）。
 * 单张导入上限 20MB（Q1）。
 */
class BackgroundImageStoreImpl(private val context: Context) : BackgroundImageStore, ImageBitmapOpener {

    private val root: File get() = File(context.filesDir, "theme/bg")
    private val blurDir: File get() = File(root, "blur")

    override suspend fun importFromUri(uri: Uri): ImageSource.LocalFile = withContext(Dispatchers.IO) {
        root.mkdirs()
        val extension = when (context.contentResolver.getType(uri)) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val name = UUID.randomUUID().toString() + "." + extension
        val target = File(root, name)
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法打开所选图片")
        input.use { stream ->
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(BUFFER_BYTES)
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_IMPORT_BYTES) {
                        output.flush()
                        target.delete()
                        throw IOException("图片超过 20MB 上限")
                    }
                    output.write(buffer, 0, read)
                }
            }
        }
        ImageSource.LocalFile(name)
    }

    override suspend fun delete(source: ImageSource) {
        withContext(Dispatchers.IO) {
            when (source) {
                is ImageSource.LocalFile -> File(root, source.relativePath).delete()
                is ImageSource.BuiltIn -> File(root, builtinFileName(source.assetName)).delete()
                is ImageSource.SafUri -> Unit
            }
            clearBlurCache()
        }
    }

    override fun resolve(source: ImageSource): Uri? = when (source) {
        is ImageSource.LocalFile -> {
            val file = File(root, source.relativePath)
            if (file.isFile) Uri.fromFile(file) else null
        }
        is ImageSource.SafUri -> runCatching { Uri.parse(source.uri) }.getOrNull()
        is ImageSource.BuiltIn -> {
            val cached = File(root, builtinFileName(source.assetName))
            if (cached.isFile) {
                Uri.fromFile(cached)
            } else {
                runCatching {
                    root.mkdirs()
                    context.assets.open("wallpapers/" + source.assetName).use { input ->
                        FileOutputStream(cached).use { output -> input.copyTo(output) }
                    }
                    Uri.fromFile(cached)
                }.getOrNull()
            }
        }
    }

    override suspend fun prepareBlurred(source: ImageSource, blurRadius: Dp, maxSizePx: Int): Uri? =
        withContext(Dispatchers.IO) {
            val uri = resolve(source) ?: return@withContext null
            val stamp = fileOf(source)?.lastModified() ?: 0L
            val key = (uri.toString() + "|" + blurRadius.value + "|" + maxSizePx + "|" + stamp)
                .hashCode()
                .toString(16)
            blurDir.mkdirs()
            val cached = File(blurDir, "blur_" + key + ".jpg")
            if (cached.isFile) return@withContext Uri.fromFile(cached)
            val bitmap = open(source, maxSizePx) ?: return@withContext null
            val density = context.resources.displayMetrics.density
            val radiusPx = (blurRadius.value * density * DOWNSCALE_RATIO).roundToInt().coerceAtLeast(1)
            val blurred = ImageBlur.blur(bitmap, radiusPx)
            val written = runCatching {
                FileOutputStream(cached).use { output ->
                    blurred.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                }
            }.isSuccess
            if (blurred !== bitmap) blurred.recycle()
            bitmap.recycle()
            if (!written) return@withContext null
            trimBlurCache()
            Uri.fromFile(cached)
        }

    override suspend fun open(source: ImageSource, maxSizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val uri = resolve(source) ?: return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return@runCatching null
            val longest = max(decoded.width, decoded.height)
            if (longest <= maxSizePx) {
                decoded
            } else {
                val ratio = maxSizePx.toFloat() / longest
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).roundToInt().coerceAtLeast(1),
                    (decoded.height * ratio).roundToInt().coerceAtLeast(1),
                    true,
                )
                if (scaled !== decoded) decoded.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun fileOf(source: ImageSource): File? = when (source) {
        is ImageSource.LocalFile -> File(root, source.relativePath)
        is ImageSource.BuiltIn -> File(root, builtinFileName(source.assetName))
        is ImageSource.SafUri -> null
    }

    private fun builtinFileName(assetName: String): String =
        "builtin_" + assetName.replace('/', '_').replace('\\', '_')

    private fun computeSampleSize(width: Int, height: Int, maxSizePx: Int): Int {
        if (width <= 0 || height <= 0 || maxSizePx <= 0) return 1
        var sample = 1
        var longest = max(width, height)
        while (longest / 2 >= maxSizePx) {
            sample *= 2
            longest /= 2
        }
        return sample
    }

    private fun trimBlurCache() {
        val files = blurDir.listFiles()?.filter { it.isFile } ?: return
        if (files.size <= MAX_BLUR_CACHE_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_BLUR_CACHE_FILES)
            .forEach { it.delete() }
    }

    private fun clearBlurCache() {
        blurDir.listFiles()?.forEach { if (it.isFile) it.delete() }
    }

    private companion object {
        const val MAX_IMPORT_BYTES = 20L * 1024L * 1024L
        const val BUFFER_BYTES = 64 * 1024
        const val JPEG_QUALITY = 90
        const val DOWNSCALE_RATIO = 0.25f
        const val MAX_BLUR_CACHE_FILES = 12
    }
}
