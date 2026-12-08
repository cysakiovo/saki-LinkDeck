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
        // spike V1：Chaquopy 的 Python 包仓库（Maven 布局）
        maven("https://chaquo.com/pypi-13.1/")
    }
}

rootProject.name = "KernelSUStyleUIKit"
include(":app")
