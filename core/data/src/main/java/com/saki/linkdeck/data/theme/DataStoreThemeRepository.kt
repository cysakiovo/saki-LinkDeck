// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.saki.linkdeck.core.theme.DeviceCapability
import com.saki.linkdeck.core.theme.LegacyThemeMapping
import com.saki.linkdeck.core.theme.LegacyThemeValues
import com.saki.linkdeck.core.theme.ThemeRepository
import com.saki.linkdeck.core.theme.ThemeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * DataStore 版主题仓库（docs/ADR-theme-background.md §2.3 / §2.4）。
 *
 * 旧键读取抽象成 [legacyReader]，便于 JVM 单测；迁移只做一次，成功后写 schema_version = 1，
 * 之后不再读旧键（旧键保留不删）。
 */
class DataStoreThemeRepository(
    private val dataStore: DataStore<Preferences>,
    private val legacyReader: () -> LegacyThemeValues,
) : ThemeRepository {

    private val migrationMutex = Mutex()

    override val state: Flow<ThemeState> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { prefs -> ThemeKeys.read(prefs) }
        .distinctUntilChanged()

    /** v0 → v1 迁移；返回是否已处于 v1（读失败或写失败返回 false，调用方不应启动旧键桥接）。 */
    suspend fun ensureMigrated(): Boolean = migrationMutex.withLock {
        val current = runCatching { dataStore.data.first() }.getOrNull() ?: return@withLock false
        if (current[ThemeKeys.SCHEMA_VERSION] != null) return@withLock true
        runCatching {
            dataStore.edit { prefs ->
                ThemeKeys.write(prefs, LegacyThemeMapping.fromLegacy(legacyReader()))
            }
        }.isSuccess
    }

    override suspend fun update(transform: ThemeState.() -> ThemeState) {
        dataStore.edit { prefs ->
            val base = if (prefs[ThemeKeys.SCHEMA_VERSION] == null) {
                LegacyThemeMapping.fromLegacy(legacyReader())
            } else {
                ThemeKeys.read(prefs)
            }
            ThemeKeys.write(prefs, base.transform())
        }
    }

    override suspend fun resetToDefault() {
        dataStore.edit { prefs -> ThemeKeys.write(prefs, ThemeState()) }
    }

    /** 三种背景类型各自上次保存的设置（与当前类型无关），供个性化页切换类型时恢复。 */
    suspend fun readStoredBackgrounds(): StoredBackgrounds? = runCatching {
        ThemeKeys.readStoredBackgrounds(dataStore.data.first())
    }.getOrNull()

    suspend fun readDeviceCapability(): DeviceCapability? = runCatching {
        DeviceCapabilityCodec.decode(dataStore.data.first()[ThemeKeys.DEVICE_CAPABILITY])
    }.getOrNull()

    suspend fun writeDeviceCapability(capability: DeviceCapability) {
        runCatching {
            dataStore.edit { prefs ->
                prefs[ThemeKeys.DEVICE_CAPABILITY] = DeviceCapabilityCodec.encode(capability)
            }
        }
    }
}
