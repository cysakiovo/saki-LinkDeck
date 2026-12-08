// Modified by saki-LinkDeck, 2026-12-08: M3 Mega 文件夹节点树（ADR-003 §2.6）
package com.saki.linkdeck.feature.files.provider.mega

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** 单个节点（文件或目录）。keyBase64 是解密后的节点密钥；rawKey 是 API 原始 k 字段。 */
data class MegaNodeEntry(
    val handle: String,
    val parentHandle: String?,
    val type: Int,
    val name: String?,
    val size: Long,
    val mtime: Long,
    val rawKey: String?,
    val keyBase64: String?,
    val attrsBase64: String?,
)

/** 文件夹节点树：按句柄索引，根节点由链接句柄给出。 */
data class MegaFolder(
    val rootHandle: String,
    val entries: Map<String, MegaNodeEntry>,
) {
    fun root(): MegaNodeEntry? = entries[rootHandle]

    fun children(parentHandle: String): List<MegaNodeEntry> =
        entries.values.filter { it.parentHandle == parentHandle && it.handle != parentHandle }
}

/**
 * 把 API 的 f 数组变成节点树，并用「解密属性后是否为合法 {"n":…} JSON」校验候选密钥。
 */
object MegaNodeTree {

    fun build(rootHandle: String, shareKey: ByteArray, nodes: JsonArray): MegaFolder {
        val entries = LinkedHashMap<String, MegaNodeEntry>()
        for (element in nodes) {
            val obj = element as? JsonObject ?: continue
            val handle = obj.str("h") ?: continue
            val attrs = obj.str("a")
            val rawKey = obj.str("k")
            val key = if (rawKey == null && handle == rootHandle) {
                shareKey.copyOf()
            } else {
                resolveKey(shareKey, rawKey, attrs)
            }
            entries[handle] = MegaNodeEntry(
                handle = handle,
                parentHandle = obj.str("p"),
                type = obj.int("t") ?: 0,
                name = nameOf(key, attrs),
                size = obj.long("s") ?: 0L,
                mtime = obj.long("ts") ?: 0L,
                rawKey = rawKey,
                keyBase64 = key?.let { MegaCrypto.base64UrlEncode(it) },
                attrsBase64 = attrs,
            )
        }
        // 第二/三轮：父节点密钥解包（少数链接的节点密钥用父目录密钥加密）。
        repeat(2) {
            for (entry in entries.values.toList()) {
                if (entry.keyBase64 != null && entry.name != null) continue
                val parentKeyB64 = entry.parentHandle?.let { entries[it]?.keyBase64 }
                val parentKey = parentKeyB64?.let { MegaCrypto.base64UrlDecode(it) }
                val key = resolveKey(parentKey, entry.rawKey, entry.attrsBase64) ?: continue
                entries[entry.handle] = entry.copy(
                    keyBase64 = MegaCrypto.base64UrlEncode(key),
                    name = nameOf(key, entry.attrsBase64),
                )
            }
        }
        return MegaFolder(rootHandle, entries)
    }

    private fun resolveKey(candidate: ByteArray?, rawKey: String?, attrs: String?): ByteArray? {
        if (candidate == null || candidate.size != 16) return null
        if (rawKey.isNullOrBlank()) return null
        val decrypted = MegaCrypto.decryptNodeKey(candidate, rawKey) ?: return null
        if (decrypted.size != 16 && decrypted.size != 32) return null
        if (attrs.isNullOrBlank()) return decrypted
        val json = MegaCrypto.decryptAttributes(decrypted.copyOfRange(0, 16), attrs) ?: return null
        return if (MegaCrypto.parseAttributeName(json) != null) decrypted else null
    }

    private fun nameOf(key: ByteArray?, attrs: String?): String? {
        if (key == null || attrs.isNullOrBlank()) return null
        val json = MegaCrypto.decryptAttributes(key.copyOfRange(0, 16), attrs) ?: return null
        return MegaCrypto.parseAttributeName(json)
    }
}

private fun JsonObject.str(name: String): String? = try {
    this[name]?.jsonPrimitive?.contentOrNull
} catch (e: Exception) {
    null
}

private fun JsonObject.int(name: String): Int? = try {
    this[name]?.jsonPrimitive?.intOrNull
} catch (e: Exception) {
    null
}

private fun JsonObject.long(name: String): Long? = try {
    this[name]?.jsonPrimitive?.longOrNull
} catch (e: Exception) {
    null
}
