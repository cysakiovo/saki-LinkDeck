// Modified by saki-LinkDeck, 2026-12-08: 新增直播模块自建 HTTP 客户端
package com.saki.linkdeck.feature.live.net

import com.saki.linkdeck.feature.live.json.Json
import com.saki.linkdeck.feature.live.json.JsonValue
import com.saki.linkdeck.feature.live.platform.LiveException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 直播模块自建的 HTTP 出口。
 *
 * 不依赖 :core:network（m2-video 正在改动它）；只使用 libs.versions.toml 里已有的 okhttp 别名。
 * 不注册任何日志拦截器，避免令牌 / Cookie / 签名串进入日志。
 */
object LiveHttp {

    const val USER_AGENT_WEB: String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    const val USER_AGENT_WECHAT: String =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 16_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.40"

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
        for ((name, value) in headers) builder.header(name, value)
        try {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) throw LiveException.Http(response.code)
                response.body.string()
            }
        } catch (e: IOException) {
            throw LiveException.Network(e)
        }
    }

    suspend fun getJsonObject(url: String, headers: Map<String, String> = emptyMap()): JsonValue.Obj {
        val text = getText(url, headers)
        return try {
            Json.parseObject(text)
        } catch (e: LiveException) {
            throw e
        } catch (e: Exception) {
            throw LiveException.Parse(e.message ?: "响应不是合法 JSON")
        }
    }
}
