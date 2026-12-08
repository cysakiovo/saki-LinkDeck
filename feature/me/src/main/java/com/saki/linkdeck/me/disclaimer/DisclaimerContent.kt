// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.disclaimer

import com.saki.linkdeck.core.common.templateApp
import com.saki.linkdeck.data.settings.MePreferenceStore

/**
 * 免责声明文案（内置 app/src/main/assets/disclaimer_v2.md）与同意状态。
 *
 * 同意状态存 DataStore 的 disclaimerAcceptedVersion；文案版本递增时必须重新确认。
 */
object DisclaimerContent {
    /** 当前内置文案版本，与 assets 文件名 disclaimer_v2.md 对应。 */
    const val CURRENT_VERSION = 2
    const val ASSET_NAME = "disclaimer_v2.md"

    /** currentVersion 可显式传入，便于单测验证「文案升级后必须重新确认」的语义。 */
    fun needsConsent(acceptedVersion: Int, currentVersion: Int = CURRENT_VERSION): Boolean =
        acceptedVersion < currentVersion

    fun loadText(): String? = runCatching {
        templateApp.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
    }.getOrNull()

    suspend fun acceptedVersion(): Int = MePreferenceStore.disclaimerAcceptedVersion()

    suspend fun accept() {
        MePreferenceStore.setDisclaimerAcceptedVersion(CURRENT_VERSION)
    }
}
