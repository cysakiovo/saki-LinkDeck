// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘结果分类（ADR-003 §2.5）
package com.saki.linkdeck.feature.files.provider.result

/**
 * Provider 结果分类。引擎与 UI 只依据分类行动，不解析 [Failure.message] 文本。
 * [Failure.retryable] 为 true 仅用于网络抖动与限流；鉴权失效、链接失效、提取码错误一律 false。
 */
sealed interface ProviderResult<out T> {
    data class Success<T>(val value: T) : ProviderResult<T>

    data object NeedsPasscode : ProviderResult<Nothing>

    data object NeedsLogin : ProviderResult<Nothing>

    data class NeedsCaptcha(val imageUrl: String) : ProviderResult<Nothing>

    data class RateLimited(val retryAfterMillis: Long?) : ProviderResult<Nothing>

    data object Expired : ProviderResult<Nothing>

    data class Unsupported(val reason: String) : ProviderResult<Nothing>

    data class Failure(val code: String, val message: String, val retryable: Boolean) : ProviderResult<Nothing>
}

/** 结果分类的便捷读取。 */
inline fun <T> ProviderResult<T>.getOrNull(): T? = (this as? ProviderResult.Success)?.value

fun ProviderResult<*>.isRetryable(): Boolean = when (this) {
    is ProviderResult.RateLimited -> true
    is ProviderResult.Failure -> retryable
    else -> false
}
