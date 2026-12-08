// Modified by saki-LinkDeck, 2026-12-08: M3 下载引擎（ADR-003 §3.1–3.7）
package com.saki.linkdeck.feature.files.download

import com.saki.linkdeck.feature.files.data.DownloadTask
import com.saki.linkdeck.feature.files.data.TaskState
import com.saki.linkdeck.feature.files.data.TaskStore
import com.saki.linkdeck.feature.files.data.fs.FileSystemGateway
import com.saki.linkdeck.feature.files.provider.ProviderRegistry
import com.saki.linkdeck.feature.files.provider.mega.MegaCrypto
import com.saki.linkdeck.feature.files.provider.model.DecryptKind
import com.saki.linkdeck.feature.files.provider.model.DecryptSpec
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.DownloadTicket
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * 下载引擎：票据解析 → 分片规划 → 并发抓取（写入前接解密）→ 复扫校验 → MediaStore 落盘。
 * 不依赖 WorkManager 与 UI；调度、通知与前台服务在 work 包。
 */
class DownloadEngine(
    private val registry: ProviderRegistry,
    private val store: TaskStore,
    private val gateway: FileSystemGateway,
    private val http: OkHttpClient,
    private val connectionsSetting: Int = DEFAULT_CONNECTIONS,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    suspend fun run(
        taskId: String,
        control: DownloadControl,
        listener: DownloadListener = DownloadListener(),
    ): TaskState = coroutineScope {
        val initial = store.load(taskId)
        if (initial == null) {
            listener.onStateChanged(taskId, TaskState.FAILED)
            return@coroutineScope TaskState.FAILED
        }
        if (initial.isFinished) return@coroutineScope initial.state
        val provider = registry.byId(initial.providerId)
        if (provider == null) {
            return@coroutineScope persist(initial, TaskState.FAILED, "NO_PROVIDER", null, listener)
        }

        var task = initial.copy(
            state = TaskState.RUNNING,
            errorCode = null,
            errorMessage = null,
            updatedAt = clock(),
        )
        store.save(task)
        listener.onStateChanged(taskId, TaskState.RUNNING)

        val detected = DetectedLink(
            providerId = provider.id,
            rawText = task.link,
            normalizedUrl = task.link,
            passcode = task.passcode,
            decryptionKey = provider.extractKey(task.link),
            sourceOffset = 0,
        )
        val share = when (val parsed = provider.parseShare(detected)) {
            is ProviderResult.Success -> parsed.value
            else -> return@coroutineScope persistResult(task, parsed, listener)
        }
        val node = RemoteNode(
            id = task.nodeId,
            name = task.nodeName,
            isDir = false,
            size = task.nodeSize,
            mtime = 0L,
            path = task.nodeName,
            providerMeta = task.nodeMeta,
        )
        val firstTicket = when (val resolved = provider.resolveDownload(share, node)) {
            is ProviderResult.Success -> resolved.value
            else -> return@coroutineScope persistResult(task, resolved, listener)
        }
        val holder = TicketHolder(firstTicket) { provider.resolveDownload(share, node) }

        val total = if (firstTicket.size > 0L) firstTicket.size else task.totalSize
        val supportsRange = firstTicket.supportsRange && total > 0L
        var wanted = minOf(
            provider.capabilities.maxConnections,
            firstTicket.maxConnections,
            connectionsSetting,
            DownloadPlanner.HARD_MAX_CONNECTIONS,
        )
        if (total in 1L until DownloadPlanner.MIN_SEGMENT) wanted = 1
        val partFile = if (task.partPath.isNotBlank()) File(task.partPath) else gateway.partFile(task.nodeName)
        val reusable = if (partFile.isFile) task.segments else emptyList()
        val segments = DownloadPlanner.plan(total, supportsRange, wanted, reusable)
        if (!gateway.ensureSpace(total)) {
            return@coroutineScope persist(task, TaskState.FAILED, "NO_SPACE", null, listener)
        }
        val expectation = firstTicket.checksumExpectation
        task = task.copy(
            totalSize = total,
            supportsRange = supportsRange,
            segments = segments,
            partPath = partFile.absolutePath,
            checksumKind = expectation?.kind?.name,
            checksumValue = expectation?.value,
            checksumConditional = expectation?.conditional ?: true,
            updatedAt = clock(),
        )
        store.save(task)

        val tracker = ProgressTracker(segments)
        val raf = gateway.openPart(partFile, total)
        val fetcher = SegmentFetcher(http)
        val retry = RetryController()
        val factory = transformerFactory(firstTicket.decryptSpec)
        val outcome: TaskState
        try {
            val ticker = launch {
                var lastBytes = tracker.totalDownloaded()
                var lastAt = clock()
                while (isActive) {
                    delay(PROGRESS_INTERVAL_MS)
                    val now = clock()
                    val bytes = tracker.totalDownloaded()
                    val speed = if (now > lastAt) ((bytes - lastBytes) * 1000L) / (now - lastAt) else 0L
                    lastBytes = bytes
                    lastAt = now
                    store.save(task.copy(segments = tracker.snapshotAll(), updatedAt = now))
                    listener.onProgress(taskId, bytes, total, speed)
                }
            }
            try {
                try {
                    downloadAll(tracker, raf, fetcher, holder, factory, control, retry, total)
                } catch (e: RangeIgnoredException) {
                    tracker.resetToSingle(total)
                    downloadAll(tracker, raf, fetcher, holder, factory, control, retry, total)
                }
            } catch (e: Exception) {
                ticker.cancel()
                if (e is CancellationException) throw e
                return@coroutineScope handleFailure(task, tracker, e, control, listener)
            }
            ticker.cancel()
            outcome = finalize(task, tracker, partFile, holder.ticket, control, listener)
        } finally {
            runCatching { raf.close() }
        }
        outcome
    }

    private suspend fun downloadAll(
        tracker: ProgressTracker,
        raf: RandomAccessFile,
        fetcher: SegmentFetcher,
        holder: TicketHolder,
        factory: ((Long) -> SegmentTransformer)?,
        control: DownloadControl,
        retry: RetryController,
        total: Long,
    ) = coroutineScope {
        val pending = ConcurrentLinkedQueue<Int>()
        for (i in 0 until tracker.size) {
            if (!tracker.isDone(i)) pending.add(i)
        }
        val workerCount = minOf(tracker.size, DownloadPlanner.HARD_MAX_CONNECTIONS).coerceAtLeast(1)
        val jobs = (0 until workerCount).map {
            launch(Dispatchers.IO) {
                while (true) {
                    if (control.paused || control.canceled) return@launch
                    val index = pending.poll() ?: return@launch
                    var attempt = 0
                    while (true) {
                        if (control.paused || control.canceled) break
                        val segment = tracker.snapshot(index)
                        if (segment.done) break
                        if (holder.expired(clock())) holder.refresh()
                        try {
                            val finished = fetcher.fetch(segment, holder.ticket, raf, factory, control) { n ->
                                tracker.addBytes(index, n.toLong())
                            }
                            if (finished == null) break
                            tracker.markDone(index)
                            break
                        } catch (e: TicketExpiredException) {
                            holder.refresh()
                        } catch (e: RateLimitedException) {
                            attempt++
                            if (!retry.shouldRetry(attempt)) throw e
                            delay(retry.delayForRateLimit(e.retryAfterMillis))
                        } catch (e: RetryableFetchException) {
                            attempt++
                            if (!retry.shouldRetry(attempt)) throw e
                            delay(retry.delayFor(attempt))
                        }
                    }
                }
            }
        }
        jobs.joinAll()
    }

    private suspend fun finalize(
        task: DownloadTask,
        tracker: ProgressTracker,
        partFile: File,
        ticket: DownloadTicket,
        control: DownloadControl,
        listener: DownloadListener,
    ): TaskState {
        val base = task.copy(segments = tracker.snapshotAll(), updatedAt = clock())
        if (control.canceled) return persist(base, TaskState.CANCELED, null, null, listener)
        if (control.paused) return persist(base, TaskState.PAUSED, null, null, listener)
        val verified = withContext(Dispatchers.IO) {
            IntegrityVerifier.verify(partFile, ticket.checksumExpectation, ticket.decryptSpec)
        }
        if (verified is IntegrityVerifier.VerifyResult.Mismatch) {
            gateway.deletePart(partFile.absolutePath)
            return persist(base, TaskState.FAILED, "CHECKSUM_MISMATCH", verified.kind.name, listener)
        }
        val desired = ticket.fileName ?: task.nodeName
        val published = try {
            withContext(Dispatchers.IO) { gateway.publish(partFile, desired) }
        } catch (e: Exception) {
            return persist(base, TaskState.FAILED, "PUBLISH_FAILED", e.javaClass.simpleName, listener)
        }
        gateway.deletePart(partFile.absolutePath)
        return persist(
            base.copy(finalUri = published.uri.toString(), finalName = published.displayName),
            TaskState.COMPLETED,
            null,
            null,
            listener,
        )
    }

    private suspend fun handleFailure(
        task: DownloadTask,
        tracker: ProgressTracker,
        error: Throwable,
        control: DownloadControl,
        listener: DownloadListener,
    ): TaskState {
        val base = task.copy(segments = tracker.snapshotAll(), updatedAt = clock())
        return when {
            control.canceled -> persist(base, TaskState.CANCELED, null, null, listener)
            control.paused -> persist(base, TaskState.PAUSED, null, null, listener)
            error is PermanentFetchException -> persist(base, TaskState.FAILED, error.code, error.message, listener)
            error is ProviderResultException -> persist(base, TaskState.FAILED, error.code, error.message, listener)
            error is RateLimitedException -> persist(base, TaskState.FAILED, "RATE_LIMITED", null, listener)
            error is TicketExpiredException -> persist(base, TaskState.FAILED, "TICKET_EXPIRED", null, listener)
            else -> persist(base, TaskState.FAILED, "DOWNLOAD_FAILED", error.javaClass.simpleName, listener)
        }
    }

    private suspend fun persist(
        task: DownloadTask,
        state: TaskState,
        code: String?,
        message: String?,
        listener: DownloadListener,
    ): TaskState {
        val updated = task.copy(
            state = state,
            errorCode = code,
            errorMessage = message,
            updatedAt = clock(),
        )
        store.save(updated)
        listener.onStateChanged(task.id, state)
        return state
    }

    private suspend fun persistResult(
        task: DownloadTask,
        result: ProviderResult<*>,
        listener: DownloadListener,
    ): TaskState {
        val described = describe(result)
        val state = if (result is ProviderResult.NeedsLogin) TaskState.PAUSED else TaskState.FAILED
        return persist(task, state, described.first, described.second, listener)
    }

    private fun describe(result: ProviderResult<*>): Pair<String, String?> = when (result) {
        is ProviderResult.NeedsPasscode -> "NEEDS_PASSCODE" to null
        is ProviderResult.NeedsLogin -> "NEEDS_LOGIN" to null
        is ProviderResult.NeedsCaptcha -> "NEEDS_CAPTCHA" to null
        is ProviderResult.RateLimited -> "RATE_LIMITED" to null
        is ProviderResult.Expired -> "EXPIRED" to null
        is ProviderResult.Unsupported -> "UNSUPPORTED" to result.reason
        is ProviderResult.Failure -> result.code to result.message
        is ProviderResult.Success -> "OK" to null
    }

    private fun transformerFactory(spec: DecryptSpec?): ((Long) -> SegmentTransformer)? {
        if (spec == null || spec.kind != DecryptKind.MEGA_AES_CTR) return null
        val keyB64 = spec.keyBase64 ?: return null
        val nonceB64 = spec.nonceBase64 ?: return null
        val key = MegaCrypto.base64UrlDecode(keyB64)
        val nonce = MegaCrypto.base64UrlDecode(nonceB64)
        if (key.size != 16 || nonce.size != 8) return null
        return { offset ->
            val cipher = MegaCrypto.CtrCipher(key, nonce, offset)
            SegmentTransformer { buf, len ->
                cipher.processInPlace(buf, 0, len)
                buf
            }
        }
    }

    private companion object {
        const val DEFAULT_CONNECTIONS = 4
        const val PROGRESS_INTERVAL_MS = 2_000L
    }
}

/** 票据持有者：过期或 401/403 时刷新，已落盘分片保留。 */
private class TicketHolder(
    initial: DownloadTicket,
    private val resolver: suspend () -> ProviderResult<DownloadTicket>,
) {

    @Volatile
    var ticket: DownloadTicket = initial
        private set

    private val mutex = Mutex()

    fun expired(now: Long): Boolean {
        val expiresAt = ticket.expiresAt ?: return false
        return now >= expiresAt - REFRESH_MARGIN_MS
    }

    suspend fun refresh() {
        mutex.withLock {
            val result = resolver()
            val refreshed = (result as? ProviderResult.Success<*>)?.value as? DownloadTicket
            if (refreshed != null) {
                ticket = refreshed
            } else {
                throw ProviderResultException(codeOf(result), "ticket refresh failed")
            }
        }
    }

    companion object {
        const val REFRESH_MARGIN_MS = 60_000L

        private fun codeOf(result: ProviderResult<*>): String = when (result) {
            is ProviderResult.Failure -> result.code
            is ProviderResult.Expired -> "EXPIRED"
            is ProviderResult.RateLimited -> "RATE_LIMITED"
            is ProviderResult.NeedsLogin -> "NEEDS_LOGIN"
            else -> "TICKET_REFRESH_FAILED"
        }
    }
}
