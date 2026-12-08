// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.settings

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import com.saki.linkdeck.core.common.templateApp

/**
 * 应用内语言：LocaleManager 仅 API 33+ 可用，31/32 走系统语言。
 */
object LanguageSwitcher {
    const val TAG_SYSTEM = ""
    const val TAG_ZH_HANS = "zh-Hans-CN"
    const val TAG_ZH_HANT = "zh-Hant-TW"
    const val TAG_EN = "en"

    val TAGS: List<String> = listOf(TAG_SYSTEM, TAG_ZH_HANS, TAG_ZH_HANT, TAG_EN)

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun apply(tag: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        runCatching {
            val manager = templateApp.getSystemService(LocaleManager::class.java) ?: return
            manager.applicationLocales = if (tag.isBlank()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(tag)
            }
        }
    }
}
