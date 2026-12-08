// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.provider

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Tune
import com.saki.linkdeck.enhance.EnhanceNative
import com.saki.linkdeck.feature.tools.ToolsAppContext
import com.saki.linkdeck.feature.tools.enhance.ModelStore
import com.saki.linkdeck.feature.tools.enhance.ui.EnhanceScreen
import com.saki.linkdeck.feature.tools.enhance.ui.EnhanceTasksScreen
import com.saki.linkdeck.feature.tools.enhance.ui.EnhanceSettingsScreen
import com.saki.linkdeck.feature.tools.enhance.ui.ModelScreen
import com.saki.linkdeck.feature.tools.registry.ToolEntry
import com.saki.linkdeck.feature.tools.registry.ToolGroup
import com.saki.linkdeck.feature.tools.registry.ToolProvider

/** M5 工具注册：超分（A13）、补帧（A12）、后台任务（A17）、模型按需下载。 */
class EnhanceToolProvider : ToolProvider {

    override fun entries(): List<ToolEntry> {
        val native = EnhanceNative.nativeBuilt
        val upscaleReady = native && modelReady(EnhanceNative.UPSCALE_SUBDIR)
        val rifeReady = native && modelReady(EnhanceNative.RIFE_SUBDIR)
        return listOf(
            ToolEntry(
                id = "enhance.upscale",
                title = "超分增强",
                summary = "Real-ESRGAN 单张图片 / 视频超分（CPU）",
                group = ToolGroup.IMAGE,
                icon = Icons.Rounded.AutoFixHigh,
                available = upscaleReady,
                unavailableReason = when {
                    upscaleReady -> null
                    !native -> NATIVE_MISSING
                    else -> MODEL_MISSING
                },
                content = { onBack -> EnhanceScreen(onBack = onBack) }
            ),
            ToolEntry(
                id = "enhance.interpolate",
                title = "补帧",
                summary = "RIFE 视频补帧（CPU）",
                group = ToolGroup.VIDEO,
                icon = Icons.Rounded.SlowMotionVideo,
                available = rifeReady,
                unavailableReason = when {
                    rifeReady -> null
                    !native -> NATIVE_MISSING
                    else -> MODEL_MISSING
                },
                content = { onBack -> EnhanceScreen(onBack = onBack, initialTab = 1) }
            ),
            ToolEntry(
                id = "enhance.tasks",
                title = "增强任务",
                summary = "后台增强进度与取消",
                group = ToolGroup.SYSTEM,
                icon = Icons.Rounded.PendingActions,
                content = { onBack -> EnhanceTasksScreen(onBack = onBack) }
            ),
            ToolEntry(
                id = "enhance.models",
                title = "模型管理",
                summary = "按需下载超分 / 补帧模型",
                group = ToolGroup.SYSTEM,
                icon = Icons.Rounded.Download,
                content = { onBack -> ModelScreen(onBack = onBack) }
            ),
            ToolEntry(
                id = "enhance.settings",
                title = "增强设置",
                summary = "线程数、FP16 与内存预算",
                group = ToolGroup.SYSTEM,
                icon = Icons.Rounded.Tune,
                content = { onBack -> EnhanceSettingsScreen(onBack = onBack) }
            )
        )
    }

    private fun modelReady(subdir: String): Boolean {
        val context = ToolsAppContext.get() ?: return false
        return ModelStore.modelFilesReady(ModelStore.root(context), subdir)
    }

    private companion object {
        const val NATIVE_MISSING = "当前构建未包含原生增强库"
        const val MODEL_MISSING = "需要先下载模型"
    }
}
