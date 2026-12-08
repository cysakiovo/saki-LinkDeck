// Modified by saki-LinkDeck, 2026-12-08: M3 自建 OkHttpClient（不依赖 :core:network）
package com.saki.linkdeck.feature.files.provider.net

import android.util.Log
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.util.concurrent.TimeUnit

/** :feature:files 自带的 HTTP 客户端：UA、Range 友好超时、重试与日志脱敏。 */
object ProviderHttp {

    const val USER_AGENT = "saki-LinkDeck/1.0.0 (Android; file-downloader)"
    const val TAG = "LinkDeckFiles"

    fun create(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor(UserAgentInterceptor())
        .addInterceptor(RedactingLogInterceptor())
        .build()

    /** 日志脱敏：只保留 scheme、主机与路径，绝不输出 query、fragment、header。 */
    fun redact(url: String): String {
        val schemeIdx = url.indexOf("://")
        val scheme = if (schemeIdx >= 0) url.substring(0, schemeIdx) else "https"
        val rest = if (schemeIdx >= 0) url.substring(schemeIdx + 3) else url
        val hostEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
        val host = if (hostEnd >= 0) rest.substring(0, hostEnd) else rest
        val tail = if (hostEnd >= 0) rest.substring(hostEnd) else ""
        val path = tail.substringBefore('?').substringBefore('#')
        return "$scheme://$host$path"
    }
}

private class UserAgentInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("User-Agent", ProviderHttp.USER_AGENT)
            .build()
        return chain.proceed(request)
    }
}

private class RedactingLogInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        try {
            Log.d(ProviderHttp.TAG, request.method + " " + ProviderHttp.redact(request.url.toString()))
        } catch (e: Throwable) {
            // 日志不可用时静默跳过，绝不影响下载。
        }
        return chain.proceed(request)
    }
}
