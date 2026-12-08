// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘 Slice 1 真实实现（替换占位）
package com.saki.linkdeck.feature.files

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.saki.linkdeck.feature.files.data.DownloadTask
import com.saki.linkdeck.feature.files.data.FilesRepository
import com.saki.linkdeck.feature.files.data.TaskState
import com.saki.linkdeck.feature.files.provider.ProviderRegistry
import com.saki.linkdeck.feature.files.provider.detect.LinkDetector
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.NodePage
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.model.ShareRef
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import com.saki.linkdeck.feature.files.work.DownloadWorkScheduler
import com.saki.linkdeck.feature.files.work.TaskActions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/** 一个 Provider 分组下的识别结果。 */
data class DetectedGroup(
    val providerId: String,
    val providerName: String,
    val implemented: Boolean,
    val requiresLogin: Boolean,
    val links: List<DetectedLink>,
)

/** 文件树面包屑；nodeId 为 null 表示分享根。 */
data class PathCrumb(val nodeId: String?, val name: String)

/** 当前打开的文件树。 */
data class TreeUiState(
    val link: DetectedLink,
    val share: ShareRef,
    val providerName: String,
    val path: List<PathCrumb>,
    val nodes: List<RemoteNode>,
    val nextCursor: String?,
    val loading: Boolean,
)

data class FilesUiState(
    val pasteText: String = "",
    val detectedGroups: List<DetectedGroup> = emptyList(),
    val resolving: Boolean = false,
    val errorCode: String? = null,
    val errorDetail: String? = null,
    val tree: TreeUiState? = null,
    val tasks: List<DownloadTask> = emptyList(),
)

/**
 * 文件/网盘页 ViewModel。
 * 粘贴识别 → 解析分享 → 浏览文件树 → 建任务并交给 WorkManager；任务状态由 TaskStore 轮询刷新。
 */
class FilesViewModel(private val appContext: Context) : ViewModel() {

    private val registry: ProviderRegistry = ProviderRegistry.default()
    private val store = FilesRepository.store(appContext)

    private val _uiState = MutableStateFlow(FilesUiState())
    val uiState: StateFlow<FilesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                refreshTasks()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun refreshTasks() {
        val tasks = runCatching { store.loadAll() }.getOrDefault(emptyList())
        _uiState.update { current ->
            current.copy(tasks = tasks.sortedByDescending { task -> task.createdAt })
        }
    }

    fun onPasteChange(text: String) {
        _uiState.update { it.copy(pasteText = text) }
    }

    /** 按 ADR N6：整段文案识别出多个链接，逐个展示。 */
    fun detect() {
        val links = LinkDetector.detect(_uiState.value.pasteText, registry)
        val groups = links
            .groupBy { link -> link.providerId.value }
            .map { (providerId, groupLinks) ->
                val provider = registry.byId(providerId)
                DetectedGroup(
                    providerId = providerId,
                    providerName = provider?.displayName ?: providerId,
                    implemented = provider?.capabilities?.implemented ?: false,
                    requiresLogin = provider?.capabilities?.requiresLogin ?: true,
                    links = groupLinks,
                )
            }
        _uiState.update { it.copy(detectedGroups = groups, errorCode = null, errorDetail = null) }
    }

    fun clearPaste() {
        _uiState.update {
            it.copy(pasteText = "", detectedGroups = emptyList(), errorCode = null, errorDetail = null)
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorCode = null, errorDetail = null) }
    }

    fun resolve(link: DetectedLink) {
        val provider = registry.byId(link.providerId)
        if (provider == null) {
            fail(ERR_NO_PROVIDER, null)
            return
        }
        if (!provider.capabilities.implemented) {
            fail(ERR_UNSUPPORTED, provider.displayName)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(resolving = true, errorCode = null, errorDetail = null) }
            val parsed = provider.parseShare(link)
            val share = (parsed as? ProviderResult.Success<*>)?.value as? ShareRef
            if (share == null) {
                failFrom(parsed)
                _uiState.update { it.copy(resolving = false) }
                return@launch
            }
            val page = provider.listDir(share, null, null)
            val nodePage = (page as? ProviderResult.Success<*>)?.value as? NodePage
            if (nodePage == null) {
                failFrom(page)
                _uiState.update { it.copy(resolving = false) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    resolving = false,
                    tree = TreeUiState(
                        link = link,
                        share = share,
                        providerName = provider.displayName,
                        path = listOf(PathCrumb(null, share.displayName)),
                        nodes = nodePage.items,
                        nextCursor = nodePage.nextCursor,
                        loading = false,
                    ),
                )
            }
        }
    }

    fun openDir(node: RemoteNode) {
        val tree = _uiState.value.tree ?: return
        if (!node.isDir) return
        val provider = registry.byId(tree.share.providerId) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(tree = tree.copy(loading = true)) }
            val page = provider.listDir(tree.share, node.id, null)
            val nodePage = (page as? ProviderResult.Success<*>)?.value as? NodePage
            if (nodePage == null) {
                failFrom(page)
                _uiState.update { it.copy(tree = tree.copy(loading = false)) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    tree = tree.copy(
                        path = tree.path + PathCrumb(node.id, node.name),
                        nodes = nodePage.items,
                        nextCursor = nodePage.nextCursor,
                        loading = false,
                    ),
                )
            }
        }
    }

    fun up() {
        val tree = _uiState.value.tree ?: return
        if (tree.path.size <= 1) return
        val parent = tree.path[tree.path.size - 2]
        val provider = registry.byId(tree.share.providerId) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(tree = tree.copy(loading = true)) }
            val page = provider.listDir(tree.share, parent.nodeId, null)
            val nodePage = (page as? ProviderResult.Success<*>)?.value as? NodePage
            if (nodePage == null) {
                failFrom(page)
                _uiState.update { it.copy(tree = tree.copy(loading = false)) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    tree = tree.copy(
                        path = tree.path.dropLast(1),
                        nodes = nodePage.items,
                        nextCursor = nodePage.nextCursor,
                        loading = false,
                    ),
                )
            }
        }
    }

    fun loadMore() {
        val tree = _uiState.value.tree ?: return
        val cursor = tree.nextCursor ?: return
        val provider = registry.byId(tree.share.providerId) ?: return
        val parentId = tree.path.lastOrNull()?.nodeId
        viewModelScope.launch {
            _uiState.update { it.copy(tree = tree.copy(loading = true)) }
            val page = provider.listDir(tree.share, parentId, cursor)
            val nodePage = (page as? ProviderResult.Success<*>)?.value as? NodePage
            if (nodePage == null) {
                failFrom(page)
                _uiState.update { it.copy(tree = tree.copy(loading = false)) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    tree = tree.copy(
                        nodes = tree.nodes + nodePage.items,
                        nextCursor = nodePage.nextCursor,
                        loading = false,
                    ),
                )
            }
        }
    }

    fun closeTree() {
        _uiState.update { it.copy(tree = null) }
    }

    /** 建任务并入队；nodeMeta 必须带上，文件夹内节点的密钥靠它重建。 */
    fun download(node: RemoteNode) {
        val tree = _uiState.value.tree ?: return
        if (node.isDir) return
        val now = System.currentTimeMillis()
        val task = DownloadTask(
            id = UUID.randomUUID().toString(),
            providerId = tree.share.providerId.value,
            providerName = tree.providerName,
            link = tree.link.normalizedUrl,
            passcode = tree.link.passcode,
            nodeId = node.id,
            nodeName = node.name,
            nodeSize = node.size,
            nodeMeta = node.providerMeta,
            state = TaskState.QUEUED,
            partPath = "",
            totalSize = node.size,
            supportsRange = true,
            segments = emptyList(),
            createdAt = now,
            updatedAt = now,
        )
        viewModelScope.launch {
            store.save(task)
            DownloadWorkScheduler.enqueue(appContext, task.id)
            refreshTasks()
        }
    }

    fun pause(taskId: String) = launchAction { TaskActions.pause(appContext, taskId) }

    fun resume(taskId: String) = launchAction { TaskActions.resume(appContext, taskId) }

    fun cancel(taskId: String) = launchAction { TaskActions.cancel(appContext, taskId) }

    fun retry(taskId: String) = launchAction { TaskActions.retry(appContext, taskId) }

    fun delete(taskId: String) = launchAction { TaskActions.delete(appContext, taskId) }

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }
            refreshTasks()
        }
    }

    private fun fail(code: String, detail: String?) {
        _uiState.update { it.copy(errorCode = code, errorDetail = detail) }
    }

    private fun failFrom(result: ProviderResult<*>) {
        when (result) {
            is ProviderResult.NeedsPasscode -> fail(ERR_PASSCODE, null)
            is ProviderResult.NeedsLogin -> fail(ERR_LOGIN, null)
            is ProviderResult.NeedsCaptcha -> fail(ERR_CAPTCHA, null)
            is ProviderResult.RateLimited -> fail(ERR_RATE_LIMITED, null)
            is ProviderResult.Expired -> fail(ERR_EXPIRED, null)
            is ProviderResult.Unsupported -> fail(ERR_UNSUPPORTED, result.reason)
            is ProviderResult.Failure ->
                fail(if (result.retryable) ERR_NETWORK else ERR_FAILURE, result.code)
            else -> fail(ERR_FAILURE, null)
        }
    }

    companion object {
        const val ERR_PASSCODE = "PASSCODE"
        const val ERR_LOGIN = "LOGIN"
        const val ERR_CAPTCHA = "CAPTCHA"
        const val ERR_RATE_LIMITED = "RATE_LIMITED"
        const val ERR_EXPIRED = "EXPIRED"
        const val ERR_UNSUPPORTED = "UNSUPPORTED"
        const val ERR_FAILURE = "FAILURE"
        const val ERR_NETWORK = "NETWORK"
        const val ERR_NO_PROVIDER = "NO_PROVIDER"

        private const val POLL_INTERVAL_MS = 1_500L

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer { FilesViewModel(context.applicationContext) }
        }
    }
}
