// Modified by saki-LinkDeck, 2026-12-08: M3 Mega 自研解密（ADR-003 §5.3）
package com.saki.linkdeck.feature.files.provider.mega

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Mega 解密自研实现：只依赖 javax.crypto，不引入官方 C++ SDK。
 *
 * 公开协议的密钥布局：
 * - 文件密钥 32 字节 = AES-128 密钥(16) + CTR nonce(8) + meta MAC(8)
 * - 目录密钥 16 字节 = AES-128 密钥
 * - CTR 计数器块 = nonce(8) || 大端 8 字节块序号，块序号 = 偏移 / 16
 * - 节点属性 = AES-CBC(零 IV) 加密的 JSON（尾部补 0），用节点密钥前 16 字节解密
 * - meta MAC = 对密文做 AES-CBC-MAC（密钥 k[0:16]、零 IV）后前后 8 字节异或折叠
 */
object MegaCrypto {

    fun base64UrlDecode(value: String): ByteArray {
        val normalized = value.trim().replace('-', '+').replace('_', '/')
        if (normalized.isEmpty()) return ByteArray(0)
        val padded = when (normalized.length % 4) {
            0 -> normalized
            2 -> normalized + "=="
            3 -> normalized + "="
            else -> return ByteArray(0)
        }
        return try {
            Base64.getDecoder().decode(padded)
        } catch (e: IllegalArgumentException) {
            ByteArray(0)
        }
    }

    fun base64UrlEncode(data: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(data)

    /** 文件密钥：aesKey(16) + nonce(8) + metaMac(8)。 */
    class FileKey(val aesKey: ByteArray, val nonce: ByteArray, val metaMac: ByteArray) {
        companion object {
            fun fromLinkKey(key: ByteArray): FileKey? {
                if (key.size != 32) return null
                return FileKey(key.copyOfRange(0, 16), key.copyOfRange(16, 24), key.copyOfRange(24, 32))
            }
        }
    }

    /** 目录密钥：16 字节。 */
    fun folderKeyFromLinkKey(key: ByteArray): ByteArray? = if (key.size == 16) key else null

    fun aesEcbDecrypt(key: ByteArray, data: ByteArray): ByteArray? {
        if (key.size != 16 || data.isEmpty() || data.size % 16 != 0) return null
        return try {
            val cipher = Cipher.getInstance("AES/ECB/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
            cipher.doFinal(data)
        } catch (e: Exception) {
            null
        }
    }

    /** 用父密钥解包节点密钥（k 字段可能是 handle:base64）。 */
    fun decryptNodeKey(parentKey: ByteArray, encryptedBase64: String): ByteArray? {
        val raw = base64UrlDecode(encryptedBase64.substringAfterLast(':'))
        return aesEcbDecrypt(parentKey, raw)
    }

    /** 解密节点属性；不是合法 JSON 对象时返回 null（用于候选密钥校验）。 */
    fun decryptAttributes(aesKey: ByteArray, attrsBase64: String): String? {
        if (aesKey.size != 16) return null
        val raw = base64UrlDecode(attrsBase64)
        if (raw.isEmpty() || raw.size % 16 != 0) return null
        return try {
            val cipher = Cipher.getInstance("AES/CBC/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), IvParameterSpec(ByteArray(16)))
            val plain = cipher.doFinal(raw)
            val text = String(plain, Charsets.UTF_8).trimEnd('\u0000').trim()
            if (text.startsWith("{") && text.endsWith("}")) text else null
        } catch (e: Exception) {
            null
        }
    }

    fun parseAttributeName(json: String): String? = try {
        val obj = Json.parseToJsonElement(json) as? JsonObject
        obj?.get("n")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        null
    }

    /**
     * AES-CTR 密钥流：计数器块 = nonce(8) || 大端 8 字节块序号，
     * 任意偏移可独立加解密，分片与解密正交。
     */
    class CtrCipher(private val key: ByteArray, nonce: ByteArray, startOffset: Long = 0L) {

        private val ecb: Cipher = Cipher.getInstance("AES/ECB/NoPadding")
        private val counterBlock = ByteArray(16)
        private val keystream = ByteArray(16)
        private var keystreamBlock = -1L
        private var position = startOffset

        init {
            require(key.size == 16) { "AES-128 密钥必须是 16 字节" }
            require(nonce.size == 8) { "CTR nonce 必须是 8 字节" }
            ecb.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
            System.arraycopy(nonce, 0, counterBlock, 0, 8)
        }

        fun process(src: ByteArray, srcOff: Int, len: Int, dst: ByteArray, dstOff: Int) {
            var i = 0
            while (i < len) {
                val absolute = position + i
                val block = absolute ushr 4
                val inBlock = (absolute and 15L).toInt()
                if (block != keystreamBlock) {
                    writeCounter(block)
                    val out = ecb.doFinal(counterBlock)
                    System.arraycopy(out, 0, keystream, 0, 16)
                    keystreamBlock = block
                }
                val n = minOf(16 - inBlock, len - i)
                for (j in 0 until n) {
                    dst[dstOff + i + j] = (src[srcOff + i + j].toInt() xor keystream[inBlock + j].toInt()).toByte()
                }
                i += n
            }
            position += len
        }

        fun processInPlace(buf: ByteArray, off: Int, len: Int) {
            process(buf, off, len, buf, off)
        }

        private fun writeCounter(block: Long) {
            var v = block
            for (i in 15 downTo 8) {
                counterBlock[i] = (v and 0xFFL).toByte()
                v = v ushr 8
            }
        }
    }

    /** AES-CBC-MAC（零 IV）累加器；尾块不足 16 字节时补 0。 */
    class MacAccumulator(key: ByteArray) {

        private val ecb: Cipher = Cipher.getInstance("AES/ECB/NoPadding")
        private val acc = ByteArray(16)
        private val pending = ByteArray(16)
        private var pendingLen = 0
        private var total = 0L

        init {
            require(key.size == 16) { "AES-128 密钥必须是 16 字节" }
            ecb.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        }

        fun update(data: ByteArray, off: Int = 0, len: Int = data.size - off) {
            var i = 0
            while (i < len) {
                val n = minOf(16 - pendingLen, len - i)
                System.arraycopy(data, off + i, pending, pendingLen, n)
                pendingLen += n
                i += n
                if (pendingLen == 16) {
                    processBlock(pending)
                    pendingLen = 0
                }
            }
            total += len
        }

        /** 折叠后的 8 字节 meta MAC；空数据返回全 0。 */
        fun finish(): ByteArray {
            if (total == 0L) return ByteArray(8)
            if (pendingLen > 0) {
                for (j in pendingLen until 16) pending[j] = 0
                processBlock(pending)
                pendingLen = 0
            }
            val mac = ByteArray(8)
            for (j in 0 until 8) mac[j] = (acc[j].toInt() xor acc[j + 8].toInt()).toByte()
            return mac
        }

        private fun processBlock(block: ByteArray) {
            for (j in 0 until 16) acc[j] = (acc[j].toInt() xor block[j].toInt()).toByte()
            val out = ecb.doFinal(acc)
            System.arraycopy(out, 0, acc, 0, 16)
        }
    }

    fun metaMacOf(aesKey: ByteArray, cipherText: ByteArray): ByteArray {
        val mac = MacAccumulator(aesKey)
        mac.update(cipherText, 0, cipherText.size)
        return mac.finish()
    }

    /** 写入前接的解密流：分片与解密正交，任意分片可独立解密。 */
    class DecryptingInputStream(
        private val source: InputStream,
        key: ByteArray,
        nonce: ByteArray,
        offset: Long = 0L,
    ) : InputStream() {

        private val cipher = CtrCipher(key, nonce, offset)
        private val inBuf = ByteArray(BUFFER)
        private val outBuf = ByteArray(BUFFER)
        private var outPos = 0
        private var outLen = 0
        private var closed = false

        override fun read(): Int {
            if (outPos >= outLen && !fill()) return -1
            return outBuf[outPos++].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (outPos >= outLen && !fill()) return -1
            val n = minOf(len, outLen - outPos)
            System.arraycopy(outBuf, outPos, b, off, n)
            outPos += n
            return n
        }

        override fun available(): Int = outLen - outPos

        override fun close() {
            closed = true
            source.close()
        }

        private fun fill(): Boolean {
            if (closed) return false
            val read = source.read(inBuf)
            if (read <= 0) return false
            cipher.process(inBuf, 0, read, outBuf, 0)
            outPos = 0
            outLen = read
            return true
        }

        private companion object {
            const val BUFFER = 64 * 1024
        }
    }
}
