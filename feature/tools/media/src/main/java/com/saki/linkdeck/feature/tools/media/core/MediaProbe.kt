// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import android.content.Context
import android.media.MediaFormat
import android.net.Uri
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.inspector.MediaExtractorCompat

data class TrackInfo(
    val index: Int,
    val mimeType: String,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val sampleRate: Int = 0,
    val channelCount: Int = 0,
    val durationUs: Long = 0L,
    val bitRate: Int = 0,
) {
    val isVideo: Boolean get() = mimeType.startsWith("video/")
    val isAudio: Boolean get() = mimeType.startsWith("audio/")
}

data class MediaSourceInfo(
    val container: ContainerType,
    val tracks: List<TrackInfo>,
    val durationMs: Long,
    val fileSizeBytes: Long,
) {
    val videoTrack: TrackInfo? get() = tracks.firstOrNull { it.isVideo }
    val audioTrack: TrackInfo? get() = tracks.firstOrNull { it.isAudio }
    val videoMime: String? get() = videoTrack?.mimeType
    val audioMime: String? get() = audioTrack?.mimeType
    val width: Int get() = videoTrack?.width ?: 0
    val height: Int get() = videoTrack?.height ?: 0
    val frameRate: Float get() = videoTrack?.frameRate ?: 0f
    val sampleRate: Int get() = audioTrack?.sampleRate ?: 0
    val channelCount: Int get() = audioTrack?.channelCount ?: 0
    val overallBitRate: Int get() = IntegrityAnalyzer.overallBitRate(fileSizeBytes, durationMs)
}

data class IntegrityReport(
    val displayName: String,
    val container: ContainerType,
    val containerSupported: Boolean,
    val tracks: List<TrackInfo>,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val overallBitRate: Int,
    val issues: List<String>,
    val unsupportedNote: String?,
) {
    val isClean: Boolean get() = issues.isEmpty()
}

/** 完整性校验的纯函数部分（轨道解析 + 问题汇总），可单测。 */
object IntegrityAnalyzer {

    const val SUPPORTED_CONTAINERS_TEXT =
        "Media3 Extractor 支持的容器：MP4 / MOV / 3GP / MKV / WebM / MPEG-TS / MPEG-PS / Ogg / FLV / WAV / MP3 / AAC / AMR / FLAC / MIDI"

    fun parseTrack(
        index: Int,
        mimeType: String?,
        width: Int,
        height: Int,
        frameRate: Float,
        sampleRate: Int,
        channelCount: Int,
        durationUs: Long,
        bitRate: Int,
    ): TrackInfo = TrackInfo(
        index = index,
        mimeType = mimeType ?: "",
        width = width,
        height = height,
        frameRate = frameRate,
        sampleRate = sampleRate,
        channelCount = channelCount,
        durationUs = durationUs,
        bitRate = bitRate,
    )

    fun overallBitRate(fileSizeBytes: Long, durationMs: Long): Int =
        if (durationMs > 0L && fileSizeBytes > 0L) ((fileSizeBytes * 8L) / durationMs).toInt() else 0

    fun issuesFor(
        container: ContainerType,
        tracks: List<TrackInfo>,
        durationMs: Long,
        fileSizeBytes: Long,
    ): List<String> {
        val issues = ArrayList<String>()
        if (tracks.isEmpty()) {
            issues.add("未解析到任何轨道，文件可能损坏或容器不受支持")
        }
        if (tracks.none { it.isVideo }) {
            issues.add("没有视频轨")
        }
        if (tracks.none { it.isAudio }) {
            issues.add("没有音频轨（纯视频或静音素材）")
        }
        if (durationMs <= 0L) {
            issues.add("时长为 0 或无法读取")
        }
        if (fileSizeBytes <= 0L) {
            issues.add("文件大小为 0 或无法读取")
        }
        val video = tracks.firstOrNull { it.isVideo }
        if (video != null && (video.width <= 0 || video.height <= 0)) {
            issues.add("视频分辨率异常")
        }
        if (!container.media3Supported) {
            issues.add("容器不在 Media3 支持范围内")
        }
        return issues
    }

    fun build(
        displayName: String,
        container: ContainerType,
        tracks: List<TrackInfo>,
        durationMs: Long,
        fileSizeBytes: Long,
    ): IntegrityReport {
        val note = if (container.media3Supported) {
            null
        } else {
            "当前容器（" + container.displayName + "）不在 Media3 支持范围内，无法读取轨道信息。" +
                SUPPORTED_CONTAINERS_TEXT
        }
        return IntegrityReport(
            displayName = displayName,
            container = container,
            containerSupported = container.media3Supported,
            tracks = tracks,
            durationMs = durationMs,
            fileSizeBytes = fileSizeBytes,
            overallBitRate = overallBitRate(fileSizeBytes, durationMs),
            issues = issuesFor(container, tracks, durationMs, fileSizeBytes),
            unsupportedNote = note,
        )
    }
}

/** 媒体探测：容器魔数 + Media3 MediaExtractorCompat 读取每轨 MediaFormat。 */
object MediaProbe {

    private const val HEADER_BYTES = 4096

    fun readHeader(context: Context, uri: Uri): ByteArray {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ContainerSniffer.readHeader(stream, HEADER_BYTES)
            } ?: ByteArray(0)
        } catch (t: Throwable) {
            ByteArray(0)
        }
    }

    fun queryFileSize(context: Context, uri: Uri): Long {
        try {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            if (descriptor != null) {
                descriptor.use {
                    val size = it.statSize
                    if (size > 0L) {
                        return size
                    }
                }
            }
        } catch (t: Throwable) {
            // 继续尝试查询列
        }
        try {
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.SIZE),
                null,
                null,
                null,
            )
            if (cursor != null) {
                cursor.use {
                    if (it.moveToFirst()) {
                        val column = it.getColumnIndex(MediaStore.MediaColumns.SIZE)
                        if (column >= 0) {
                            return it.getLong(column)
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            // 忽略
        }
        return 0L
    }

    fun queryDisplayName(context: Context, uri: Uri): String {
        try {
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )
            if (cursor != null) {
                cursor.use {
                    if (it.moveToFirst()) {
                        val column = it.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        if (column >= 0) {
                            val name = it.getString(column)
                            if (!name.isNullOrBlank()) {
                                return name
                            }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            // 忽略，退回路径片段
        }
        val segment = uri.lastPathSegment ?: "media"
        val slash = segment.lastIndexOf('/')
        return if (slash >= 0 && slash + 1 < segment.length) segment.substring(slash + 1) else segment
    }

    @OptIn(markerClass = [UnstableApi::class])
    fun probe(context: Context, uri: Uri): MediaSourceInfo? {
        val container = ContainerSniffer.sniff(readHeader(context, uri))
        val size = queryFileSize(context, uri)
        val extractor = MediaExtractorCompat(context)
        try {
            extractor.setDataSource(context, uri, emptyMap())
            val count = extractor.trackCount
            val tracks = ArrayList<TrackInfo>(count)
            for (index in 0 until count) {
                tracks.add(readTrack(index, extractor.getTrackFormat(index)))
            }
            val durationUs = tracks.maxOfOrNull { it.durationUs } ?: 0L
            return MediaSourceInfo(container, tracks, durationUs / 1000L, size)
        } catch (t: Throwable) {
            return null
        } finally {
            try {
                extractor.release()
            } catch (t: Throwable) {
                // 忽略
            }
        }
    }

    fun inspect(context: Context, uri: Uri, displayName: String): IntegrityReport {
        val info = probe(context, uri)
        if (info == null) {
            return IntegrityAnalyzer.build(
                displayName = displayName,
                container = ContainerSniffer.sniff(readHeader(context, uri)),
                tracks = emptyList(),
                durationMs = 0L,
                fileSizeBytes = queryFileSize(context, uri),
            )
        }
        return IntegrityAnalyzer.build(
            displayName = displayName,
            container = info.container,
            tracks = info.tracks,
            durationMs = info.durationMs,
            fileSizeBytes = info.fileSizeBytes,
        )
    }

    private fun readTrack(index: Int, format: MediaFormat): TrackInfo =
        IntegrityAnalyzer.parseTrack(
            index = index,
            mimeType = stringOf(format, MediaFormat.KEY_MIME),
            width = intOf(format, MediaFormat.KEY_WIDTH),
            height = intOf(format, MediaFormat.KEY_HEIGHT),
            frameRate = frameRateOf(format),
            sampleRate = intOf(format, MediaFormat.KEY_SAMPLE_RATE),
            channelCount = intOf(format, MediaFormat.KEY_CHANNEL_COUNT),
            durationUs = longOf(format, MediaFormat.KEY_DURATION),
            bitRate = intOf(format, MediaFormat.KEY_BIT_RATE),
        )

    private fun stringOf(format: MediaFormat, key: String): String? {
        return try {
            if (format.containsKey(key)) format.getString(key) else null
        } catch (t: Throwable) {
            null
        }
    }

    private fun intOf(format: MediaFormat, key: String): Int {
        return try {
            if (format.containsKey(key)) format.getInteger(key) else 0
        } catch (t: Throwable) {
            0
        }
    }

    private fun longOf(format: MediaFormat, key: String): Long {
        return try {
            if (format.containsKey(key)) format.getLong(key) else 0L
        } catch (t: Throwable) {
            0L
        }
    }

    private fun frameRateOf(format: MediaFormat): Float {
        if (!format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
            return 0f
        }
        return try {
            format.getFloat(MediaFormat.KEY_FRAME_RATE)
        } catch (t: Throwable) {
            try {
                format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat()
            } catch (t2: Throwable) {
                0f
            }
        }
    }
}
