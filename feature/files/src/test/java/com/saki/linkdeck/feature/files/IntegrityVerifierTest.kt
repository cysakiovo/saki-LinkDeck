// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（自生成向量，不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.download.IntegrityVerifier
import com.saki.linkdeck.feature.files.download.IntegrityVerifier.VerifyResult
import com.saki.linkdeck.feature.files.provider.model.ChecksumExpectation
import com.saki.linkdeck.feature.files.provider.model.ChecksumKind
import com.saki.linkdeck.feature.files.provider.model.DecryptKind
import com.saki.linkdeck.feature.files.provider.model.DecryptSpec
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrityVerifierTest {
    private val vector = TestFixtures.obj("fixtures/mega/crypto-vector.json")
    private val cases = TestFixtures.items(vector, "cases")

    private fun tempFile(name: String, bytes: ByteArray): File {
        val dir = Files.createTempDirectory("m3-verify").toFile()
        val file = File(dir, name)
        file.writeBytes(bytes)
        return file
    }

    private fun digestHex(algorithm: String, bytes: ByteArray): String =
        TestFixtures.hex(MessageDigest.getInstance(algorithm).digest(bytes))

    @Test
    fun sha256OkAndMismatch() {
        val bytes = "hello linkdeck".toByteArray()
        val file = tempFile("sha.bin", bytes)
        val good = ChecksumExpectation(ChecksumKind.SHA256, digestHex("SHA-256", bytes), false)
        assertTrue(IntegrityVerifier.verify(file, good, null) is VerifyResult.Ok)
        val bad = ChecksumExpectation(ChecksumKind.SHA256, digestHex("SHA-256", "other".toByteArray()), false)
        assertTrue(IntegrityVerifier.verify(file, bad, null) is VerifyResult.Mismatch)
    }

    @Test
    fun md5Ok() {
        val bytes = "hello linkdeck".toByteArray()
        val file = tempFile("md5.bin", bytes)
        val expectation = ChecksumExpectation(ChecksumKind.MD5, digestHex("MD5", bytes), false)
        assertTrue(IntegrityVerifier.verify(file, expectation, null) is VerifyResult.Ok)
    }

    @Test
    fun megaMacMatchesVectorAndDetectsTampering() {
        for (case in cases) {
            val name = case.str("name")
            val plain = case.bytes("plaintextBase64")
            val spec = DecryptSpec(
                DecryptKind.MEGA_AES_CTR,
                case.str("aesKeyBase64"),
                case.str("nonceBase64"),
                case.str("metaMacBase64")
            )
            val expectation = ChecksumExpectation(ChecksumKind.MEGA_MAC, case.str("metaMacBase64"), false)
            val ok = IntegrityVerifier.verify(tempFile(name + ".bin", plain), expectation, spec)
            assertTrue(name, ok is VerifyResult.Ok)

            if (plain.isNotEmpty()) {
                val tampered = plain.copyOf()
                tampered[0] = (tampered[0].toInt() xor 0x01).toByte()
                val bad = IntegrityVerifier.verify(tempFile(name + "-bad.bin", tampered), expectation, spec)
                assertTrue(name + ": tampered", bad is VerifyResult.Mismatch)
            }
        }
    }

    @Test
    fun conditionalAllZeroMacIsSkipped() {
        val case = cases.first { it.str("name") == "plain-4099" }
        val zero = TestFixtures.encode(ByteArray(8))
        val spec = DecryptSpec(DecryptKind.MEGA_AES_CTR, case.str("aesKeyBase64"), case.str("nonceBase64"), zero)
        val expectation = ChecksumExpectation(ChecksumKind.MEGA_MAC, zero, true)
        val file = tempFile("conditional.bin", case.bytes("plaintextBase64"))
        assertTrue(IntegrityVerifier.verify(file, expectation, spec) is VerifyResult.Skipped)
    }

    @Test
    fun absentOrUnsupportedChecksumsAreSkipped() {
        val file = tempFile("skip.bin", byteArrayOf(1, 2, 3))
        assertTrue(IntegrityVerifier.verify(file, null, null) is VerifyResult.Skipped)
        assertTrue(
            IntegrityVerifier.verify(file, ChecksumExpectation(ChecksumKind.NONE, null, false), null)
                is VerifyResult.Skipped
        )
        assertTrue(
            IntegrityVerifier.verify(file, ChecksumExpectation(ChecksumKind.SHA256, "  ", false), null)
                is VerifyResult.Skipped
        )
        assertTrue(
            IntegrityVerifier.verify(file, ChecksumExpectation(ChecksumKind.CRC64, "abc", false), null)
                is VerifyResult.Skipped
        )
    }
}
