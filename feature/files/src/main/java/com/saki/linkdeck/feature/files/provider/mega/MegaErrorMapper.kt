// Modified by saki-LinkDeck, 2026-12-08: M3 Mega 错误码映射（ADR-003 §2.5）
package com.saki.linkdeck.feature.files.provider.mega

import com.saki.linkdeck.feature.files.provider.result.ProviderResult

/** Mega API 负数错误码 → 结果分类。映射表集中在此处，便于核对。 */
object MegaErrorMapper {

    private val RETRYABLE = setOf(-1, -3, -4, -6, -18, -24)

    fun isRetryable(code: Int): Boolean = code in RETRYABLE

    fun toResult(code: Int): ProviderResult<Nothing> = when (code) {
        -2 -> ProviderResult.Failure("MEGA_EARGS", "请求参数无效", false)
        -8 -> ProviderResult.Expired
        -9 -> ProviderResult.Failure("MEGA_ENOENT", "链接失效或文件已删除", false)
        -10 -> ProviderResult.NeedsLogin
        -11 -> ProviderResult.Failure("MEGA_EEXIST", "目标已存在", false)
        -14 -> ProviderResult.Failure("MEGA_EKEY", "链接密钥无效", false)
        -15 -> ProviderResult.NeedsLogin
        -16 -> ProviderResult.Failure("MEGA_EBLOCKED", "链接已被封禁", false)
        -17 -> ProviderResult.RateLimited(null)
        in RETRYABLE -> ProviderResult.Failure("MEGA_RETRY_" + code, "Mega 服务繁忙（" + code + "）", true)
        else -> ProviderResult.Failure("MEGA_ERR_" + code, "Mega 返回错误 " + code, false)
    }
}
