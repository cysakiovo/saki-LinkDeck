// Modified by saki-LinkDeck, 2026-12-08: 新增直播模块最小 JSON 解析器
package com.saki.linkdeck.feature.live.json

/**
 * 直播模块自带的最小 JSON 解析器。
 *
 * 只实现解析与只读访问，不引入 kotlinx.serialization（根构建脚本未声明该插件）。
 */
sealed interface JsonValue {
    data object Null : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data class Num(val value: Double) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Arr(val items: List<JsonValue>) : JsonValue
    data class Obj(val entries: Map<String, JsonValue>) : JsonValue
}

class JsonParseException(message: String) : Exception(message)

object Json {

    fun parse(text: String): JsonValue {
        val reader = Reader(text)
        val value = reader.value()
        reader.skipWs()
        if (!reader.atEnd()) throw JsonParseException("JSON 尾部存在多余内容")
        return value
    }

    fun parseObject(text: String): JsonValue.Obj =
        parse(text) as? JsonValue.Obj ?: throw JsonParseException("顶层不是 JSON 对象")

    private class Reader(private val text: String) {
        private var index = 0

        fun atEnd(): Boolean = index >= text.length

        fun skipWs() {
            while (index < text.length && text[index].isWhitespace()) index++
        }

        fun value(): JsonValue {
            skipWs()
            if (index >= text.length) throw JsonParseException("JSON 内容意外结束")
            return when (val c = text[index]) {
                '{' -> objectValue()
                '[' -> arrayValue()
                '"' -> JsonValue.Str(stringValue())
                't' -> literal("true", JsonValue.Bool(true))
                'f' -> literal("false", JsonValue.Bool(false))
                'n' -> literal("null", JsonValue.Null)
                else -> if (c == '-' || c.isDigit()) numberValue() else throw JsonParseException("非法字符 '$c' 位于 $index")
            }
        }

        private fun objectValue(): JsonValue.Obj {
            index++
            val map = LinkedHashMap<String, JsonValue>()
            skipWs()
            if (index < text.length && text[index] == '}') {
                index++
                return JsonValue.Obj(map)
            }
            while (true) {
                skipWs()
                if (index >= text.length || text[index] != '"') throw JsonParseException("对象键必须是字符串，位于 $index")
                val key = stringValue()
                skipWs()
                if (index >= text.length || text[index] != ':') throw JsonParseException("对象缺少 ':'，位于 $index")
                index++
                map[key] = value()
                skipWs()
                if (index >= text.length) throw JsonParseException("对象未闭合")
                when (text[index]) {
                    ',' -> index++
                    '}' -> {
                        index++
                        return JsonValue.Obj(map)
                    }
                    else -> throw JsonParseException("对象分隔符非法，位于 $index")
                }
            }
        }

        private fun arrayValue(): JsonValue.Arr {
            index++
            val items = ArrayList<JsonValue>()
            skipWs()
            if (index < text.length && text[index] == ']') {
                index++
                return JsonValue.Arr(items)
            }
            while (true) {
                items += value()
                skipWs()
                if (index >= text.length) throw JsonParseException("数组未闭合")
                when (text[index]) {
                    ',' -> index++
                    ']' -> {
                        index++
                        return JsonValue.Arr(items)
                    }
                    else -> throw JsonParseException("数组分隔符非法，位于 $index")
                }
            }
        }

        private fun literal(word: String, value: JsonValue): JsonValue {
            if (!text.startsWith(word, index)) throw JsonParseException("非法字面量，位于 $index")
            index += word.length
            return value
        }

        private fun numberValue(): JsonValue.Num {
            val start = index
            while (index < text.length && (text[index].isDigit() || text[index] == '-' || text[index] == '+' || text[index] == '.' || text[index] == 'e' || text[index] == 'E')) {
                index++
            }
            val raw = text.substring(start, index)
            val parsed = raw.toDoubleOrNull() ?: throw JsonParseException("非法数字 '$raw'")
            return JsonValue.Num(parsed)
        }

        private fun stringValue(): String {
            index++
            val sb = StringBuilder()
            while (true) {
                if (index >= text.length) throw JsonParseException("字符串未闭合")
                when (val c = text[index]) {
                    '"' -> {
                        index++
                        return sb.toString()
                    }
                    '\\' -> {
                        index++
                        if (index >= text.length) throw JsonParseException("转义序列不完整")
                        when (val e = text[index]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (index + 4 >= text.length) throw JsonParseException("\\u 转义不完整")
                                val hex = text.substring(index + 1, index + 5)
                                val code = hex.toIntOrNull(16) ?: throw JsonParseException("非法 \\u 转义 '$hex'")
                                sb.append(code.toChar())
                                index += 4
                            }
                            else -> throw JsonParseException("未知转义 '$e'")
                        }
                        index++
                    }
                    else -> {
                        sb.append(c)
                        index++
                    }
                }
            }
        }
    }
}

fun JsonValue?.asObject(): JsonValue.Obj? = this as? JsonValue.Obj

fun JsonValue?.asArray(): List<JsonValue>? = (this as? JsonValue.Arr)?.items

fun JsonValue?.asString(): String? = (this as? JsonValue.Str)?.value

fun JsonValue?.asLong(): Long? = when (this) {
    is JsonValue.Num -> value.toLong()
    is JsonValue.Str -> value.trim().toLongOrNull()
    else -> null
}

fun JsonValue?.asInt(): Int? = asLong()?.toInt()

fun JsonValue?.asBool(): Boolean? = when (this) {
    is JsonValue.Bool -> value
    is JsonValue.Num -> value != 0.0
    else -> null
}

fun JsonValue.Obj.obj(key: String): JsonValue.Obj? = entries[key] as? JsonValue.Obj

fun JsonValue.Obj.arr(key: String): List<JsonValue>? = (entries[key] as? JsonValue.Arr)?.items

fun JsonValue.Obj.str(key: String): String? = (entries[key] as? JsonValue.Str)?.value

fun JsonValue.Obj.long(key: String): Long? = entries[key].asLong()

fun JsonValue.Obj.int(key: String): Int? = entries[key].asLong()?.toInt()

fun JsonValue.Obj.bool(key: String): Boolean? = entries[key].asBool()

fun JsonValue.Obj.longOrZero(key: String): Long = long(key) ?: 0L
