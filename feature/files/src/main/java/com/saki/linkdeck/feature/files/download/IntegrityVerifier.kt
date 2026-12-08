// Modified by saki-LinkDeck, 2026-12-08: M3 完整性校验（ADR-003 §3.4）
package com.saki.linkdeck.feature.files.download

import com.saki.linkdeck.feature.files.provider.mega.MegaCrypto
import com.saki.linkdeck.feature.files.provider.model.ChecksumExpectation
import com.saki.linkdeck.feature.files.provider.model.ChecksumKind
import com.saki.linkdeck.feature.files.provider.model.DecryptKind
import com.saki.linkdeck.feature.files.provider.model.DecryptSpec
import java.io.File
import java.security.MessageDigest

/**
 * 全部分片完成后、rename 之前的顺序复扫校验。
 * Mega MAC 失败必须视为数据错误：删除 .part、不落正式名、不自动重试。
 */
object IntegrityVerifier {

    sealed interface VerifyResult {
        object Skipped : VerifyResult
        data class Ok(val kind: ChecksumKind) : VerifyResult
        data class Mismatch(val kind: ChecksumKind, val expected: String, val actual: String) : VerifyResult
    }

    fun verify(part: File, expectation: ChecksumExpectation?, decrypt: DecryptSpec?): VerifyResult {
        val exp = expectation ?: return VerifyResult.Skipped
        val value = exp.value
        if (exp.kind == ChecksumKind.NONE || value.isNullOrBlank()) return VerifyResult.Skipped
        return when (exp.kind) {
            ChecksumKind.SHA256 -> compare(exp.kind, value, digest(part, "SHA-256"))
            ChecksumKind.MD5 -> compare(exp.kind, value, digest(part, "MD5"))
            ChecksumKind.MEGA_MAC -> megaMac(part, exp, decrypt)
            else -> VerifyResult.Skipped
        }
    }

    private fun compare(kind: ChecksumKind, expected: String, actual: String): VerifyResult =
        if (expected.trim().lowercase() == actual.trim().lowercase()) {
            VerifyResult.Ok(kind)
        } else {
            VerifyResult.Mismatch(kind, expected.trim(), actual)
        }

    private fun digest(part: File, algorithm: String): String {
        val md = MessageDigest.getInstance(algorithm)
        val buffer = ByteArray(BUFFER)
        part.inputStream().use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (n == 0) continue
                md.update(buffer, 0, n)
            }
        }
        return md.digest().joinToString("") { b -> "%02x".format(b) }
    }

    /** .part 存的是明文：按 CTR 重新加密得到密文，再做 AES-CBC-MAC 折叠比对。 */
    private fun megaMac(part: File, exp: ChecksumExpectation, decrypt: DecryptSpec?): VerifyResult {
        if (decrypt == null || decrypt.kind != DecryptKind.MEGA_AES_CTR) return VerifyResult.Skipped
        val keyB64 = decrypt.keyBase64 ?: return VerifyResult.Skipped
        val nonceB64 = decrypt.nonceBase64 ?: return VerifyResult.Skipped
        val expectedRaw = exp.value ?: return VerifyResult.Skipped
        val expected = MegaCrypto.base64UrlDecode(expectedRaw)
        if (exp.conditional && expected.all { it == 0.toByte() }) return VerifyResult.Skipped
        val aesKey = MegaCrypto.base64UrlDecode(keyB64)
        val nonce = MegaCrypto.base64UrlDecode(nonceB64)
        val cipher = MegaCrypto.CtrCipher(aesKey, nonce, 0L)
        val mac = MegaCrypto.MacAccumulator(aesKey)
        val buffer = ByteArray(BUFFER)
        part.inputStream().use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (n == 0) continue
                cipher.processInPlace(buffer, 0, n)
                mac.update(buffer, 0, n)
            }
        }
        val actual = mac.finish()
        return if (actual.contentEquals(expected)) {
            VerifyResult.Ok(ChecksumKind.MEGA_MAC)
        } else {
            VerifyResult.Mismatch(
                ChecksumKind.MEGA_MAC,
                MegaCrypto.base64UrlEncode(expected),
                MegaCrypto.base64UrlEncode(actual),
            )
        }
    }

    private const val BUFFER = 64 * 1024
}
