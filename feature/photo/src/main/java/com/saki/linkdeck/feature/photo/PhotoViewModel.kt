// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saki.linkdeck.core.theme.BackgroundSpec
import com.saki.linkdeck.core.ui.R
import com.saki.linkdeck.feature.photo.background.AppBackground
import com.saki.linkdeck.feature.photo.background.BackgroundImageParams
import com.saki.linkdeck.feature.photo.picker.ColorPickerMath
import com.saki.linkdeck.feature.photo.picker.PickedColor
import com.saki.linkdeck.feature.photo.decode.ImageSize
import com.saki.linkdeck.feature.photo.decode.MemoryBudget
import com.saki.linkdeck.feature.photo.decode.SafeBitmapDecoder
import com.saki.linkdeck.feature.photo.exif.ExifEntry
import com.saki.linkdeck.feature.photo.exif.ExifPolicy
import com.saki.linkdeck.feature.photo.exif.ExifTools
import com.saki.linkdeck.feature.photo.export.ExportPipeline
import com.saki.linkdeck.feature.photo.export.ExportRequest
import com.saki.linkdeck.feature.photo.export.ExportResult
import com.saki.linkdeck.feature.photo.ops.OutputFormat
import com.saki.linkdeck.feature.photo.ops.PreviewEngine
import com.saki.linkdeck.feature.photo.save.MediaSaver
import com.saki.linkdeck.feature.photo.session.MarkupLayer
import com.saki.linkdeck.feature.photo.session.OpLog
import com.saki.linkdeck.feature.photo.session.PhotoOp
import com.saki.linkdeck.feature.photo.session.Pipeline
import com.saki.linkdeck.feature.photo.session.ToneSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class PhotoUiState(
    val titleRes: Int = R.string.tab_photo,
    val queue: List<Uri> = emptyList(),
    val index: Int = 0,
    val busy: Boolean = false,
    val progress: Float = 0f,
    val progressLabel: String = "",
    val message: String? = null,
    val sourceSize: ImageSize? = null,
    val resultSize: ImageSize? = null,
    val downsampled: Boolean = false,
    val result: ImageBitmap? = null,
    val ops: List<PhotoOp> = emptyList(),
    val toneSteps: List<PhotoOp.Tone> = emptyList(),
    val markups: List<PhotoOp.Markup> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val exif: List<ExifEntry> = emptyList(),
    val hasGps: Boolean = false,
    val format: OutputFormat = OutputFormat.JPEG,
    val quality: Int = 90,
    val targetKb: Int = 0,
    val exifPolicy: ExifPolicy = ExifPolicy.Keep,
    val exifOverrides: Map<String, String?> = emptyMap(),
    val exifRemoved: Set<String> = emptySet(),
    val lastExport: ExportResult? = null,
    /** 是否可以「恢复之前的背景」（一次性撤销）。 */
    val canRestoreBackground: Boolean = false,
    /** B04 取色器：当前取到的颜色（不写入操作日志）。 */
    val pickedColor: PickedColor? = null,
    /** B04 取色器：最近取色记录（最多 ColorPickerMath.HISTORY_LIMIT 条）。 */
    val colorHistory: List<PickedColor> = emptyList()
)

/**
 * 修图会话。
 *
 * - 源图只解码一次（[SafeBitmapDecoder.decodeForPreview]，<= 2 MP），永不整图进内存；
 * - 编辑 = 操作日志（[OpLog]）+ 重放（[BitmapOps.applyAll]），不做全量位图快照；
 * - 导出走 [ExportPipeline]（<= 48 MP，临时文件只写 context.cacheDir）；
 * - 长任务可取消（[cancel]），进度回调写进 uiState。
 *
 * 预览位图不主动 recycle：Compose 可能仍在绘制上一帧，主动回收会崩，交给 GC。
 */
class PhotoViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(PhotoUiState())
    val uiState: StateFlow<PhotoUiState> = _uiState.asStateFlow()

    private val log = OpLog()
    private val engine = PreviewEngine()
    private var nextId = 1L
    private var sourceBitmap: Bitmap? = null
    private var job: Job? = null
    private var generation = 0

    private val currentUri: Uri?
        get() = _uiState.value.queue.getOrNull(_uiState.value.index)

    // ---------- 选图 / 批量 ----------

    fun onPicked(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        load(context, uris, 0)
    }

    fun select(context: Context, index: Int) {
        val queue = _uiState.value.queue
        if (index !in queue.indices) return
        load(context, queue, index)
    }

    private fun load(context: Context, queue: List<Uri>, index: Int) {
        val app = context.applicationContext
        launchBusy {
            val uri = queue[index]
            val decoded = withContext(Dispatchers.IO) { SafeBitmapDecoder.decodeForPreview(app, uri) }
            val exif = withContext(Dispatchers.IO) { ExifTools.read(app, uri) }
            val gps = withContext(Dispatchers.IO) { ExifTools.hasGps(app, uri) }
            sourceBitmap = decoded.bitmap
            previewBitmap = decoded.bitmap
            log.clear()
            engine.invalidate()
            nextId = 1L
            val note = when {
                decoded.downsampled && MemoryBudget.isLowRamDevice(app) -> "低内存设备：已降采样预览"
                decoded.downsampled -> "大图：预览已降采样，导出仍按原图分辨率"
                else -> null
            }
            _uiState.value = _uiState.value.copy(
                queue = queue,
                index = index,
                sourceSize = decoded.sourceSize,
                resultSize = ImageSize(decoded.bitmap.width, decoded.bitmap.height),
                downsampled = decoded.downsampled,
                result = decoded.bitmap.asImageBitmap(),
                ops = emptyList(),
                toneSteps = emptyList(),
                markups = emptyList(),
                canUndo = false,
                canRedo = false,
                exif = exif,
                hasGps = gps,
                exifPolicy = ExifPolicy.Keep,
                exifOverrides = emptyMap(),
                exifRemoved = emptySet(),
                lastExport = null,
                pickedColor = null,
                colorHistory = emptyList(),
                message = note
            )
        }
    }

    // ---------- 编辑（操作日志 + 重放） ----------

    fun applyOp(context: Context, op: PhotoOp) {
        val source = sourceBitmap ?: return
        // 标记层恒排在渲染链最后（见 Pipeline.steps），几何操作不会作用于已画的标记。
        // 为避免导出时标记错位，已有标记层时拒绝新的几何操作。
        val geometry = op is PhotoOp.Crop || op is PhotoOp.Rotate ||
            op is PhotoOp.Flip || op is PhotoOp.Resize
        if (geometry && log.ops.any { it is PhotoOp.Markup }) {
            _uiState.value = _uiState.value.copy(
                message = "已有标记层：请先撤销或删除标记，再做裁剪 / 旋转 / 调整尺寸"
            )
            return
        }
        launchBusy {
            log.apply(op)
            rebuild(source)
        }
    }

    fun undo(context: Context) {
        val source = sourceBitmap ?: return
        if (!log.canUndo) return
        launchBusy {
            log.undo()
            rebuild(source)
        }
    }

    fun redo(context: Context) {
        val source = sourceBitmap ?: return
        if (!log.canRedo) return
        launchBusy {
            log.redo()
            rebuild(source)
        }
    }

    fun resetOps(context: Context) {
        val source = sourceBitmap ?: return
        if (log.ops.isEmpty()) return
        launchBusy {
            log.clear()
            rebuild(source)
        }
    }

    // ---------- 调色 / 滤镜链 ----------

    fun addTone(context: Context, spec: ToneSpec) {
        val source = sourceBitmap ?: return
        launchBusy {
            log.apply(PhotoOp.Tone(nextId++, spec))
            rebuild(source)
        }
    }

    fun updateTone(context: Context, id: Long, spec: ToneSpec? = null, enabled: Boolean? = null) {
        val source = sourceBitmap ?: return
        if (Pipeline.toneSteps(log.ops).none { it.id == id }) return
        launchBusy {
            val op = PhotoOp.EditTone(id, spec, enabled)
            val last = log.ops.lastOrNull()
            if (last is PhotoOp.EditTone && last.id == id) {
                log.replaceLast(op)
            } else {
                log.apply(op)
            }
            rebuild(source)
        }
    }

    fun removeStep(context: Context, id: Long) {
        val source = sourceBitmap ?: return
        launchBusy {
            log.apply(PhotoOp.RemoveStep(id))
            rebuild(source)
        }
    }

    fun moveStep(context: Context, id: Long, delta: Int) {
        val source = sourceBitmap ?: return
        launchBusy {
            log.apply(PhotoOp.MoveStep(id, delta))
            rebuild(source)
        }
    }

    // ---------- 标记层 ----------

    fun addMarkup(context: Context, layer: MarkupLayer) {
        val source = sourceBitmap ?: return
        launchBusy {
            log.apply(PhotoOp.Markup(nextId++, layer))
            rebuild(source)
        }
    }

    private suspend fun rebuild(source: Bitmap) {
        val ops = log.ops
        val steps = Pipeline.renderable(ops)
        val out = if (steps.isEmpty()) {
            source
        } else {
            withContext(Dispatchers.Default) {
                engine.render(source, steps) { value -> progress(value, "渲染预览") }
            }
        }
        previewBitmap = out
        _uiState.value = _uiState.value.copy(
            result = out.asImageBitmap(),
            resultSize = ImageSize(out.width, out.height),
            ops = ops,
            toneSteps = Pipeline.toneSteps(ops),
            markups = Pipeline.markupLayers(ops),
            canUndo = log.canUndo,
            canRedo = log.canRedo
        )
    }

    // ---------- 输出参数 ----------

    fun setFormat(format: OutputFormat) {
        _uiState.value = _uiState.value.copy(format = format)
    }

    fun setQuality(quality: Int) {
        _uiState.value = _uiState.value.copy(quality = quality.coerceIn(1, 100))
    }

    fun setTargetKb(kb: Int) {
        _uiState.value = _uiState.value.copy(targetKb = kb.coerceIn(0, 102400))
    }

    fun setExifPolicy(policy: ExifPolicy) {
        _uiState.value = _uiState.value.copy(exifPolicy = policy)
    }

    fun setExifOverride(tag: String, value: String?) {
        val map = _uiState.value.exifOverrides.toMutableMap()
        if (value == null) map.remove(tag) else map[tag] = value
        val removed = _uiState.value.exifRemoved.toMutableSet()
        removed.remove(tag)
        _uiState.value = _uiState.value.copy(exifOverrides = map, exifRemoved = removed)
    }

    fun markExifRemoved(tag: String) {
        val removed = _uiState.value.exifRemoved.toMutableSet()
        removed.add(tag)
        val map = _uiState.value.exifOverrides.toMutableMap()
        map.remove(tag)
        _uiState.value = _uiState.value.copy(exifOverrides = map, exifRemoved = removed)
    }

    fun restoreExif(tag: String) {
        val removed = _uiState.value.exifRemoved.toMutableSet()
        removed.remove(tag)
        _uiState.value = _uiState.value.copy(exifRemoved = removed)
    }

    // ---------- 导出 / 保存 / 分享 ----------

    fun suggestedName(context: Context): String {
        val uri = currentUri ?: return MediaSaver.defaultName("LinkDeck", _uiState.value.format.extension)
        return MediaSaver.defaultName(baseName(context, uri), _uiState.value.format.extension)
    }

    fun exportToGallery(context: Context) {
        val uri = currentUri ?: return
        val app = context.applicationContext
        launchBusy {
            val request = buildRequest(app, uri)
            val result = export(app, request)
            val name = MediaSaver.defaultName(request.baseName, request.format.extension)
            val saved = withContext(Dispatchers.IO) {
                MediaSaver.saveToGallery(app, result.file, name, request.format.mimeType)
            }
            _uiState.value = _uiState.value.copy(
                lastExport = result,
                message = if (saved != null) {
                    "已保存到相册：" + name + "（" + sizeText(result.bytes) + "）"
                } else {
                    "导出完成，但写入相册失败"
                }
            )
        }
    }

    fun exportToUri(context: Context, target: Uri) {
        val uri = currentUri ?: return
        val app = context.applicationContext
        launchBusy {
            val request = buildRequest(app, uri)
            val result = export(app, request)
            val ok = withContext(Dispatchers.IO) { MediaSaver.writeToUri(app, target, result.file) }
            _uiState.value = _uiState.value.copy(
                lastExport = result,
                message = if (ok) "已另存（" + sizeText(result.bytes) + "）" else "写入所选位置失败"
            )
        }
    }

    fun share(context: Context, onIntent: (Intent) -> Unit) {
        val uri = currentUri ?: return
        val app = context.applicationContext
        launchBusy {
            val request = buildRequest(app, uri)
            val result = export(app, request)
            _uiState.value = _uiState.value.copy(lastExport = result)
            val intent = MediaSaver.shareIntent(app, result.file, request.format.mimeType)
            if (intent == null) {
                _uiState.value = _uiState.value.copy(message = "无法生成分享链接")
            } else {
                onIntent(intent)
            }
        }
    }

    private suspend fun export(
        context: Context,
        request: ExportRequest,
        prefix: String = ""
    ): ExportResult =
        withContext(Dispatchers.IO) {
            ExportPipeline.export(context, request) { value, label -> progress(value, prefix + label) }
        }

    private fun buildRequest(context: Context, uri: Uri): ExportRequest {
        val state = _uiState.value
        val overrides = HashMap<String, String?>(state.exifOverrides)
        state.exifRemoved.forEach { overrides[it] = null }
        return ExportRequest(
            sourceUri = uri,
            ops = log.ops,
            format = state.format,
            quality = state.quality,
            targetBytes = if (state.targetKb > 0) state.targetKb.toLong() * 1024L else null,
            exifPolicy = state.exifPolicy,
            exifOverrides = overrides,
            baseName = baseName(context, uri)
        )
    }

    /** 批量：把当前操作日志（滤镜链 + 标记层）应用到队列里的全部选中图片，逐张导出到相册。 */
    fun applyToAll(context: Context) {
        val queue = _uiState.value.queue
        if (queue.isEmpty() || log.ops.isEmpty()) return
        val app = context.applicationContext
        launchBusy {
            var ok = 0
            var failed = 0
            queue.forEachIndexed { index, uri ->
                val request = buildRequest(app, uri)
                val result = export(app, request, "第 " + (index + 1) + "/" + queue.size + " 张 ")
                val name = MediaSaver.defaultName(
                    request.baseName + "_" + (index + 1),
                    request.format.extension
                )
                val saved = withContext(Dispatchers.IO) {
                    val savedUri = MediaSaver.saveToGallery(app, result.file, name, request.format.mimeType)
                    result.file.delete()
                    savedUri
                }
                if (saved != null) ok++ else failed++
            }
            _uiState.value = _uiState.value.copy(
                message = "批量完成：成功 " + ok + " 张，失败 " + failed + " 张"
            )
        }
    }

    // ---------- 杂项 ----------

    fun cancel() {
        job?.cancel()
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    // ---------- Must 12：设为 App 背景 ----------

    /** 上一份背景，只记在内存里做一次性撤销；绝不删除旧背景文件（删除只归个性化页管）。 */
    private var previousBackground: BackgroundSpec? = null
    private var previewBitmap: Bitmap? = null

    /** 把当前图片（含全部已应用操作）导出为 JPEG 后登记为 App 背景。 */
    fun setAsAppBackground(context: Context, params: BackgroundImageParams) {
        val uri = currentUri ?: return
        val app = context.applicationContext
        launchBusy {
            val before = AppBackground.current()
            AppBackground.applyImage(app, uri, log.ops, baseName(app, uri), params) { value, label ->
                progress(value, "背景 " + label)
            }
            previousBackground = before
            _uiState.value = _uiState.value.copy(
                canRestoreBackground = true,
                message = "已设为 App 背景，可在「我的 → 个性化」里继续调整"
            )
        }
    }

    /** 一次性撤销：把上一份背景写回主题。 */
    fun restorePreviousBackground() {
        val previous = previousBackground ?: return
        previousBackground = null
        launchBusy {
            AppBackground.restore(previous)
            _uiState.value = _uiState.value.copy(
                canRestoreBackground = false,
                message = "已恢复之前的背景"
            )
        }
    }

    // ---------- B04：取色器（不写入操作日志） ----------

    /** 在预览位图上取色。[nx] / [ny] 是 0..1 的归一化坐标；[average] 为 true 时取 3×3 均值。 */
    fun pickColor(nx: Float, ny: Float, average: Boolean) {
        val bitmap = previewBitmap ?: return
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val x = (nx.coerceIn(0f, 1f) * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
        val y = (ny.coerceIn(0f, 1f) * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
        val picked = runCatching {
            if (average) {
                ColorPickerMath.average3x3(
                    { px, py -> bitmap.getPixel(px, py) },
                    x,
                    y,
                    bitmap.width,
                    bitmap.height
                )
            } else {
                ColorPickerMath.fromArgb(bitmap.getPixel(x, y))
            }
        }.getOrNull() ?: return
        _uiState.value = _uiState.value.copy(pickedColor = picked)
    }

    /** 把当前取到的颜色压进最近记录（点按 / 长按 / 拖动结束时调用）。 */
    fun commitPickedColor() {
        val picked = _uiState.value.pickedColor ?: return
        _uiState.value = _uiState.value.copy(
            colorHistory = ColorPickerMath.pushHistory(_uiState.value.colorHistory, picked)
        )
    }

    /** 点历史色块：重新选中该颜色（不重新取样）。 */
    fun selectHistoryColor(color: PickedColor) {
        _uiState.value = _uiState.value.copy(pickedColor = color)
    }

    /** 用当前取到的颜色设为 App 背景纯色；成功后可「恢复之前的背景」。 */
    fun setSolidBackgroundFromPicked() {
        val picked = _uiState.value.pickedColor ?: return
        launchBusy {
            val before = AppBackground.current()
            AppBackground.applySolid(Color(picked.r, picked.g, picked.b))
            previousBackground = before
            _uiState.value = _uiState.value.copy(
                canRestoreBackground = true,
                message = "已设为 App 背景纯色，可在「我的 → 个性化」里继续调整"
            )
        }
    }

    /** 给界面一个轻量提示（复制成功等）。 */
    fun postMessage(text: String) {
        _uiState.value = _uiState.value.copy(message = text)
    }

    private fun progress(value: Float, label: String) {
        _uiState.value = _uiState.value.copy(progress = value, progressLabel = label)
    }

    private fun launchBusy(block: suspend () -> Unit) {
        job?.cancel()
        val token = ++generation
        job = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, progress = 0f, progressLabel = "")
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.value = _uiState.value.copy(
                    message = "失败：" + (e.message ?: e.javaClass.simpleName)
                )
            } finally {
                if (generation == token) {
                    _uiState.value = _uiState.value.copy(busy = false)
                }
            }
        }
    }

    private fun baseName(context: Context, uri: Uri): String {
        val raw = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        val stem = raw?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "LinkDeck"
        val cleaned = stem.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(40)
        return cleaned.ifBlank { "LinkDeck" }
    }

    private fun sizeText(bytes: Long): String =
        if (bytes >= 1024L * 1024L) {
            String.format(Locale.US, "%.2f MB", bytes / 1024.0 / 1024.0)
        } else {
            (bytes / 1024L).toString() + " KB"
        }
}
