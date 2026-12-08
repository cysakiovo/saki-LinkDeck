// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（自生成固定向量，不依赖外部资源，不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.mega.MegaCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 向量由 feature/files/src/test/tools/GenMegaVectors.java 用 javax.crypto 独立生成，
 * dependsOnExternalResource=false；任何失败都表示实现错误，而不是链接失效。
 */
class MegaCryptoTest {
    private val data = TestFixtures.obj("fixtures/mega/crypto-vector.json")
    private val cases = TestFixtures.items(data, "cases")
    private val wraps = TestFixtures.items(data, "nodeKeyWrap")

    @Test
    fun linkKeySplitsIntoAesKeyNonceAndMetaMac() {
        assertEquals(4, cases.size)
        for (case in cases) {
            val name = case.str("name")
            val key = MegaCrypto.FileKey.fromLinkKey(case.bytes("linkKeyBase64"))
                ?: throw AssertionError(name + ": linkKey 不是 32 字节")
            assertEquals(name + ": aesKey size", 16, key.aesKey.size)
            assertEquals(name + ": nonce size", 8, key.nonce.size)
            assertEquals(name + ": metaMac size", 8, key.metaMac.size)
            assertArrayEquals(name + ": aesKey", case.bytes("aesKeyBase64"), key.aesKey)
            assertArrayEquals(name + ": nonce", case.bytes("nonceBase64"), key.nonce)
            assertArrayEquals(name + ": metaMac", case.bytes("metaMacBase64"), key.metaMac)
        }
    }

    @Test
    fun ctrDecryptsWholeFileOffsetsAndChunks() {
        for (case in cases) {
            val name = case.str("name")
            val aesKey = case.bytes("aesKeyBase64")
            val nonce = case.bytes("nonceBase64")
            val plain = case.bytes("plaintextBase64")
            val cipher = case.bytes("ciphertextBase64")
            assertEquals(name + ": length", plain.size, cipher.size)
            assertEquals(name + ": declared length", case.int("plaintextLength"), plain.size)

            val whole = ByteArray(cipher.size)
            MegaCrypto.CtrCipher(aesKey, nonce, 0L).process(cipher, 0, cipher.size, whole, 0)
            assertArrayEquals(name + ": whole", plain, whole)

            if (cipher.size >= 40) {
                val start = 13
                val len = 20
                val part = ByteArray(len)
                MegaCrypto.CtrCipher(aesKey, nonce, start.toLong()).process(cipher, start, len, part, 0)
                assertArrayEquals(name + ": offset", plain.copyOfRange(start, start + len), part)
            }

            val chunked = cipher.copyOf()
            val stream = MegaCrypto.CtrCipher(aesKey, nonce, 0L)
            var offset = 0
            while (offset < chunked.size) {
                val n = minOf(7, chunked.size - offset)
                stream.processInPlace(chunked, offset, n)
                offset += n
            }
            assertArrayEquals(name + ": chunked", plain, chunked)
        }
    }

    @Test
    fun metaMacMatchesVectorForOneShotAndChunked() {
        for (case in cases) {
            val name = case.str("name")
            val aesKey = case.bytes("aesKeyBase64")
            val cipher = case.bytes("ciphertextBase64")
            val expected = case.bytes("metaMacBase64")
            assertArrayEquals(name + ": oneShot", expected, MegaCrypto.metaMacOf(aesKey, cipher))

            val accumulator = MegaCrypto.MacAccumulator(aesKey)
            var offset = 0
            while (offset < cipher.size) {
                val n = minOf(5, cipher.size - offset)
                accumulator.update(cipher, offset, n)
                offset += n
            }
            assertArrayEquals(name + ": chunked", expected, accumulator.finish())
        }
    }

    @Test
    fun emptyPayloadMacIsAllZero() {
        val empty = cases.first { it.str("name") == "plain-0" }
        assertArrayEquals(ByteArray(8), MegaCrypto.metaMacOf(empty.bytes("aesKeyBase64"), ByteArray(0)))
        assertArrayEquals(ByteArray(8), MegaCrypto.MacAccumulator(empty.bytes("aesKeyBase64")).finish())
    }

    @Test
    fun attributesDecryptToJson() {
        for (case in cases) {
            val name = case.str("name")
            val json = MegaCrypto.decryptAttributes(case.bytes("aesKeyBase64"), case.str("attrsBase64"))
            assertNotNull(name, json)
            assertEquals(name + ": json", case.str("attrJson"), json)
            assertEquals(
                name + ": fileName",
                "case-" + case.int("plaintextLength") + ".bin",
                MegaCrypto.parseAttributeName(json!!)
            )
        }
    }

    @Test
    fun nodeKeysUnwrapWithHandlePrefix() {
        assertEquals(2, wraps.size)
        for (wrap in wraps) {
            val name = wrap.str("name")
            val unwrapped = MegaCrypto.decryptNodeKey(
                wrap.bytes("parentKeyBase64"),
                wrap.str("wrappedKeyHandle") + ":" + wrap.str("wrappedKeyBase64")
            )
            assertArrayEquals(name, wrap.bytes("nodeKeyBase64"), unwrapped)
        }
    }

    @Test
    fun folderKeyOnlyAcceptsSixteenBytes() {
        assertNotNull(MegaCrypto.folderKeyFromLinkKey(ByteArray(16)))
        assertNull(MegaCrypto.folderKeyFromLinkKey(ByteArray(32)))
    }

    @Test
    fun base64UrlRoundTripAndEdges() {
        val payload = byteArrayOf(1, 2, 3, 4, 5)
        val encoded = MegaCrypto.base64UrlEncode(payload)
        assertFalse(encoded.contains("="))
        assertArrayEquals(payload, MegaCrypto.base64UrlDecode(encoded))
        assertArrayEquals(ByteArray(0), MegaCrypto.base64UrlDecode(""))
        assertArrayEquals(ByteArray(0), MegaCrypto.base64UrlDecode("A"))
    }

    @Test
    fun aesEcbRejectsMalformedInput() {
        assertNull(MegaCrypto.aesEcbDecrypt(ByteArray(15), ByteArray(16)))
        assertNull(MegaCrypto.aesEcbDecrypt(ByteArray(16), ByteArray(15)))
        assertNull(MegaCrypto.aesEcbDecrypt(ByteArray(16), ByteArray(0)))
    }
}
