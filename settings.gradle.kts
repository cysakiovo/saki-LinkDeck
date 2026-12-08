// Modified by saki-LinkDeck, 2026-12-08: rootProject.name
@file:Suppress("UnstableApiUsage")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
        // Modified by saki-LinkDeck, 2026-12-08: Chaquopy 的 Python 包仓库（M2 视频内核）
        maven("https://chaquo.com/pypi-13.1/")
    }
}

rootProject.name = "saki-LinkDeck"
include(
    ":app",
    ":core:common",
    ":core:ui",
    ":core:data",
    ":core:network",
    ":core:theme",
    ":feature:video",
    ":feature:files",
    ":feature:live",
    ":feature:tools",
    ":feature:photo",
    ":feature:me",
    ":feature:tools:media",
    ":native:enhance",
)
