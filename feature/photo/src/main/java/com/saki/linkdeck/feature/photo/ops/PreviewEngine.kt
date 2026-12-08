// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import android.graphics.Bitmap
import com.saki.linkdeck.feature.photo.decode.MemoryBudget
import com.saki.linkdeck.feature.photo.session.PhotoOp
import kotlinx.coroutines.yield
import kotlin.math.min

/**
 * 预览重放引擎：带中间检查点缓存。
 *
 * 撤销/重做与每一步参数微调都靠「源位图 + op 列表」重放；32 步 × 2MP 每次从头重放太慢，
 * 所以每 [CHUNK] 个 op 留一个检查点（最多 [MAX_CHECKPOINTS] 个），下次渲染时从「仍然匹配的
 * 最长 op 前缀」接着算。
 *
 * 内存守住 [MemoryBudget]：堆余量不足 2 倍位图字节数时不留检查点。
 *
 * 所有权：检查点与源位图永不回收（可能仍被 UI 引用），只回收本引擎自己创建的中间位图。
 */
class PreviewEngine {

    private class Checkpoint(val ops: List<PhotoOp>, val bitmap: Bitmap)

    private val checkpoints = ArrayList<Checkpoint>()

    /** 已进入检查点的位图：渲染途中绝不能 recycle（上一帧 UI 可能仍持有）。 */
    private val stored = ArrayList<Bitmap>()

    /** 换图或重置时调用：丢弃全部检查点引用（不 recycle）。 */
    fun invalidate() {
        checkpoints.clear()
        stored.clear()
    }

    private fun isStored(bitmap: Bitmap): Boolean = stored.any { it === bitmap }

    suspend fun render(
        source: Bitmap,
        ops: List<PhotoOp>,
        onProgress: (Float) -> Unit = {}
    ): Bitmap {
        val start = bestCheckpoint(ops)
        val prefixSize = start?.ops?.size ?: 0
        var current = start?.bitmap ?: source
        var owned = false
        val total = (ops.size - prefixSize).coerceAtLeast(1)
        var index = prefixSize
        while (index < ops.size) {
            val end = min(ops.size, index + CHUNK)
            val offset = (index - prefixSize).toFloat()
            val next = BitmapOps.applyAll(
                current,
                ops.subList(index, end),
                onProgress = { step -> onProgress((offset + step) / total) }
            )
            if (next !== current) {
                if (owned && !isStored(current)) current.recycle()
                current = next
                owned = true
            }
            if (end < ops.size && owned) maybeStore(ops.subList(0, end).toList(), current)
            index = end
            yield()
        }
        onProgress(1f)
        return current
    }

    private fun maybeStore(prefix: List<PhotoOp>, bitmap: Bitmap) {
        if (MemoryBudget.availableHeapBytes() < bitmap.byteCount.toLong() * 2) return
        checkpoints.add(Checkpoint(prefix, bitmap))
        stored.add(bitmap)
        while (checkpoints.size > MAX_CHECKPOINTS) {
            val dropped = checkpoints.removeAt(0)
            stored.remove(dropped.bitmap)
        }
    }

    private fun bestCheckpoint(ops: List<PhotoOp>): Checkpoint? {
        var best: Checkpoint? = null
        var bestSize = 0
        for (cp in checkpoints) {
            val size = cp.ops.size
            if (size <= bestSize || size > ops.size) continue
            if (ops.subList(0, size) == cp.ops) {
                best = cp
                bestSize = size
            }
        }
        return best
    }

    private companion object {
        const val MAX_CHECKPOINTS = 2
        const val CHUNK = 6
    }
}
