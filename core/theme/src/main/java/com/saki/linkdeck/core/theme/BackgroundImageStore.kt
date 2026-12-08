// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import android.net.Uri
import androidx.compose.ui.unit.Dp

/**
 * 背景图片存储（docs/ADR-theme-background.md §2.3 / §3.3 / §3.4）。
 * 实现放在 :core:data（需要 Context）。
 */
interface BackgroundImageStore {

    /** 复制进 filesDir/theme/bg/，返回应用私有文件来源。 */
    suspend fun importFromUri(uri: Uri): ImageSource.LocalFile

    /** 删除背景文件并清理派生缓存。 */
    suspend fun delete(source: ImageSource)

    /** 解析为可加载的 Uri；文件缺失返回 null（调用方必须回退，不得崩溃）。 */
    fun resolve(source: ImageSource): Uri?

    /** 离线预模糊：按 source + 模糊半径缓存，返回缓存文件 Uri；不可用时返回 null。 */
    suspend fun prepareBlurred(source: ImageSource, blurRadius: Dp, maxSizePx: Int): Uri?
}
