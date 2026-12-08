// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

enum class ExportPath { REMUX, REENCODE }

data class ExportItemInput(
    val spec: EditSpec,
    val source: MediaSourceInfo?,
)

data class ExportDecision(
    val path: ExportPath,
    val reasons: List<String>,
    val trimLossless: Boolean,
) {
    val isRemux: Boolean get() = path == ExportPath.REMUX
}

/**
 * 导出路径的唯一判定函数：整个模块只有这里决定走 remux 还是重编码，
 * 引擎只负责把结论写进 Transformer / Composition 配置。
 */
object ExportPathDecider {

    val MP4_VIDEO_MIMES: Set<String> = setOf(
        "video/avc",
        "video/hevc",
        "video/x-vnd.on2.vp9",
        "video/av01",
        "video/mp4v-es",
    )

    val MP4_AUDIO_MIMES: Set<String> = setOf(
        "audio/mp4a-latm",
        "audio/3gpp",
        "audio/amr-wb",
        "audio/opus",
        "audio/mpeg",
    )

    val SUPPORTED_OUTPUT_MIMES: Set<String> = setOf("video/mp4", "audio/mp4")

    fun decide(items: List<ExportItemInput>, outputMimeType: String): ExportDecision {
        val reasons = ArrayList<String>()
        if (items.isEmpty()) {
            return ExportDecision(ExportPath.REENCODE, listOf("没有输入媒体"), false)
        }
        if (outputMimeType !in SUPPORTED_OUTPUT_MIMES) {
            reasons.add("输出容器仅支持 MP4 / m4a，需要重新封装")
        }
        for (item in items) {
            val spec = item.spec
            if (spec.hasVideoEffect) {
                reasons.add("包含画面效果（裁切 / 旋转 / 翻转 / 缩放 / 水印 / 调色）")
            }
            if (spec.hasSpeedChange) {
                reasons.add("变速需要重新编码音视频")
            }
            if (spec.mute || spec.removeAudio || spec.volume != 1f) {
                reasons.add("音量 / 静音处理需要重新编码音轨")
            }
            if (spec.exactTrim && !spec.timeRange.isFull) {
                reasons.add("要求精确到帧的裁剪")
            }
        }
        for (item in items) {
            val source = item.source
            if (source == null) {
                reasons.add("无法探测源信息，保守重编码")
                continue
            }
            if (!item.spec.removeVideo) {
                val videoMime = source.videoMime
                if (videoMime == null) {
                    if (!item.spec.removeAudio) {
                        reasons.add("源没有可转封装的视频轨")
                    }
                } else if (videoMime !in MP4_VIDEO_MIMES) {
                    reasons.add("视频编码不在 MP4 兼容列表：" + videoMime)
                }
            }
            if (!item.spec.removeAudio && !item.spec.mute) {
                val audioMime = source.audioMime
                if (audioMime != null && audioMime !in MP4_AUDIO_MIMES) {
                    reasons.add("音频编码不在 MP4 兼容列表：" + audioMime)
                }
            }
        }
        if (items.size > 1) {
            val mismatch = multiItemMismatch(items)
            if (mismatch != null) {
                reasons.add(mismatch)
            }
        }
        val distinct = reasons.distinct()
        val path = if (distinct.isEmpty()) ExportPath.REMUX else ExportPath.REENCODE
        val trimLossless = path == ExportPath.REMUX && items.any { !it.spec.timeRange.isFull }
        return ExportDecision(path, distinct, trimLossless)
    }

    private fun multiItemMismatch(items: List<ExportItemInput>): String? {
        val sources = items.map { it.source }
        if (sources.any { it == null }) {
            return "多段拼接时存在无法探测的源"
        }
        val first = sources.first()
        if (first == null) {
            return "多段拼接时存在无法探测的源"
        }
        for (source in sources.drop(1)) {
            if (source == null) {
                return "多段拼接时存在无法探测的源"
            }
            if (source.videoMime != first.videoMime) {
                return "多段拼接的视频编码不一致"
            }
            if (source.audioMime != first.audioMime) {
                return "多段拼接的音频编码不一致"
            }
            if (source.width != first.width || source.height != first.height) {
                return "多段拼接的分辨率不一致"
            }
            if (source.sampleRate != first.sampleRate || source.channelCount != first.channelCount) {
                return "多段拼接的音频采样参数不一致"
            }
        }
        return null
    }
}
