// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance.ui

import com.saki.linkdeck.feature.tools.save.GallerySaver
import com.saki.linkdeck.feature.tools.save.MediaStoreSaver

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saki.linkdeck.enhance.EnhanceNative
import com.saki.linkdeck.feature.tools.LocalToolsBottomPadding
import com.saki.linkdeck.feature.tools.ToolsRefresh
import com.saki.linkdeck.feature.tools.enhance.EnhancePipelineImpl
import com.saki.linkdeck.feature.tools.enhance.EnhanceService
import com.saki.linkdeck.feature.tools.enhance.EnhanceTask
import com.saki.linkdeck.feature.tools.enhance.ImageUpscaler
import com.saki.linkdeck.feature.tools.enhance.InputFiles
import com.saki.linkdeck.feature.tools.enhance.ModelStore
import com.saki.linkdeck.ui.component.material.ExpressiveScaffold
import com.saki.linkdeck.ui.component.material.TonalCard
import com.saki.linkdeck.ui.component.material.TopBarBackButton
import com.saki.linkdeck.ui.component.material.expressiveTopAppBarColors
import kotlinx.coroutines.launch
import java.io.File

/** A13 超分（单张图片）与 A12 补帧 / 视频超分的统一入口。 */
@Composable
fun EnhanceScreen(onBack: () -> Unit, initialTab: Int = 0) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val task by EnhanceTask.state.collectAsStateWithLifecycle()
    val bottomPadding = LocalToolsBottomPadding.current
    val refreshVersion by ToolsRefresh.version.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(if (initialTab == 1) 1 else 0) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var imageScale by rememberSaveable { mutableFloatStateOf(2f) }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var tempInput by remember { mutableStateOf<File?>(null) }
    var probeText by remember { mutableStateOf<String?>(null) }
    var targetFps by rememberSaveable { mutableFloatStateOf(0f) }
    var videoScale by rememberSaveable { mutableFloatStateOf(0f) }
    var previewOnly by rememberSaveable { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val root = remember { ModelStore.root(context) }
    val upscaleReady = remember(refreshVersion, task.running) {
        ModelStore.modelFilesReady(root, EnhanceNative.UPSCALE_SUBDIR)
    }
    val rifeReady = remember(refreshVersion, task.running) {
        ModelStore.modelFilesReady(root, EnhanceNative.RIFE_SUBDIR)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            imageUri = uri
            localError = null
        }
    }
    val imageDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            imageUri = uri
            localError = null
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            videoUri = uri
            localError = null
        }
    }
    val videoDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            videoUri = uri
            localError = null
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri: Uri? ->
        val path = task.outputPath
        if (uri != null && !path.isNullOrEmpty()) {
            scope.launch {
                val ok = InputFiles.copyFileToUri(context, File(path), uri)
                localError = if (ok) null else "另存失败"
            }
        }
    }

    val videoExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri: Uri? ->
        val path = task.outputPath
        if (uri != null && !path.isNullOrEmpty()) {
            scope.launch {
                val ok = InputFiles.copyFileToUri(context, File(path), uri)
                localError = if (ok) null else "另存失败"
            }
        }
    }

    LaunchedEffect(videoUri) {
        val uri = videoUri
        probeText = null
        tempInput = null
        if (uri != null) {
            preparing = true
            try {
                val file = InputFiles.copyToTemp(context, uri, "input")
                tempInput = file
                val info = EnhancePipelineImpl(context).probe(file)
                probeText = info.width.toString() + "x" + info.height.toString() + " · " +
                    ((info.fps * 100f).toInt() / 100f).toString() + " fps · " +
                    (info.durationMs / 1000L).toString() + " s"
            } catch (t: Throwable) {
                localError = "读取视频失败：" + (t.message ?: t.javaClass.simpleName)
            } finally {
                preparing = false
            }
        }
    }

    fun startImage() {
        val uri = imageUri ?: return
        localError = null
        EnhanceService.start(
            context,
            EnhanceService.Request(mode = EnhanceTask.Mode.IMAGE, input = uri.toString(), scale = imageScale)
        )
    }

    fun startVideo() {
        val file = tempInput ?: return
        localError = null
        EnhanceService.start(
            context,
            EnhanceService.Request(
                mode = EnhanceTask.Mode.VIDEO,
                input = file.absolutePath,
                scale = videoScale,
                targetFps = targetFps,
                previewSeconds = if (previewOnly) 5 else 0
            )
        )
    }

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("画质增强") },
                navigationIcon = { TopBarBackButton(onClick = onBack) },
                colors = expressiveTopAppBarColors()
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPadding + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("图片超分") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("视频增强") })
            }

            if (tab == 0) {
                TonalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("单张图片超分", style = MaterialTheme.typography.titleMedium)
                        val preview by produceState<Bitmap?>(null, imageUri) {
                            val uri = imageUri
                            value = if (uri == null) null else InputFiles.decodePreview(context, uri, 512)
                        }
                        val bitmap = preview
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            )
                        } else {
                            Text(
                                text = "未选择图片",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Photo, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("选择图片")
                            }
                            OutlinedButton(onClick = { imageDocument.launch(arrayOf("image/*")) }) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("从文件选择")
                            }
                        }
                        Text("放大倍率", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ImageUpscaler.SUPPORTED_SCALES.forEach { scale ->
                                FilterChip(
                                    selected = imageScale == scale,
                                    onClick = { imageScale = scale },
                                    label = { Text(scale.toString() + "x") }
                                )
                            }
                        }
                        if (!upscaleReady) {
                            Text(
                                text = "需要先下载模型（工具 → 模型管理）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = { startImage() },
                            enabled = imageUri != null && upscaleReady && !task.running && !preparing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("开始超分")
                        }
                    }
                }
            }

            if (tab == 1) {
                TonalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("视频补帧 / 超分", style = MaterialTheme.typography.titleMedium)
                        val text = probeText
                        Text(
                            text = if (text == null) "未选择视频" else text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                enabled = !preparing
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("选择视频")
                            }
                            OutlinedButton(
                                onClick = { videoDocument.launch(arrayOf("video/*")) },
                                enabled = !preparing
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("从文件选择")
                            }
                        }
                        Text("目标帧率", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0f, 60f, 90f, 120f).forEach { fps ->
                                FilterChip(
                                    selected = targetFps == fps,
                                    onClick = { targetFps = fps },
                                    label = {
                                        Text(if (fps <= 0f) "不补帧" else fps.toInt().toString() + " fps")
                                    }
                                )
                            }
                        }
                        Text("放大倍率", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0f, 1.5f, 2f).forEach { scale ->
                                FilterChip(
                                    selected = videoScale == scale,
                                    onClick = { videoScale = scale },
                                    label = {
                                        Text(if (scale <= 0f) "不放大" else scale.toString() + "x")
                                    }
                                )
                            }
                        }
                        FilterChip(
                            selected = previewOnly,
                            onClick = { previewOnly = !previewOnly },
                            label = { Text("局部预览（只处理前 5 秒）") }
                        )
                        if (targetFps > 0f && !rifeReady) {
                            Text(
                                text = "补帧需要先下载 RIFE 模型（工具 → 模型管理）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (videoScale > 0f && !upscaleReady) {
                            Text(
                                text = "超分需要先下载 Real-ESRGAN 模型（工具 → 模型管理）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (targetFps <= 0f && videoScale <= 0f) {
                            Text(
                                text = "请至少选择补帧或放大",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { startVideo() },
                            enabled = tempInput != null && !task.running && !preparing &&
                                (targetFps > 0f || videoScale > 0f) &&
                                (targetFps <= 0f || rifeReady) &&
                                (videoScale <= 0f || upscaleReady),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("开始增强")
                        }
                    }
                }
            }

            TonalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("任务进度", style = MaterialTheme.typography.titleMedium)
                    if (task.mode == EnhanceTask.Mode.IDLE && !task.running) {
                        Text(
                            text = "暂无任务",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = task.stage + " · " + (task.progress * 100f).toInt().toString() + "%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(
                            progress = { task.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val message = task.message
                        if (!message.isNullOrEmpty()) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val error = task.error
                        if (!error.isNullOrEmpty()) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (task.degraded) {
                            Text(
                                text = "已降级为普通后台任务继续执行",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        val previewPath = task.previewPath
                        if (!previewPath.isNullOrEmpty()) {
                            val resultBitmap by produceState<Bitmap?>(null, previewPath) {
                                value = InputFiles.decodeFile(previewPath, 1024)
                            }
                            val outBitmap = resultBitmap
                            if (outBitmap != null) {
                                Image(
                                    bitmap = outBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (task.running) {
                                OutlinedButton(onClick = { EnhanceService.cancel(context) }) {
                                    Text("取消任务")
                                }
                            } else {
                                OutlinedButton(onClick = { EnhanceTask.idle() }) {
                                    Text("清除状态")
                                }
                            }
                            val outputPath = task.outputPath
                            if (!task.running && !outputPath.isNullOrEmpty()) {
                                val isVideo = task.mode == EnhanceTask.Mode.VIDEO
                                Button(
                                    onClick = {
                                        val name = "enhance_" + System.currentTimeMillis().toString() +
                                            if (isVideo) ".mp4" else ".jpg"
                                        if (isVideo) {
                                            videoExportLauncher.launch(name)
                                        } else {
                                            exportLauncher.launch(name)
                                        }
                                    }
                                ) {
                                    Text("另存为")
                                }
                                if (isVideo) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val name = "enhance_" + System.currentTimeMillis().toString() + ".mp4"
                                                val saved = MediaStoreSaver.saveVideo(
                                                    context,
                                                    File(outputPath),
                                                    name,
                                                    GallerySaver.MIME_MP4
                                                )
                                                localError = if (saved != null) null else "保存到相册失败"
                                            }
                                        }
                                    ) {
                                        Text("保存到相册")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val local = localError
            if (!local.isNullOrEmpty()) {
                Text(
                    text = local,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
