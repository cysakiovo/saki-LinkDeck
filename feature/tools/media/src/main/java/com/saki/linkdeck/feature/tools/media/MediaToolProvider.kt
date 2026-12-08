// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import com.saki.linkdeck.feature.tools.media.ui.AudioToolPage
import com.saki.linkdeck.feature.tools.media.ui.ColorToolPage
import com.saki.linkdeck.feature.tools.media.ui.ConcatToolPage
import com.saki.linkdeck.feature.tools.media.ui.CropToolPage
import com.saki.linkdeck.feature.tools.media.ui.ExportToolPage
import com.saki.linkdeck.feature.tools.media.ui.FrameToolPage
import com.saki.linkdeck.feature.tools.media.ui.IntegrityToolPage
import com.saki.linkdeck.feature.tools.media.ui.RemuxToolPage
import com.saki.linkdeck.feature.tools.media.ui.SpeedToolPage
import com.saki.linkdeck.feature.tools.media.ui.TrimToolPage
import com.saki.linkdeck.feature.tools.media.ui.WatermarkToolPage
import com.saki.linkdeck.feature.tools.registry.ToolEntry
import com.saki.linkdeck.feature.tools.registry.ToolGroup
import com.saki.linkdeck.feature.tools.registry.ToolProvider

/** M5 媒体工具 A01–A11 的注册入口。 */
class MediaToolProvider : ToolProvider {

    override fun entries(): List<ToolEntry> = listOf(
        ToolEntry(
            id = "media.trim",
            title = "片段裁剪",
            summary = "按起止时间裁剪，优先无损",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.ContentCut,
            content = { onBack -> TrimToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.crop",
            title = "画面裁切",
            summary = "裁切、旋转、翻转、缩放到目标高度",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.Crop,
            content = { onBack -> CropToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.color",
            title = "调色",
            summary = "亮度、对比度、饱和度、色相",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.Palette,
            content = { onBack -> ColorToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.speed",
            title = "变速与音量",
            summary = "变速（处理音高）、音量、静音",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.Speed,
            content = { onBack -> SpeedToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.watermark",
            title = "文字水印",
            summary = "叠加文字水印，只用系统字体",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.TextFields,
            content = { onBack -> WatermarkToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.concat",
            title = "多段拼接",
            summary = "把多段视频按顺序拼成一段",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.CallMerge,
            content = { onBack -> ConcatToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.export",
            title = "导出",
            summary = "按需走 remux 或重编码",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.FileDownload,
            content = { onBack -> ExportToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.frame",
            title = "截帧导出",
            summary = "按时间点导出 JPG 画面",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.PhotoCamera,
            content = { onBack -> FrameToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.audio",
            title = "提取音频",
            summary = "从视频提取音轨（输出 AAC/m4a）",
            group = ToolGroup.AUDIO,
            icon = Icons.Rounded.MusicNote,
            content = { onBack -> AudioToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.remux",
            title = "无损封装转换",
            summary = "不重编码，只换封装",
            group = ToolGroup.VIDEO,
            icon = Icons.Rounded.SwapHoriz,
            content = { onBack -> RemuxToolPage(onBack) },
        ),
        ToolEntry(
            id = "media.integrity",
            title = "完整性校验",
            summary = "容器、编码、分辨率、帧率、时长、码率",
            group = ToolGroup.SYSTEM,
            icon = Icons.Rounded.FactCheck,
            content = { onBack -> IntegrityToolPage(onBack) },
        ),
    )
}
