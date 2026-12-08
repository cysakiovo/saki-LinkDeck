// Modified by saki-LinkDeck, 2026-12-08: M3 下载任务模型（ADR-003 §3.3）
package com.saki.linkdeck.feature.files.data

/** 任务状态。引擎与 UI 只依据状态行动，不解析文案。 */
enum class TaskState { QUEUED, RUNNING, PAUSED, FAILED, COMPLETED, CANCELED }

/**
 * 单个分片的落盘进度。[end] 为闭区间末尾；[end] < [start] 表示长度未知（开区间，读到 EOF 为止）。
 */
data class SegmentState(
    val index: Int,
    val start: Long,
    val end: Long,
    val downloaded: Long,
    val done: Boolean,
) {
    val length: Long get() = if (end >= start) end - start + 1L else 0L
    val remaining: Long get() = (length - downloaded).coerceAtLeast(0L)
    val nextOffset: Long get() = start + downloaded
    val openEnded: Boolean get() = end < start
}

/**
 * 下载任务。落盘为私有目录 JSON，不引入 Room（避免 KSP 改动根构建脚本）。
 * 票据不落盘：续传时重新 resolveDownload，已落盘分片保留。
 */
data class DownloadTask(
    val id: String,
    val providerId: String,
    val providerName: String,
    val link: String,
    val passcode: String? = null,
    val nodeId: String,
    val nodeName: String,
    val nodeSize: Long,
    /** 节点级 Provider 元数据（如 Mega 文件夹内节点密钥），供 resolveDownload 重建节点。 */
    val nodeMeta: Map<String, String> = emptyMap(),
    val state: TaskState,
    val partPath: String,
    val totalSize: Long,
    val supportsRange: Boolean,
    val segments: List<SegmentState>,
    val createdAt: Long,
    val updatedAt: Long,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val finalUri: String? = null,
    val finalName: String? = null,
    val checksumKind: String? = null,
    val checksumValue: String? = null,
    val checksumConditional: Boolean = true,
) {
    val downloadedBytes: Long get() = segments.sumOf { it.downloaded }

    val progress: Float
        get() = if (totalSize > 0L) {
            (downloadedBytes.toDouble() / totalSize.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

    val isFinished: Boolean get() = state == TaskState.COMPLETED || state == TaskState.CANCELED
}
