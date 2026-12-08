// Modified by saki-LinkDeck, 2026-12-08: 新增模块
@file:Suppress("UnstableApiUsage")

import java.util.Properties

plugins {
    alias(libs.plugins.agp.library)
}

val androidCompileSdkVersion = rootProject.extra["androidCompileSdkVersion"] as Int
val androidCompileSdkVersionMinor = rootProject.extra["androidCompileSdkVersionMinor"] as Int
val androidBuildToolsVersion = rootProject.extra["androidBuildToolsVersion"] as String
val androidMinSdkVersion = rootProject.extra["androidMinSdkVersion"] as Int
val androidSourceCompatibility = rootProject.extra["androidSourceCompatibility"] as JavaVersion
val androidTargetCompatibility = rootProject.extra["androidTargetCompatibility"] as JavaVersion

// ---------------------------------------------------------------------------
// 原生构建开关
//
// -PenhanceNative=true   强制启用 externalNativeBuild（缺 NDK/CMake 时由 AGP 自行下载或直接失败）
// -PenhanceNative=false  强制跳过（Kotlin 侧按「未内置原生库」处理）
// 默认 auto：仅当 SDK 里已经装好固定版本的 NDK 与 CMake 时启用。
//
// 之所以默认探测而不是无条件启用：CI 工作流按 app/src/main/cpp 或 app/build.gradle.kts
// 里的 externalNativeBuild 判断是否安装 NDK/CMake，本模块在 native/enhance 下不会被命中。
// 探测可保证在 NDK 缺失的环境里构建仍然通过；工作流补上 native/enhance 条件后，
// 同一份代码无需改动即可产出 libenhance.so。
// ---------------------------------------------------------------------------
val enhanceNdkVersion = "26.1.10909125"
val enhanceCmakeVersion = "3.22.1"

fun resolveAndroidSdkDir(): File {
    val localProperties = rootProject.file("local.properties")
    if (localProperties.isFile) {
        val props = Properties()
        localProperties.inputStream().use { props.load(it) }
        val fromLocal = props.getProperty("sdk.dir")?.trim()
        if (!fromLocal.isNullOrEmpty()) return File(fromLocal)
    }
    val fromEnv = System.getenv("ANDROID_HOME")?.takeIf { it.isNotBlank() }
        ?: System.getenv("ANDROID_SDK_ROOT")?.takeIf { it.isNotBlank() }
        ?: "/usr/local/lib/android/sdk"
    return File(fromEnv)
}

val enhanceSdkDir = resolveAndroidSdkDir()
val enhanceNdkInstalled = File(enhanceSdkDir, "ndk/$enhanceNdkVersion").isDirectory
val enhanceCmakeInstalled = File(enhanceSdkDir, "cmake/$enhanceCmakeVersion").isDirectory
val enhanceNativeMode = ((project.findProperty("enhanceNative") as String?) ?: "auto").trim().lowercase()
val enhanceNativeEnabled = when (enhanceNativeMode) {
    "true", "on", "yes" -> true
    "false", "off", "no" -> false
    else -> enhanceNdkInstalled && enhanceCmakeInstalled
}

logger.lifecycle(
    "[enhance] 原生构建" + (if (enhanceNativeEnabled) "启用" else "跳过") +
        "（mode=" + enhanceNativeMode +
        ", ndk=" + enhanceNdkInstalled +
        ", cmake=" + enhanceCmakeInstalled +
        ", sdk=" + enhanceSdkDir.absolutePath + "）"
)

android {
    namespace = "com.saki.linkdeck.enhance"
    compileSdk {
        version = release(androidCompileSdkVersion) {
            minorApiLevel = androidCompileSdkVersionMinor
        }
    }
    buildToolsVersion = androidBuildToolsVersion

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        minSdk = androidMinSdkVersion
        buildConfigField("boolean", "ENHANCE_NATIVE_BUILT", enhanceNativeEnabled.toString())

        if (enhanceNativeEnabled) {
            ndk {
                abiFilters += listOf("arm64-v8a")
            }
            externalNativeBuild {
                cmake {
                    cppFlags += "-O2"
                    // Vulkan 保持编译期关闭：CPU only。
                    arguments += "-DENHANCE_ENABLE_VULKAN=OFF"
                    arguments += "-DENHANCE_LINK_VULKAN=OFF"
                }
            }
        }
    }

    if (enhanceNativeEnabled) {
        ndkVersion = enhanceNdkVersion
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = enhanceCmakeVersion
            }
        }
    }

    compileOptions {
        sourceCompatibility = androidSourceCompatibility
        targetCompatibility = androidTargetCompatibility
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.core)
}
