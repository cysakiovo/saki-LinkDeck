// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class HttpTextResponse(val code: Int, val body: String, val etag: String?)

/** 可替换的文本抓取接口：真实实现走 HttpURLConnection，单测里换成假数据。 */
interface TextFetcher {
    fun get(url: String, etag: String? = null): HttpTextResponse
}

/**
 * 匿名 HTTP 抓取：不带任何 token / Cookie / 账号信息，只发 Accept 与 User-Agent。
 */
object UrlConnectionTextFetcher : TextFetcher {
    const val USER_AGENT = "saki-LinkDeck"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000

    override fun get(url: String, etag: String?): HttpTextResponse {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
            if (!etag.isNullOrBlank()) setRequestProperty("If-None-Match", etag)
        }
        try {
            val code = connection.responseCode
            val responseEtag = connection.getHeaderField("ETag")
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) return HttpTextResponse(code, "", responseEtag)
            if (code !in 200..299) throw IOException("HTTP " + code)
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return HttpTextResponse(code, body, responseEtag)
        } finally {
            connection.disconnect()
        }
    }
}
