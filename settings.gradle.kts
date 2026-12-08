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
