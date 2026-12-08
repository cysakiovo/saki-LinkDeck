// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘 HTTP 状态码映射
package com.saki.linkdeck.feature.files.provider.result

/** 把 HTTP 状态码映射成结果分类（ADR-003 §2.5、pandl-behavior §3.6）。 */
object ProviderErrorMapper {

    fun fromHttpStatus(status: Int, retryAfterMillis: Long? = null): ProviderResult<Nothing> = when {
        status == 401 || status == 403 -> ProviderResult.Failure(
            code = "HTTP_AUTH_$status",
            message = "服务器拒绝访问（$status）",
            retryable = false,
        )
        status == 404 -> ProviderResult.Failure("HTTP_NOT_FOUND", "资源不存在（404）", false)
        status == 410 -> ProviderResult.Expired
        status == 429 || status == 503 || status == 509 -> ProviderResult.RateLimited(retryAfterMillis)
        status in 500..599 -> ProviderResult.Failure("HTTP_SERVER_$status", "服务器错误（$status）", true)
        status in 400..499 -> ProviderResult.Failure("HTTP_CLIENT_$status", "请求被拒绝（$status）", false)
        else -> ProviderResult.Failure("HTTP_$status", "意外状态码（$status）", false)
    }

    /** 解析 Retry-After（秒数或 HTTP 日期的秒数近似）。 */
    fun parseRetryAfterMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val seconds = raw.trim().toLongOrNull()
        if (seconds != null && seconds >= 0) return seconds * 1000L
        return null
    }
}
