// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

/**
 * 编辑操作日志里的一环。
 *
 * 撤销/重做 = 重放日志，**不做全量位图快照**；
 * 每个 op 都只记参数，导出与预览都从「源位图 + ops」重放得到。
 */
sealed interface PhotoOp {

    /** 裁剪：归一化矩形，相对「应用到这里为止」的位图坐标系。 */
    data class Crop(val rect: NormalizedRect) : PhotoOp

    /** 旋转：90 / 180 / 270。 */
    data class Rotate(val degrees: Int) : PhotoOp

    /** 翻转：水平 / 垂直。 */
    data class Flip(val horizontal: Boolean, val vertical: Boolean) : PhotoOp

    /** 调整尺寸：目标像素宽高。 */
    data class Resize(val width: Int, val height: Int) : PhotoOp

    /** 调色链上的一步：基础调色或预设滤镜。[id] 在同一张图的日志里唯一。 */
    data class Tone(val id: Long, val spec: ToneSpec, val enabled: Boolean = true) : PhotoOp

    /** 改某一步的参数或开关；折叠时按 [id] 定位，定位不到则忽略。 */
    data class EditTone(
        val id: Long,
        val spec: ToneSpec? = null,
        val enabled: Boolean? = null
    ) : PhotoOp

    /** 删除某一步（调色步或标记层）。 */
    data class RemoveStep(val id: Long) : PhotoOp

    /** 在同类步骤（调色链 / 标记层）内上移（delta < 0）或下移（delta > 0）。 */
    data class MoveStep(val id: Long, val delta: Int) : PhotoOp

    /** 标记层：涂鸦 / 文字 / 形状 / 马赛克。 */
    data class Markup(val id: Long, val layer: MarkupLayer) : PhotoOp
}

/** 带 id 的步骤（调色步、标记层）；几何 op 与编辑 op 返回 null。 */
fun PhotoOp.stepId(): Long? = when (this) {
    is PhotoOp.Tone -> id
    is PhotoOp.Markup -> id
    else -> null
}

/** 是否参与渲染：被关掉的调色步不产生像素变化。 */
fun PhotoOp.isRenderable(): Boolean = when (this) {
    is PhotoOp.Tone -> enabled
    else -> true
}

fun PhotoOp.summary(): String = when (this) {
    is PhotoOp.Crop -> "裁剪"
    is PhotoOp.Rotate -> "旋转 " + degrees + " 度"
    is PhotoOp.Flip -> when {
        horizontal && vertical -> "水平+垂直翻转"
        horizontal -> "水平翻转"
        else -> "垂直翻转"
    }
    is PhotoOp.Resize -> "尺寸 " + width + "x" + height
    is PhotoOp.Tone -> (if (enabled) "" else "（关）") + spec.label
    is PhotoOp.EditTone -> "调整 " + (spec?.label ?: "开关")
    is PhotoOp.RemoveStep -> "删除步骤"
    is PhotoOp.MoveStep -> if (delta > 0) "下移步骤" else "上移步骤"
    is PhotoOp.Markup -> layer.label
}
