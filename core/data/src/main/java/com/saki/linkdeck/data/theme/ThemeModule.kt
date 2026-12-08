// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.saki.linkdeck.core.common.templateApp
import com.saki.linkdeck.core.theme.BackgroundAnalyzer
import com.saki.linkdeck.core.theme.BackgroundImageStore
import com.saki.linkdeck.core.theme.BackgroundSpec
import com.saki.linkdeck.core.theme.BgPalette
import com.saki.linkdeck.core.theme.DeviceCapability
import com.saki.linkdeck.core.theme.ImageBitmapOpener
import com.saki.linkdeck.core.theme.LegacyThemeMapping
import com.saki.linkdeck.core.theme.LegacyThemeValues
import com.saki.linkdeck.core.theme.PaletteBackgroundAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * 主题模块的惰性单例入口（项目无 DI 框架，沿用 templateApp 全局 Application 的风格）。
 * 由 MainActivity 调 [ensureInitialized] 启动迁移、旧键桥接、能力采集与背景取色。
 */
object ThemeModule {

    private const val LEGACY_PREFS_NAME = "settings"
    private const val DATASTORE_FILE = "datastore/theme.preferences_pb"
    private const val MEMORY_CACHE_BYTES = 64L * 1024L * 1024L
    private const val DISK_CACHE_BYTES = 100L * 1024L * 1024L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val prefs by lazy {
        templateApp.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(scope = scope) {
            File(templateApp.filesDir, DATASTORE_FILE)
        }
    }

    val repository: DataStoreThemeRepository by lazy {
        DataStoreThemeRepository(dataStore) { readLegacyValues() }
    }

    private val storeImpl by lazy { BackgroundImageStoreImpl(templateApp) }

    val imageStore: BackgroundImageStore get() = storeImpl

    private val bitmapOpener: ImageBitmapOpener get() = storeImpl

    val analyzer: BackgroundAnalyzer by lazy { PaletteBackgroundAnalyzer(bitmapOpener) }

    val imageLoader: ImageLoader by lazy {
        ImageLoader.Builder(templateApp)
            .memoryCache { MemoryCache.Builder().maxSizeBytes(MEMORY_CACHE_BYTES).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(templateApp.cacheDir, "theme_bg").toOkioPath())
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }
            .build()
    }

    private val _palette = MutableStateFlow(BgPalette.Unspecified)
    val palette: StateFlow<BgPalette> = _palette.asStateFlow()

    private val _capability = MutableStateFlow(DeviceCapability.UNKNOWN)
    val capability: StateFlow<DeviceCapability> = _capability.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        initialized = true
        scope.launch {
            val migrated = repository.ensureMigrated()
            val cached = repository.readDeviceCapability()
            if (cached != null && DeviceCapabilityCollector.isFresh(cached)) {
                _capability.value = cached
            } else {
                val collected = DeviceCapabilityCollector.collect(templateApp)
                repository.writeDeviceCapability(collected)
                _capability.value = collected
            }
            // 迁移失败（DataStore 读不出）时不启动旧键桥接，避免用默认值覆盖用户旧设置。
            if (migrated) {
                LegacyThemeSync(
                    repository = repository,
                    prefs = prefs,
                    scope = scope,
                    backgroundSeedProvider = {
                        _palette.value.takeIf { it.isSpecified }?.seed
                    },
                ).start()
            }
            repository.state.collect { state ->
                val background = state.background
                _palette.value = if (background is BackgroundSpec.Image) {
                    analyzer.analyze(background.source)
                } else {
                    BgPalette.Unspecified
                }
            }
        }
    }

    private fun readLegacyValues(): LegacyThemeValues = LegacyThemeValues(
        colorModeValue = prefs.getInt("color_mode", LegacyThemeMapping.MODE_SYSTEM),
        keyColor = prefs.getInt("key_color", 0),
        colorStyle = prefs.getString("color_style", "").orEmpty(),
        colorSpec = prefs.getString("color_spec", "").orEmpty(),
        enableBlur = prefs.getBoolean("enable_blur", true),
    )
}
