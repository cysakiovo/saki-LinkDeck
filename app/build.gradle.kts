// Modified by saki-LinkDeck, 2026-12-08: renamed package
@file:Suppress("UnstableApiUsage")

plugins {
    alias(libs.plugins.agp.app)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.lsplugin.apksign)
    id("kotlin-parcelize")
    // Modified by saki-LinkDeck, 2026-12-08: M2 视频内核（Chaquopy + yt-dlp）
    id("com.chaquo.python")
}

val androidCompileSdkVersion = rootProject.extra["androidCompileSdkVersion"] as Int
val androidCompileSdkVersionMinor = rootProject.extra["androidCompileSdkVersionMinor"] as Int
val androidBuildToolsVersion = rootProject.extra["androidBuildToolsVersion"] as String
val androidMinSdkVersion = rootProject.extra["androidMinSdkVersion"] as Int
val androidTargetSdkVersion = rootProject.extra["androidTargetSdkVersion"] as Int
val androidSourceCompatibility = rootProject.extra["androidSourceCompatibility"] as JavaVersion
val androidTargetCompatibility = rootProject.extra["androidTargetCompatibility"] as JavaVersion
val managerVersionCode = rootProject.extra["managerVersionCode"] as Int
val managerVersionName = rootProject.extra["managerVersionName"] as String

apksign {
    storeFileProperty = "KEYSTORE_FILE"
    storePasswordProperty = "KEYSTORE_PASSWORD"
    keyAliasProperty = "KEY_ALIAS"
    keyPasswordProperty = "KEY_PASSWORD"
}

// Modified by saki-LinkDeck, 2026-12-08: M2 视频内核（Chaquopy + yt-dlp）
// 说明：插件只应用在 :app；Python 源码在 app/src/main/python/。
// 只打包纯 Python 的 certifi（保证 yt-dlp 的 SSL 校验有可用 CA 包）。
// brotli / pycryptodomex / mutagen / urllib3 / websockets / curl-cffi 不打包：
// Must 站点不依赖它们，缺失影响与体积见 docs/OPEN_QUESTIONS.md。
chaquopy {
    defaultConfig {
        version = "3.13"
        buildPython("python3.13")
        pip {
            install("yt-dlp==2026.12.6")
            install("yt-dlp-ejs==0.9.0")
            install("certifi==2026.11.20")
        }
    }
}

android {
    namespace = "com.saki.linkdeck"
    val isPrBuild = project.findProperty("IS_PR_BUILD")?.toString()?.toBoolean() ?: false

    // Modified by saki-LinkDeck, 2026-12-08: CI 签名。密钥库路径与口令只从环境变量读；
    // 未提供时不挂 signingConfig，Release 产物为未签名 APK（仅用于验证构建能否通过）。
    val releaseKeystorePath = providers.environmentVariable("LINKDECK_KEYSTORE_PATH").orNull
    signingConfigs {
        create("release") {
            if (!releaseKeystorePath.isNullOrBlank()) {
                storeFile = file(releaseKeystorePath)
                storePassword = providers.environmentVariable("LINKDECK_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("LINKDECK_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("LINKDECK_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            vcsInfo.include = false
            if (isPrBuild) applicationIdSuffix = ".dev"
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (!releaseKeystorePath.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    packaging {
        dex {
            useLegacyPackaging = true
        }
        jniLibs {
            useLegacyPackaging = true
            excludes += "lib/*/libandroidx.graphics.path.so"
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    androidResources {
        generateLocaleConfig = true
        // Keep unfinished translations in source without advertising or shipping them.
        localeFilters += listOf("en", "zh-rCN", "zh-rTW", "zh-rHK")
    }
    compileSdk {
        version =
            release(androidCompileSdkVersion) {
                minorApiLevel = androidCompileSdkVersionMinor
            }
    }
    buildToolsVersion = androidBuildToolsVersion

    defaultConfig {
        applicationId = "com.saki.linkdeck"
        minSdk = androidMinSdkVersion
        targetSdk = androidTargetSdkVersion
        versionCode = managerVersionCode
        versionName = managerVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("boolean", "IS_PR_BUILD", isPrBuild.toString())

        // Chaquopy 强制要求 abiFilters（Python 解释器是原生组件）。
        // Python 3.13 只提供 arm64-v8a 与 x86_64（armeabi-v7a / x86 仅 Python 3.11 及更早提供），
        // 因此这是不排除任何现行设备/模拟器的最大集合；是否只留 arm64-v8a 待用户拍板。
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }

    compileOptions {
        sourceCompatibility = androidSourceCompatibility
        targetCompatibility = androidTargetCompatibility
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) {
        it.packaging.resources.excludes.addAll(listOf("META-INF/**", "kotlin/**", "**.bin"))
    }
}

base {
    archivesName.set(
        "saki-LinkDeck_v${managerVersionName}_${managerVersionCode}"
    )
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:ui"))
    implementation(project(":core:data"))
    implementation(project(":core:network"))
    implementation(project(":core:theme"))
    implementation(project(":feature:video"))
    implementation(project(":feature:files"))
    implementation(project(":feature:live"))
    implementation(project(":feature:tools"))
    implementation(project(":feature:photo"))
    implementation(project(":feature:me"))
    implementation(project(":feature:tools:media"))
    implementation(project(":native:enhance"))
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.navigationevent.compose)

    implementation(libs.kotlinx.coroutines.core)

    implementation(libs.commonmark)
    implementation(libs.commonmark.ext.gfm.tables)
    implementation(libs.commonmark.ext.gfm.strikethrough)
    implementation(libs.commonmark.ext.autolink)
    implementation(libs.commonmark.ext.task.list.items)

    implementation(libs.androidx.webkit)

    implementation(libs.hiddenapibypass)

    implementation(libs.miuix.ui)
    implementation(libs.miuix.icons)
    implementation(libs.miuix.nav)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.blur)

    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp)

    implementation(libs.material.kolor)
    // Modified by saki-LinkDeck, 2026-12-08: M2 视频合并（零 ffmpeg）
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.exoplayer)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlinx.serialization.json)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)

}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}
