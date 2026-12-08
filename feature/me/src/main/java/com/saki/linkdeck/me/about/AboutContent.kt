// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.about

/** 依赖许可条目。数据取自仓库 THIRD_PARTY_NOTICES.md 第 1 节（随 APK 分发的组件），不联网。 */
data class LicenseEntry(val name: String, val license: String)

/** 关于页内置常量。 */
object AboutContent {
    const val APP_NAME = "saki-LinkDeck"
    const val SOURCE_URL = "https://github.com/cysakiovo/saki-LinkDeck"
    const val PROJECT_LICENSE = "GPL-3.0-only"
    const val MIN_SDK = 31
    const val TARGET_SDK = 37

    val licenses: List<LicenseEntry> = listOf(
        LicenseEntry("KernelSU-Style-UI-Kit（整体）", "GPL-3.0-only"),
        LicenseEntry("kit 内 5 个液态玻璃文件", "Apache-2.0"),
        LicenseEntry("Gradle Wrapper 9.7.1", "Apache-2.0"),
        LicenseEntry("miuix 0.9.4", "Apache-2.0"),
        LicenseEntry("materialKolor 5.0.1", "MIT"),
        LicenseEntry("OkHttp 5.5.0", "Apache-2.0"),
        LicenseEntry("HiddenApiBypass 6.1", "Apache-2.0"),
        LicenseEntry("AndroidX（activity / compose / lifecycle / navigationevent / webkit / core）", "Apache-2.0"),
        LicenseEntry("Kotlin / kotlinx-coroutines / kotlinx-serialization", "Apache-2.0"),
        LicenseEntry("裁剪组件 lib/cropper（34 个 .kt，vendored 到 feature/photo）", "Apache-2.0"),
        LicenseEntry("手势组件 lib/gesture（3 个 .kt，vendored 到 feature/photo）", "Apache-2.0"),
        LicenseEntry("androidx.exifinterface 1.4.2", "Apache-2.0"),
        LicenseEntry("Chaquopy 17.2.0", "MIT"),
        LicenseEntry("Python 3.13", "PSF-2.0"),
        LicenseEntry("yt-dlp 2026.12.6", "Unlicense"),
        LicenseEntry("yt-dlp-ejs 0.9.0", "Unlicense AND MIT AND ISC"),
        LicenseEntry("certifi 2026.11.20", "MPL-2.0"),
        LicenseEntry("setuptools 68.2.2", "MIT"),
        LicenseEntry("pyelftools 0.26", "Public domain"),
        LicenseEntry("Media3 1.11.1", "Apache-2.0"),
        LicenseEntry("Coil 3.6.3", "Apache-2.0"),
        LicenseEntry("AndroidX DataStore 1.3.0", "Apache-2.0"),
        LicenseEntry("AndroidX Palette 1.1.0", "Apache-2.0"),
        LicenseEntry("okio 3.18.1", "Apache-2.0"),
    )

    /** 来源台账摘要，取自仓库 docs/PROVENANCE.md。 */
    val provenanceSummary: List<String> = listOf(
        "M0 骨架的 UI 与工程文件取自 KernelSU-Style-UI-Kit（快照 commit 6fbf3d6b68440aa3881d59f1da617ff237f51042，取用日期 2026-12-08，取用 146 个文件、现存 136 个），整体许可 GPL-3.0。",
        "其中 5 个液态玻璃相关文件在上游文件头另行声明 Apache-2.0，已在文件头保留修改声明。",
        "裁剪组件 lib/cropper 与手势组件 lib/gesture 以 Apache-2.0 vendored 到 feature/photo，逐文件登记。",
        "所有取用文件的原文件头与版权声明原样保留；逐文件登记见仓库 docs/PROVENANCE.md，第三方许可汇总见 THIRD_PARTY_NOTICES.md。",
    )
}
