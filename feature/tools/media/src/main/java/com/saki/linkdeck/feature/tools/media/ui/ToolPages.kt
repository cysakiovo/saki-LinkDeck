// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.ui

import androidx.compose.runtime.Composable
import com.saki.linkdeck.feature.tools.media.core.EditSpec
import com.saki.linkdeck.feature.tools.media.core.MediaCollection

/** A01 片段裁剪。 */
@Composable
fun TrimToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "片段裁剪",
            summary = "按起止时间裁剪，优先无损",
            controls = listOf(MediaControl.TRIM, MediaControl.EXACT_TRIM),
            notes = listOf("未开启精确裁剪时优先走无损路径（MP4 edit list / 关键帧对齐）。"),
        ),
        onBack = onBack,
    )
}

/** A02 画面裁切 / 旋转 / 翻转 / 缩放。 */
@Composable
fun CropToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "画面裁切",
            summary = "裁切、旋转、翻转、缩放到目标高度",
            controls = listOf(
                MediaControl.CROP,
                MediaControl.ROTATE_FLIP,
                MediaControl.TARGET_HEIGHT,
            ),
            notes = listOf("画面类操作需要重编码，输出 H.264 + AAC。"),
        ),
        onBack = onBack,
    )
}

/** A03 调色。 */
@Composable
fun ColorToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "调色",
            summary = "亮度、对比度、饱和度、色相",
            controls = listOf(MediaControl.COLOR),
            notes = listOf("调色需要重编码，输出 H.264 + AAC。"),
        ),
        onBack = onBack,
    )
}

/** A04 变速与音量。 */
@Composable
fun SpeedToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "变速与音量",
            summary = "变速（处理音高）、音量、静音",
            controls = listOf(MediaControl.SPEED, MediaControl.VOLUME, MediaControl.MUTE),
            notes = listOf("变速与音量调整需要重编码。"),
        ),
        onBack = onBack,
    )
}

/** A05 文字水印。 */
@Composable
fun WatermarkToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "文字水印",
            summary = "叠加文字水印，只用系统字体",
            controls = listOf(MediaControl.WATERMARK),
            notes = listOf("水印需要重编码；文字留空时不叠加。"),
        ),
        onBack = onBack,
    )
}

/** A07 导出。 */
@Composable
fun ExportToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "导出",
            summary = "按需选择 remux 或重编码导出",
            notes = listOf(
                "导出路径由唯一的判定函数决定：编码兼容且无画面/音频效果时走 remux，否则重编码。",
                "导出后会回报实际走的路径。",
            ),
        ),
        onBack = onBack,
    )
}

/** A09 提取音频。 */
@Composable
fun AudioToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "提取音频",
            summary = "从视频中提取音轨",
            outputMimeType = "audio/mp4",
            outputSuffix = ".m4a",
            collection = MediaCollection.AUDIO,
            baseSpec = EditSpec(removeVideo = true),
            notes = listOf(
                "Media3 不内置 MP3 编码器，音频统一导出为 AAC（m4a）。",
                "源音频已是 AAC 时走无损转封装。",
            ),
        ),
        onBack = onBack,
    )
}

/** A10 无损封装转换。 */
@Composable
fun RemuxToolPage(onBack: () -> Unit) {
    EditToolPage(
        config = EditToolConfig(
            title = "无损封装转换",
            summary = "不重编码，只换封装",
            notes = listOf(
                "只做转封装，不改动码流；输出容器固定为 MP4（音轨为 AAC 时输出 m4a）。",
                "源编码与 MP4 不兼容时无法无损转换，会提示需要改用导出工具。",
            ),
        ),
        onBack = onBack,
    )
}
