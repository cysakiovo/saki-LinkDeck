// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.saki.linkdeck.core.common.templateApp
import com.saki.linkdeck.data.update.UpdatePrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

/** M6 新增的 DataStore 键（全部落在 me.preferences_pb，不动主题与旧 settings 键）。 */
object MeKeys {
    val readAnnouncementIds = stringSetPreferencesKey("readAnnouncementIds")
    val announcementCacheJson = stringPreferencesKey("announcementCacheJson")
    val disclaimerAcceptedVersion = intPreferencesKey("disclaimerAcceptedVersion")
    val updateLastCheckEpochMs = longPreferencesKey("updateLastCheckEpochMs")
    val updateEtag = stringPreferencesKey("updateEtag")
    val updateIgnoredTag = stringPreferencesKey("updateIgnoredTag")
    val updateCachedReleaseJson = stringPreferencesKey("updateCachedReleaseJson")
    val notificationEnabled = booleanPreferencesKey("notificationEnabled")
    val languageTag = stringPreferencesKey("languageTag")
    val enhanceThreads = intPreferencesKey("enhanceThreads")
    val enhanceFp16 = booleanPreferencesKey("enhanceFp16")
    val enhanceBackend = stringPreferencesKey("enhanceBackend")

    val allNames: List<String> = listOf(
        "readAnnouncementIds",
        "announcementCacheJson",
        "disclaimerAcceptedVersion",
        "updateLastCheckEpochMs",
        "updateEtag",
        "updateIgnoredTag",
        "updateCachedReleaseJson",
        "notificationEnabled",
        "languageTag",
        "enhanceThreads",
        "enhanceFp16",
        "enhanceBackend",
    )
}

/**
 * 「我的 / 更新 / 设置」共用的偏好仓库：公告已读、免责声明版本、更新检查状态、
 * 通知开关、语言、增强参数。文件独立于主题的 theme.preferences_pb。
 */
object MePreferenceStore : UpdatePrefs {
    private const val DATASTORE_FILE = "datastore/me.preferences_pb"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(scope = scope) {
            File(templateApp.filesDir, DATASTORE_FILE)
        }
    }

    private val prefs: Flow<Preferences>
        get() = dataStore.data.catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }

    private fun <T> flowOf(key: Preferences.Key<T>, default: T): Flow<T> =
        prefs.map { it[key] ?: default }

    private suspend fun <T> read(key: Preferences.Key<T>, default: T): T = prefs.first()[key] ?: default

    private suspend fun <T> write(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private suspend fun <T> drop(key: Preferences.Key<T>) {
        dataStore.edit { it.remove(key) }
    }

    // ---- 公告 ----

    val readAnnouncementIdsFlow: Flow<Set<String>>
        get() = flowOf(MeKeys.readAnnouncementIds, emptySet())

    suspend fun readAnnouncementIds(): Set<String> = read(MeKeys.readAnnouncementIds, emptySet())

    suspend fun markAnnouncementRead(id: String) {
        if (id.isBlank()) return
        dataStore.edit { current ->
            val existing = current[MeKeys.readAnnouncementIds] ?: emptySet()
            current[MeKeys.readAnnouncementIds] = existing + id
        }
    }

    suspend fun announcementCacheJson(): String? =
        read(MeKeys.announcementCacheJson, "").takeIf { it.isNotBlank() }

    suspend fun saveAnnouncementCache(json: String) {
        write(MeKeys.announcementCacheJson, json)
    }

    // ---- 免责声明 ----

    val disclaimerAcceptedVersionFlow: Flow<Int>
        get() = flowOf(MeKeys.disclaimerAcceptedVersion, 0)

    suspend fun disclaimerAcceptedVersion(): Int = read(MeKeys.disclaimerAcceptedVersion, 0)

    suspend fun setDisclaimerAcceptedVersion(version: Int) {
        write(MeKeys.disclaimerAcceptedVersion, version)
    }

    // ---- 更新（UpdatePrefs） ----

    override suspend fun lastCheckEpochMs(): Long = read(MeKeys.updateLastCheckEpochMs, 0L)

    override suspend fun etag(): String? = read(MeKeys.updateEtag, "").takeIf { it.isNotBlank() }

    override suspend fun cachedReleaseJson(): String? =
        read(MeKeys.updateCachedReleaseJson, "").takeIf { it.isNotBlank() }

    override suspend fun ignoredTag(): String? = read(MeKeys.updateIgnoredTag, "").takeIf { it.isNotBlank() }

    override suspend fun save(etag: String?, releaseJson: String?, checkedAt: Long) {
        dataStore.edit { current ->
            if (etag != null) current[MeKeys.updateEtag] = etag else current.remove(MeKeys.updateEtag)
            if (releaseJson != null) current[MeKeys.updateCachedReleaseJson] = releaseJson
            current[MeKeys.updateLastCheckEpochMs] = checkedAt
        }
    }

    override suspend fun setIgnoredTag(tag: String?) {
        if (tag.isNullOrBlank()) drop(MeKeys.updateIgnoredTag) else write(MeKeys.updateIgnoredTag, tag)
    }

    // ---- 设置 ----

    val notificationEnabledFlow: Flow<Boolean>
        get() = flowOf(MeKeys.notificationEnabled, true)

    suspend fun notificationEnabled(): Boolean = read(MeKeys.notificationEnabled, true)

    suspend fun setNotificationEnabled(enabled: Boolean) {
        write(MeKeys.notificationEnabled, enabled)
    }

    /** 空串表示「跟随系统」。 */
    val languageTagFlow: Flow<String>
        get() = flowOf(MeKeys.languageTag, "")

    suspend fun languageTag(): String = read(MeKeys.languageTag, "")

    suspend fun setLanguageTag(tag: String) {
        write(MeKeys.languageTag, tag)
    }

    val enhanceThreadsFlow: Flow<Int>
        get() = flowOf(MeKeys.enhanceThreads, DEFAULT_ENHANCE_THREADS)

    suspend fun enhanceThreads(): Int = read(MeKeys.enhanceThreads, DEFAULT_ENHANCE_THREADS)

    suspend fun setEnhanceThreads(threads: Int) {
        write(MeKeys.enhanceThreads, threads.coerceIn(1, 16))
    }

    val enhanceFp16Flow: Flow<Boolean>
        get() = flowOf(MeKeys.enhanceFp16, false)

    suspend fun enhanceFp16(): Boolean = read(MeKeys.enhanceFp16, false)

    suspend fun setEnhanceFp16(enabled: Boolean) {
        write(MeKeys.enhanceFp16, enabled)
    }

    val enhanceBackendFlow: Flow<String>
        get() = flowOf(MeKeys.enhanceBackend, DEFAULT_ENHANCE_BACKEND)

    suspend fun enhanceBackend(): String = read(MeKeys.enhanceBackend, DEFAULT_ENHANCE_BACKEND)

    suspend fun setEnhanceBackend(backend: String) {
        write(MeKeys.enhanceBackend, backend)
    }

    const val DEFAULT_ENHANCE_THREADS = 4
    const val DEFAULT_ENHANCE_BACKEND = "auto"
}
