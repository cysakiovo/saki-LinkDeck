// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import com.saki.linkdeck.feature.photo.session.PhotoOp
import com.saki.linkdeck.feature.photo.session.ToneSpec

/** 一趟全图遍历：要么一个合并后的矩阵，要么一张带强度的 LUT。 */
sealed interface TonePass

class MatrixPass(val matrix: FloatArray) : TonePass

class LutPass(val lut: Lut3D, val intensity: Float) : TonePass

/**
 * 把调色链编译成尽量少的几趟遍历。
 *
 * - 被关掉的步骤直接跳过；
 * - 相邻的矩阵类步骤（基础调色、矩阵滤镜）合并成一个矩阵（矩阵可结合）；
 * - LUT 类滤镜单独一趟，并保持它在链里的先后位置。
 */
object ToneProgram {

    fun compile(steps: List<PhotoOp.Tone>): List<TonePass> {
        val out = ArrayList<TonePass>()
        var pending: FloatArray? = null
        for (step in steps) {
            if (!step.enabled) continue
            val matrix = matrixOf(step.spec)
            if (matrix != null) {
                pending = if (pending == null) matrix else ColorMatrixMath.concat(pending, matrix)
                continue
            }
            flush(out, pending)
            pending = null
            val preset = (step.spec as ToneSpec.Preset).filter
            val intensity = (step.spec as ToneSpec.Preset).intensity.coerceIn(0f, 1f)
            if (intensity > 0f) out.add(LutPass(LutFilters.of(preset), intensity))
        }
        flush(out, pending)
        return out
    }

    /** 该步骤的矩阵；LUT 类返回 null。 */
    private fun matrixOf(spec: ToneSpec): FloatArray? = when (spec) {
        is ToneSpec.Adjust -> ColorMatrixMath.adjust(spec.params)
        is ToneSpec.Preset -> {
            val m = ColorMatrixMath.preset(spec.filter) ?: return null
            ColorMatrixMath.blend(m, spec.intensity)
        }
    }

    private fun flush(out: ArrayList<TonePass>, pending: FloatArray?) {
        if (pending == null) return
        if (!ColorMatrixMath.isIdentity(pending)) out.add(MatrixPass(pending))
    }
}
