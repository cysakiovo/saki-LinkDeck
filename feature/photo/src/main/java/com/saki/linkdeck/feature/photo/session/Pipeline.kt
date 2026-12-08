// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

/**
 * 把日志里的 op 折叠成最终步骤列表。
 *
 * 调色链的「开关 / 改参数 / 调顺序 / 删除」都以**可重放**的编辑 op 记录在日志里
 * （[PhotoOp.EditTone] / [PhotoOp.MoveStep] / [PhotoOp.RemoveStep]），
 * 这里按日志顺序折叠出当前生效的步骤；预览与导出都只依赖折叠结果，
 * 因此撤销/重做不需要任何位图快照。
 */
object Pipeline {

    /** 折叠后的完整步骤（含被禁用的调色步）；标记层恒排在最后。 */
    fun steps(ops: List<PhotoOp>): List<PhotoOp> {
        val base = ArrayList<PhotoOp>()
        val marks = ArrayList<PhotoOp>()
        for (op in ops) {
            when (op) {
                is PhotoOp.Tone -> base.add(op)
                is PhotoOp.Markup -> marks.add(op)
                is PhotoOp.EditTone -> edit(base, op)
                is PhotoOp.RemoveStep -> {
                    base.removeAll { it.stepId() == op.id }
                    marks.removeAll { it.stepId() == op.id }
                }
                is PhotoOp.MoveStep -> {
                    move(base, op)
                    move(marks, op)
                }
                else -> base.add(op)
            }
        }
        return base + marks
    }

    /** 折叠后真正参与渲染的步骤（跳过被禁用的调色步）。 */
    fun renderable(ops: List<PhotoOp>): List<PhotoOp> = steps(ops).filter { it.isRenderable() }

    /** 折叠后的调色链（按生效顺序，含被禁用的步）。 */
    fun toneSteps(ops: List<PhotoOp>): List<PhotoOp.Tone> = steps(ops).filterIsInstance<PhotoOp.Tone>()

    /** 折叠后的标记层（按生效顺序）。 */
    fun markupLayers(ops: List<PhotoOp>): List<PhotoOp.Markup> = steps(ops).filterIsInstance<PhotoOp.Markup>()

    private fun edit(list: MutableList<PhotoOp>, op: PhotoOp.EditTone) {
        val index = list.indexOfFirst { it.stepId() == op.id }
        if (index < 0) return
        val current = list[index] as? PhotoOp.Tone ?: return
        list[index] = current.copy(
            spec = op.spec ?: current.spec,
            enabled = op.enabled ?: current.enabled
        )
    }

    private fun move(list: MutableList<PhotoOp>, op: PhotoOp.MoveStep) {
        val from = list.indexOfFirst { it.stepId() == op.id }
        if (from < 0) return
        val idIndices = list.mapIndexedNotNull { index, item ->
            if (item.stepId() != null) index else null
        }
        val position = idIndices.indexOf(from)
        if (position < 0) return
        val target = position + if (op.delta > 0) 1 else -1
        if (target < 0 || target >= idIndices.size) return
        val to = idIndices[target]
        val item = list.removeAt(from)
        list.add(to, item)
    }
}
