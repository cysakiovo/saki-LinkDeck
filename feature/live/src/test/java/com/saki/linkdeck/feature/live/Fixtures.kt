// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live

import com.saki.linkdeck.feature.live.json.Json
import com.saki.linkdeck.feature.live.json.JsonValue

/** 读取 src/test/resources/fixtures/live 下的脱敏 fixture。 */
internal object Fixtures {
    private const val ROOT = "/fixtures/live/"

    fun text(path: String): String {
        val stream = Fixtures::class.java.getResourceAsStream(ROOT + path)
            ?: throw IllegalStateException("缺少 fixture: " + path)
        return stream.bufferedReader().use { it.readText() }
    }

    fun obj(path: String): JsonValue.Obj = Json.parseObject(text(path))

    fun bytes(path: String): ByteArray {
        val stream = Fixtures::class.java.getResourceAsStream(ROOT + path)
            ?: throw IllegalStateException("缺少 fixture: " + path)
        return stream.use { it.readBytes() }
    }
}
