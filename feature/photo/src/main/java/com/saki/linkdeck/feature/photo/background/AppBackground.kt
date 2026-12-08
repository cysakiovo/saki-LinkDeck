package com.saki.linkdeck.feature.photo.background

import android.content.Context
import android.net.Uri
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import com.saki.linkdeck.core.theme.BackgroundSpec
import com.saki.linkdeck.core.theme.ImageSource
import com.saki.linkdeck.data.theme.ThemeModule
import com.saki.linkdeck.feature.photo.exif.ExifPolicy
import com.saki.linkdeck.feature.photo.export.ExportPipeline
import com.saki.linkdeck.feature.photo.export.ExportRequest
import com.saki.linkdeck.feature.photo.ops.OutputFormat
import com.saki.linkdeck.feature.photo.session.PhotoOp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 「设为 App 背景」的图片参数；默认值与个性化页（BackgroundSpec.Image 的默认值）一致。 */
data class BackgroundImageParams(
    val blurRadius: Dp = 0.dp,
    val dim: Float = 0f,
    val brightness: Float = 0f,
    val saturation: Float = 0f
)

/**
 * 把修图结果登记为 App 背景。
 *
 * 导入 / 登记完全沿用个性化页的机制：
 * ThemeModule.imageStore.importFromUri(uri) → ThemeModule.repository.update { copy(background = ...) }。
 * 这里绝不调用 imageStore.delete 删除旧背景文件（删除只归个性化页管）。
 */
object AppBackground {

    /** 背景图最长边封顶（像素）。 */
    const val MAX_LONG_EDGE_PX = 4096

    /** 背景图 JPEG 质量。 */
    const val JPEG_QUALITY = 92

    /** 当前主题里的背景（用于「恢复之前的背景」）。 */
    suspend fun current(): BackgroundSpec = ThemeModule.repository.state.first().background

    /** B04：把取色器选中的颜色登记为 App 背景纯色。 */
    suspend fun applySolid(color: Color) = withContext(Dispatchers.IO) {
        ThemeModule.repository.update { copy(background = BackgroundSpec.Solid(color)) }
    }

    /**
     * 全分辨率重放 OpLog → JPEG（最长边封顶 4096）→ cacheDir 临时文件 → FileProvider Uri
     * → imageStore.importFromUri → repository.update。临时文件在 finally 里删除。
     * 任何一步失败都抛出异常，由调用方提示用户；此时主题保持不变。
     */
    suspend fun applyImage(
        context: Context,
        sourceUri: Uri,
        ops: List<PhotoOp>,
        baseName: String,
        params: BackgroundImageParams,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): ImageSource.LocalFile = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val request = ExportRequest(
            sourceUri = sourceUri,
            ops = ops,
            format = OutputFormat.JPEG,
            quality = JPEG_QUALITY,
            targetBytes = null,
            exifPolicy = ExifPolicy.StripAll,
            exifOverrides = emptyMap(),
            baseName = baseName,
            maxLongEdgePx = MAX_LONG_EDGE_PX
        )
        val exported = ExportPipeline.export(app, request, onProgress)
        try {
            onProgress(0.97f, "登记背景")
            val uri = FileProvider.getUriForFile(app, app.packageName + ".fileprovider", exported.file)
            val imported = ThemeModule.imageStore.importFromUri(uri)
            try {
                ThemeModule.repository.update {
                    copy(
                        background = BackgroundSpec.Image(
                            source = imported,
                            blurRadius = params.blurRadius,
                            dim = params.dim,
                            brightness = params.brightness,
                            saturation = params.saturation
                        )
                    )
                }
            } catch (t: Throwable) {
                // 主题没写成功：只回收自己刚导入的那一份，不碰任何旧背景文件。
                runCatching { ThemeModule.imageStore.delete(imported) }
                throw t
            }
            imported
        } finally {
            exported.file.delete()
        }
    }

    /** 一次性撤销：把上一份背景写回主题。 */
    suspend fun restore(previous: BackgroundSpec) = withContext(Dispatchers.IO) {
        ThemeModule.repository.update { copy(background = previous) }
    }
}
