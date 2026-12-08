// Modified by saki-LinkDeck, 2026-12-08: M3 Mega 匿名 API 客户端（ADR-003 §5.3）
package com.saki.linkdeck.feature.files.provider.mega

import com.saki.linkdeck.feature.files.provider.result.ProviderErrorMapper
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import com.saki.linkdeck.feature.files.provider.result.isRetryable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/** Mega 响应：正常对象、负数错误码，或传输层失败。 */
sealed class MegaResponse {
    data class Ok(val body: JsonObject) : MegaResponse()
    data class Error(val code: Int) : MegaResponse()
    data class Transport(val result: ProviderResult<Nothing>) : MegaResponse()
}

/**
 * 匿名接口：POST https://g.api.mega.co.nz/cs?id={递增序号}，文件夹请求再加 &n={folderID}，
 * 请求体是单元素 JSON 数组，响应是同序数组。域名、动作名、字段名集中在此处。
 */
class MegaApiClient(private val httpFactory: () -> OkHttpClient) {

    constructor(http: OkHttpClient) : this({ http })

    private val http: OkHttpClient by lazy { httpFactory() }

    private val seq = AtomicInteger(0)
    private val jsonMedia by lazy { "application/json".toMediaType() }

    suspend fun request(folderHandle: String?, body: String, maxAttempts: Int = 3): MegaResponse {
        var attempt = 0
        while (true) {
            attempt++
            val response = requestOnce(folderHandle, body)
            val retryable = when (response) {
                is MegaResponse.Error -> MegaErrorMapper.isRetryable(response.code)
                is MegaResponse.Transport -> response.result.isRetryable()
                is MegaResponse.Ok -> false
            }
            if (!retryable || attempt >= maxAttempts) return response
            delay(backoffMillis(attempt))
        }
    }

    private suspend fun requestOnce(folderHandle: String?, body: String): MegaResponse =
        withContext(Dispatchers.IO) {
            val id = seq.incrementAndGet()
            val url = buildString {
                append(API_BASE)
                append("?id=")
                append(id)
                if (!folderHandle.isNullOrEmpty()) {
                    append("&n=")
                    append(folderHandle)
                }
            }
            val request = Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .post(body.toRequestBody(jsonMedia))
                .build()
            try {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext MegaResponse.Transport(
                            ProviderErrorMapper.fromHttpStatus(
                                response.code,
                                ProviderErrorMapper.parseRetryAfterMillis(response.header("Retry-After")),
                            ),
                        )
                    }
                    val text = response.body?.string().orEmpty()
                    val array = try {
                        Json.parseToJsonElement(text) as? JsonArray
                    } catch (e: Exception) {
                        null
                    } ?: return@withContext MegaResponse.Transport(
                        ProviderResult.Failure("MEGA_BAD_RESPONSE", "Mega 响应不是 JSON 数组", true),
                    )
                    val first = array.firstOrNull() ?: return@withContext MegaResponse.Transport(
                        ProviderResult.Failure("MEGA_EMPTY_RESPONSE", "Mega 响应为空", true),
                    )
                    val code = try {
                        first.jsonPrimitive.intOrNull
                    } catch (e: Exception) {
                        null
                    }
                    if (code != null) return@withContext MegaResponse.Error(code)
                    val obj = first as? JsonObject ?: return@withContext MegaResponse.Transport(
                        ProviderResult.Failure("MEGA_BAD_ELEMENT", "Mega 响应元素不是对象", true),
                    )
                    MegaResponse.Ok(obj)
                }
            } catch (e: IOException) {
                MegaResponse.Transport(ProviderResult.Failure("MEGA_NETWORK", "网络错误", true))
            }
        }

    private fun backoffMillis(attempt: Int): Long {
        val base = minOf(8000L, 500L * (1L shl (attempt - 1)))
        return base + Random.nextLong(0, 300)
    }

    companion object {
        const val API_BASE = "https://g.api.mega.co.nz/cs"
    }
}
