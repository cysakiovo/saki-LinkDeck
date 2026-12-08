// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试 fixture 读取（classpath 资源，不发网络请求）
package com.saki.linkdeck.feature.files

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.long
import java.util.Base64

/** 读取 src/test/resources 下的脱敏 fixture；全部用例不依赖外部资源，失败即实现错误。 */
object TestFixtures {
    private val json = Json { ignoreUnknownKeys = true }

    fun text(path: String): String {
        val stream = TestFixtures::class.java.classLoader.getResourceAsStream(path)
            ?: throw AssertionError("fixture 缺失: " + path)
        return stream.use { String(it.readBytes(), Charsets.UTF_8) }
    }

    fun obj(path: String): JsonObject = json.parseToJsonElement(text(path)).jsonObject

    fun jsonArray(root: JsonObject, key: String): JsonArray = root[key]!!.jsonArray

    fun items(root: JsonObject, key: String): List<JsonObject> = jsonArray(root, key).map { it.jsonObject }

    fun decode(value: String): ByteArray {
        val padded = value + "=".repeat((4 - value.length % 4) % 4)
        return Base64.getUrlDecoder().decode(padded)
    }

    fun encode(data: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(data)

    fun hex(data: ByteArray): String {
        val sb = StringBuilder(data.size * 2)
        for (b in data) sb.append(String.format("%02x", b))
        return sb.toString()
    }
}

fun JsonObject.str(key: String): String = (this[key] as JsonPrimitive).content
fun JsonObject.strOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
fun JsonObject.bool(key: String): Boolean = (this[key] as JsonPrimitive).boolean
fun JsonObject.int(key: String): Int = (this[key] as JsonPrimitive).int
fun JsonObject.long(key: String): Long = (this[key] as JsonPrimitive).long
fun JsonObject.bytes(key: String): ByteArray = TestFixtures.decode(str(key))
