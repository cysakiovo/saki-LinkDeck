// Modified by saki-LinkDeck, 2026-12-08: 新增虎牙弹幕用的最小 Tars 编解码
package com.saki.linkdeck.feature.live.platform.huya

import java.io.ByteArrayOutputStream

/**
 * 最小 Tars（tag + type）编解码，只覆盖本模块用到的类型：
 * 0=int8 1=int16 2=int32 3=int64 6=string1 7=long string 8=list 9=struct 10=struct end 11=zero 12=bytes。
 * 不支持 map / float / double 的写入，读取时遇到未知类型直接跳过。
 */
internal class TarsWriter {

    private val out = ByteArrayOutputStream()

    fun structBegin(tag: Int) = head(tag, 9)

    fun structEnd() {
        out.write(10)
    }

    fun listBegin(tag: Int, size: Int) {
        head(tag, 8)
        int32(size)
    }

    fun int(tag: Int, value: Int) {
        when {
            value == 0 -> head(tag, 11)
            value in -128..127 -> {
                head(tag, 0)
                out.write(value and 0xFF)
            }
            value in -32768..32767 -> {
                head(tag, 1)
                int16(value)
            }
            else -> {
                head(tag, 2)
                int32(value)
            }
        }
    }

    fun long(tag: Int, value: Long) {
        when {
            value == 0L -> head(tag, 11)
            value in -128L..127L -> {
                head(tag, 0)
                out.write(value.toInt() and 0xFF)
            }
            value in -32768L..32767L -> {
                head(tag, 1)
                int16(value.toInt())
            }
            value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() -> {
                head(tag, 2)
                int32(value.toInt())
            }
            else -> {
                head(tag, 3)
                int32((value shr 32).toInt())
                int32(value.toInt())
            }
        }
    }

    fun string(tag: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        if (bytes.size <= 255) {
            head(tag, 6)
            out.write(bytes.size)
        } else {
            head(tag, 7)
            out.write(0)
            int32(bytes.size)
        }
        out.write(bytes, 0, bytes.size)
    }

    fun bytes(tag: Int, value: ByteArray) {
        head(tag, 12)
        out.write(0)
        int32(value.size)
        out.write(value, 0, value.size)
    }

    fun toByteArray(): ByteArray = out.toByteArray()

    private fun head(tag: Int, type: Int) {
        if (tag < 15) {
            out.write(((tag shl 4) or type) and 0xFF)
        } else {
            out.write(0xF0 or type)
            out.write(tag and 0xFF)
        }
    }

    private fun int16(value: Int) {
        out.write((value shr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun int32(value: Int) {
        out.write((value shr 24) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write(value and 0xFF)
    }
}

internal sealed interface TarsValue {
    data class Num(val value: Long) : TarsValue
    data class Text(val value: String) : TarsValue
    data class Blob(val value: ByteArray) : TarsValue
    data class Struct(val fields: Map<Int, TarsValue>) : TarsValue
    data class Items(val items: List<TarsValue>) : TarsValue
    data object Other : TarsValue
}

internal class TarsReader(
    private val buf: ByteArray,
    private var pos: Int = 0,
    private val end: Int = buf.size,
) {

    var tag: Int = 0
        private set

    var type: Int = 0
        private set

    fun next(): Boolean {
        if (pos >= end) return false
        val head = buf[pos++].toInt() and 0xFF
        type = head and 0x0F
        tag = (head and 0xF0) shr 4
        if (tag == 15) {
            if (pos >= end) return false
            tag = buf[pos++].toInt() and 0xFF
        }
        return type != 10
    }

    fun readValue(depth: Int): TarsValue = when (type) {
        0, 1, 2, 3, 11 -> TarsValue.Num(readLong())
        6, 7 -> TarsValue.Text(readString())
        12 -> TarsValue.Blob(readBytes())
        9 -> if (depth < 8) TarsValue.Struct(readStruct(depth + 1)) else {
            skip()
            TarsValue.Other
        }
        8 -> readList(depth)
        else -> {
            skip()
            TarsValue.Other
        }
    }

    private fun readStruct(depth: Int): Map<Int, TarsValue> {
        val fields = LinkedHashMap<Int, TarsValue>()
        while (next()) {
            val fieldTag = tag
            fields[fieldTag] = try {
                readValue(depth)
            } catch (e: Exception) {
                TarsValue.Other
            }
        }
        return fields
    }

    private fun readList(depth: Int): TarsValue {
        val size = rawInt32().coerceIn(0, MAX_LIST)
        val items = ArrayList<TarsValue>(size)
        for (index in 0 until size) {
            if (!next()) break
            items += try {
                readValue(depth + 1)
            } catch (e: Exception) {
                TarsValue.Other
            }
        }
        return TarsValue.Items(items)
    }

    fun readLong(): Long = when (type) {
        0 -> {
            val value = buf[pos].toByte().toLong()
            advance(1)
            value
        }
        1 -> {
            val value = (((buf[pos].toInt() and 0xFF) shl 8) or (buf[pos + 1].toInt() and 0xFF)).toShort().toLong()
            advance(2)
            value
        }
        2 -> rawInt32().toLong()
        3 -> {
            val high = rawInt32().toLong()
            val low = rawInt32().toLong() and 0xFFFFFFFFL
            (high shl 32) or low
        }
        11 -> 0L
        else -> throw IllegalStateException("field type $type is not an integer")
    }

    fun readString(): String {
        val length = when (type) {
            6 -> {
                val value = buf[pos].toInt() and 0xFF
                advance(1)
                value
            }
            7 -> {
                advance(1)
                rawInt32()
            }
            else -> throw IllegalStateException("field type $type is not a string")
        }
        val safe = length.coerceIn(0, (end - pos).coerceAtLeast(0))
        val bytes = buf.copyOfRange(pos, pos + safe)
        advance(safe)
        return String(bytes, Charsets.UTF_8)
    }

    fun readBytes(): ByteArray {
        if (type != 12) throw IllegalStateException("field type $type is not a byte array")
        advance(1)
        val length = rawInt32()
        val safe = length.coerceIn(0, (end - pos).coerceAtLeast(0))
        val bytes = buf.copyOfRange(pos, pos + safe)
        advance(safe)
        return bytes
    }

    fun skip() {
        when (type) {
            0 -> advance(1)
            1 -> advance(2)
            2, 4 -> advance(4)
            3, 5 -> advance(8)
            6 -> {
                val length = buf[pos].toInt() and 0xFF
                advance(1)
                advance(length)
            }
            7 -> {
                advance(1)
                advance(rawInt32())
            }
            8 -> {
                val size = rawInt32().coerceIn(0, MAX_LIST)
                for (index in 0 until size) {
                    if (!next()) break
                    skip()
                }
            }
            9 -> while (next()) skip()
            12 -> {
                advance(1)
                advance(rawInt32())
            }
            11 -> Unit
            else -> pos = end
        }
    }

    private fun rawInt32(): Int {
        if (pos + 4 > end) {
            pos = end
            return 0
        }
        val value = ((buf[pos].toInt() and 0xFF) shl 24) or
            ((buf[pos + 1].toInt() and 0xFF) shl 16) or
            ((buf[pos + 2].toInt() and 0xFF) shl 8) or
            (buf[pos + 3].toInt() and 0xFF)
        advance(4)
        return value
    }

    private fun advance(count: Int) {
        pos = (pos + count).coerceAtMost(end)
    }

    private companion object {
        const val MAX_LIST = 4096
    }
}

/** 把一个 Tars struct 解析成 tag → 值 的映射；解析失败时返回空表。 */
internal fun parseTarsStruct(bytes: ByteArray): Map<Int, TarsValue> = try {
    val reader = TarsReader(bytes)
    val fields = LinkedHashMap<Int, TarsValue>()
    while (reader.next()) {
        val fieldTag = reader.tag
        fields[fieldTag] = try {
            reader.readValue(0)
        } catch (e: Exception) {
            TarsValue.Other
        }
    }
    fields
} catch (e: Exception) {
    emptyMap()
}
