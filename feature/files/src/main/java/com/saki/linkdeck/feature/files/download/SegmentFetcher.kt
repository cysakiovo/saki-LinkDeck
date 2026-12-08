// Modified by saki-LinkDeck, 2026-12-08: M3 单片抓取（ADR-003 §3.2、§3.8）
package com.saki.linkdeck.feature.files.download

import com.saki.linkdeck.feature.files.data.SegmentState
import com.saki.linkdeck.feature.files.provider.model.DownloadTicket
import com.saki.linkdeck.feature.files.provider.result.ProviderErrorMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.RandomAccessFile

/** 写入前的按偏移变换（Mega 为 AES-CTR 解密）；与分片正交，任意分片可独立解密。 */
fun interface SegmentTransformer {
    fun transform(buf: ByteArray, len: Int): ByteArray
}

/**
 * 单片抓取：只做一次尝试，重试、票据刷新与降级由引擎决定。
 * 返回 null 表示被暂停或取消打断；已写入的字节通过 [onBytes] 累计，引擎据此保留进度。
 */
class SegmentFetcher(private val http: OkHttpClient) {

    suspend fun fetch(
        segment: SegmentState,
        ticket: DownloadTicket,
        raf: RandomAccessFile,
        transformerFactory: ((Long) -> SegmentTransformer)?,
        control: DownloadControl,
        onBytes: (Int) -> Unit,
    ): SegmentState? = withContext(Dispatchers.IO) {
        val startOffset = segment.nextOffset
        val ranged = ticket.supportsRange && !segment.openEnded
        val builder = Request.Builder().url(ticket.url)
        for ((name, value) in ticket.headers) {
            builder.header(name, value)
        }
        if (ranged) {
            builder.header("Range", "bytes=" + startOffset + "-" + segment.end)
        }
        val response = http.newCall(builder.build()).execute()
        response.use { resp ->
            val code = resp.code
            if (code == 401 || code == 403 || code == 410) throw TicketExpiredException("HTTP " + code)
            if (code == 429 || code == 503 || code == 509) {
                throw RateLimitedException(ProviderErrorMapper.parseRetryAfterMillis(resp.header("Retry-After")))
            }
            if (code >= 500) throw RetryableFetchException("HTTP " + code)
            if (ranged && code == 200 && startOffset > 0L) throw RangeIgnoredException()
            if (!resp.isSuccessful) throw PermanentFetchException("HTTP_" + code, "HTTP " + code)
            val body = resp.body ?: throw RetryableFetchException("empty body")
            val source = body.byteStream()
            val transformer = transformerFactory?.invoke(startOffset)
            val buffer = ByteArray(BUFFER)
            val stall = StallDetector()
            var offset = startOffset
            var downloaded = segment.downloaded
            while (true) {
                if (control.paused || control.canceled) {
                    return@withContext segment.copy(downloaded = downloaded)
                }
                val n = try {
                    source.read(buffer)
                } catch (e: IOException) {
                    throw RetryableFetchException("read failed: " + e.javaClass.simpleName)
                }
                if (n < 0) break
                if (n == 0) continue
                stall.onBytes()
                val out = if (transformer != null) transformer.transform(buffer, n) else buffer
                synchronized(raf) {
                    raf.seek(offset)
                    raf.write(out, 0, n)
                }
                offset += n
                downloaded += n
                onBytes(n)
                stall.check()
            }
            if (!segment.openEnded && offset - 1L < segment.end) {
                throw RetryableFetchException("premature EOF")
            }
            if (control.paused || control.canceled) {
                null
            } else {
                segment.copy(downloaded = downloaded)
            }
        }
    }

    private companion object {
        const val BUFFER = 64 * 1024
    }
}
