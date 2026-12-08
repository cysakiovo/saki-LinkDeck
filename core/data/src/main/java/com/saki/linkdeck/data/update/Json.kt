// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

/**
 * 极简 JSON 值模型。
 *
 * :core:data 不引入序列化依赖（也不引入 org.json，它在 JVM 单测里是抛异常的桩），
 * 因此公告与更新检查共用这里的手写解析器。
 */
sealed class JsonValue {
    data object Null : JsonValue()
    data class Bool(val value: Boolean) : JsonValue()
    data class Num(val value: Double) : JsonValue()
    data class Str(val value: String) : JsonValue()
    data class Arr(val items: List<JsonValue>) : JsonValue()
    data class Obj(val entries: Map<String, JsonValue>) : JsonValue()

    fun obj(key: String): Obj? = (this as? Obj)?.entries?.get(key) as? Obj
    fun arr(key: String): Arr? = (this as? Obj)?.entries?.get(key) as? Arr
    fun string(key: String): String? = ((this as? Obj)?.entries?.get(key) as? Str)?.value
    fun bool(key: String): Boolean? = ((this as? Obj)?.entries?.get(key) as? Bool)?.value
    fun long(key: String): Long? = ((this as? Obj)?.entries?.get(key) as? Num)?.value?.toLong()
    fun int(key: String): Int? = long(key)?.toInt()
}

class JsonParseException(message: String) : IllegalArgumentException(message)

object Json {
    fun parse(text: String): JsonValue {
        val reader = JsonReader(text)
        reader.skipWhitespace()
        val value = reader.readValue()
        reader.skipWhitespace()
        if (!reader.isAtEnd()) throw JsonParseException("trailing content at " + reader.position)
        return value
    }

    fun parseOrNull(text: String?): JsonValue? =
        if (text.isNullOrBlank()) null else runCatching { parse(text) }.getOrNull()
}

private class JsonReader(private val text: String) {
    var position: Int = 0
        private set

    fun isAtEnd(): Boolean = position >= text.length

    fun skipWhitespace() {
        while (position < text.length && text[position].isWhitespace()) position++
    }

    fun readValue(): JsonValue {
        skipWhitespace()
        if (isAtEnd()) throw JsonParseException("unexpected end of input")
        val c = text[position]
        return when {
            c == '{' -> readObject()
            c == '[' -> readArray()
            c == '"' -> JsonValue.Str(readString())
            text.startsWith("true", position) -> readLiteral("true", JsonValue.Bool(true))
            text.startsWith("false", position) -> readLiteral("false", JsonValue.Bool(false))
            text.startsWith("null", position) -> readLiteral("null", JsonValue.Null)
            c == '-' || c.isDigit() -> readNumber()
            else -> throw JsonParseException("unexpected char '$c' at $position")
        }
    }

    private fun readLiteral(literal: String, value: JsonValue): JsonValue {
        position += literal.length
        return value
    }

    private fun readNumber(): JsonValue {
        val start = position
        if (position < text.length && (text[position] == '-' || text[position] == '+')) position++
        while (position < text.length && (text[position].isDigit() || text[position] in ".eE+-")) position++
        val raw = text.substring(start, position)
        val value = raw.toDoubleOrNull() ?: throw JsonParseException("invalid number '$raw' at $start")
        return JsonValue.Num(value)
    }

    private fun readString(): String {
        if (text[position] != '"') throw JsonParseException("expected quote at $position")
        position++
        val builder = StringBuilder()
        while (true) {
            if (isAtEnd()) throw JsonParseException("unterminated string")
            val c = text[position++]
            if (c == '"') return builder.toString()
            if (c != '\\') {
                builder.append(c)
                continue
            }
            if (isAtEnd()) throw JsonParseException("unterminated escape")
            when (val escape = text[position++]) {
                '"' -> builder.append('"')
                '\\' -> builder.append('\\')
                '/' -> builder.append('/')
                'b' -> builder.append('\b')
                'f' -> builder.append('\u000C')
                'n' -> builder.append('\n')
                'r' -> builder.append('\r')
                't' -> builder.append('\t')
                'u' -> {
                    if (position + 4 > text.length) throw JsonParseException("bad unicode escape")
                    val hex = text.substring(position, position + 4)
                    position += 4
                    val code = hex.toIntOrNull(16) ?: throw JsonParseException("bad unicode escape '$hex'")
                    builder.append(code.toChar())
                }
                else -> throw JsonParseException("bad escape '$escape'")
            }
        }
    }

    private fun readArray(): JsonValue {
        position++
        val items = ArrayList<JsonValue>()
        skipWhitespace()
        if (!isAtEnd() && text[position] == ']') {
            position++
            return JsonValue.Arr(items)
        }
        while (true) {
            items.add(readValue())
            skipWhitespace()
            if (isAtEnd()) throw JsonParseException("unterminated array")
            when (text[position]) {
                ',' -> position++
                ']' -> {
                    position++
                    return JsonValue.Arr(items)
                }
                else -> throw JsonParseException("unexpected char at $position")
            }
        }
    }

    private fun readObject(): JsonValue {
        position++
        val entries = LinkedHashMap<String, JsonValue>()
        skipWhitespace()
        if (!isAtEnd() && text[position] == '}') {
            position++
            return JsonValue.Obj(entries)
        }
        while (true) {
            skipWhitespace()
            val key = readString()
            skipWhitespace()
            if (isAtEnd() || text[position] != ':') throw JsonParseException("expected colon at $position")
            position++
            entries[key] = readValue()
            skipWhitespace()
            if (isAtEnd()) throw JsonParseException("unterminated object")
            when (text[position]) {
                ',' -> position++
                '}' -> {
                    position++
                    return JsonValue.Obj(entries)
                }
                else -> throw JsonParseException("unexpected char at $position")
            }
        }
    }
}
