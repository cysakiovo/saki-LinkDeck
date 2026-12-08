// Modified by saki-LinkDeck, 2026-12-08: project name, version and archivesName
plugins {
    alias(libs.plugins.agp.app) apply false
    alias(libs.plugins.agp.library) apply false
    alias(libs.plugins.kotlin) apply false
    alias(libs.plugins.compose.compiler) apply false
    // Modified by saki-LinkDeck, 2026-12-08: M2 视频内核（Chaquopy + yt-dlp）
    id("com.chaquo.python") version "17.2.0" apply false
}

extra["androidMinSdkVersion"] = 31
extra["androidTargetSdkVersion"] = 37
extra["androidCompileSdkVersion"] = 37
extra["androidCompileSdkVersionMinor"] = 0
extra["androidBuildToolsVersion"] = "37.0.0"
extra["androidSourceCompatibility"] = JavaVersion.VERSION_21
extra["androidTargetCompatibility"] = JavaVersion.VERSION_21
extra["managerVersionCode"] = 1
extra["managerVersionName"] = "1.0.0"
