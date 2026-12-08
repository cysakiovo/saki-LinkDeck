// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.update

import android.content.Context
import com.saki.linkdeck.core.common.BuildConfig
import com.saki.linkdeck.data.settings.MePreferenceStore
import com.saki.linkdeck.data.update.ReleaseInfo
import com.saki.linkdeck.data.update.UpdateRepository
import com.saki.linkdeck.data.update.VersionCompare
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

enum class UpdatePhase { Idle, Checking, Available, UpToDate, Downloading, ReadyToInstall, Failed }

data class UpdateState(
    val phase: UpdatePhase = UpdatePhase.Idle,
    val release: ReleaseInfo? = null,
    val ignoredTag: String? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val file: File? = null,
    val error: String? = null,
    val notModified: Boolean = false,
    val fromCache: Boolean = false,
    val skippedByInterval: Boolean = false,
    val lastCheckEpochMs: Long = 0L,
    val degraded: Boolean = false,
)

/** 应用内更新的进程内状态机：检查 → 下载（前台服务）→ 安装。 */
object UpdateController {
    private val repository = UpdateRepository(MePreferenceStore)
    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun currentVersion(): String = BuildConfig.APP_VERSION_NAME

    internal fun update(block: (UpdateState) -> UpdateState) {
        _state.update(block)
    }

    fun hasSha256(release: ReleaseInfo?): Boolean {
        val apk = release?.apkAsset() ?: return false
        return release.sha256AssetFor(apk) != null
    }

    private fun downloader(context: Context): UpdateDownloader =
        UpdateDownloader(File(context.cacheDir, UpdateDownloader.DIR_NAME))

    suspend fun check(force: Boolean) {
        if (_state.value.phase == UpdatePhase.Downloading) return
        _state.update { it.copy(phase = UpdatePhase.Checking, error = null) }
        val result = repository.check(force)
        val ignored = repository.ignoredTag()
        val release = result.release
        val newer = release != null && VersionCompare.isNewer(release.version, currentVersion())
        val phase = when {
            release == null && result.error != null -> UpdatePhase.Failed
            release == null -> UpdatePhase.UpToDate
            newer && release.tagName != ignored -> UpdatePhase.Available
            else -> UpdatePhase.UpToDate
        }
        val lastCheck = if (result.skippedByInterval) MePreferenceStore.lastCheckEpochMs() else System.currentTimeMillis()
        _state.update {
            it.copy(
                phase = phase,
                release = release,
                ignoredTag = ignored,
                file = null,
                error = if (phase == UpdatePhase.Failed) result.error else null,
                notModified = result.notModified,
                fromCache = result.fromCache,
                skippedByInterval = result.skippedByInterval,
                lastCheckEpochMs = lastCheck,
                degraded = false,
            )
        }
    }

    /** 已有下载完成的包时直接进入待安装态，避免重复下载。 */
    fun adoptExisting(context: Context) {
        val current = _state.value
        val asset = current.release?.apkAsset() ?: return
        if (current.phase != UpdatePhase.Available) return
        val file = downloader(context).finalFile(asset.name)
        if (file.exists() && file.length() > 0L) {
            _state.update {
                it.copy(phase = UpdatePhase.ReadyToInstall, file = file, downloadedBytes = file.length(), totalBytes = file.length())
            }
        }
    }

    fun startDownload(context: Context, release: ReleaseInfo) {
        val asset = release.apkAsset() ?: return
        val existing = downloader(context).finalFile(asset.name)
        if (existing.exists() && existing.length() > 0L) {
            _state.update {
                it.copy(
                    phase = UpdatePhase.ReadyToInstall,
                    file = existing,
                    downloadedBytes = existing.length(),
                    totalBytes = existing.length(),
                    error = null,
                )
            }
            return
        }
        _state.update {
            it.copy(
                phase = UpdatePhase.Downloading,
                file = null,
                error = null,
                downloadedBytes = 0L,
                totalBytes = asset.sizeBytes,
                degraded = false,
            )
        }
        UpdateService.start(
            context = context,
            tag = release.tagName,
            name = asset.name,
            url = asset.downloadUrl,
            shaUrl = release.sha256AssetFor(asset)?.downloadUrl,
        )
    }

    fun cancelDownload(context: Context) {
        UpdateService.cancel(context)
        _state.update { it.copy(phase = UpdatePhase.Idle, downloadedBytes = 0L, totalBytes = 0L, file = null) }
    }

    fun install(context: Context) {
        val file = _state.value.file ?: return
        runCatching { UpdateInstaller.install(context, file) }
    }

    /** 删除已下载的安装包，回到「可下载」状态。 */
    fun removeDownloaded(context: Context) {
        val asset = _state.value.release?.apkAsset() ?: return
        downloader(context).finalFile(asset.name).delete()
        _state.update {
            it.copy(phase = UpdatePhase.Available, file = null, downloadedBytes = 0L, totalBytes = 0L)
        }
    }

    suspend fun ignoreCurrent() {
        val tag = _state.value.release?.tagName ?: return
        repository.ignore(tag)
        _state.update { it.copy(phase = UpdatePhase.UpToDate, ignoredTag = tag, file = null) }
    }

    suspend fun clearIgnored() {
        repository.clearIgnored()
        _state.update { it.copy(ignoredTag = null) }
        check(force = true)
    }
}
