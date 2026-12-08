// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import java.io.InputStream

enum class ContainerType(val displayName: String, val media3Supported: Boolean) {
    MP4("MP4", true),
    MOV("QuickTime MOV", true),
    THREE_GP("3GP", true),
    MKV("Matroska", true),
    WEBM("WebM", true),
    MPEG_TS("MPEG-TS", true),
    MPEG_PS("MPEG-PS", true),
    OGG("Ogg", true),
    FLV("FLV", true),
    WAV("WAV", true),
    MP3("MP3", true),
    AAC_ADTS("AAC ADTS", true),
    AMR("AMR", true),
    FLAC("FLAC", true),
    MIDI("MIDI", true),
    AVI("AVI", false),
    ASF("ASF / WMV", false),
    REALMEDIA("RealMedia", false),
    UNKNOWN("未知", false),
}

/** 纯 Kotlin 的容器魔数识别，供 A11 完整性校验与单测使用。 */
object ContainerSniffer {

    fun readHeader(input: InputStream, maxBytes: Int = 4096): ByteArray {
        val buffer = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buffer, total, maxBytes - total)
            if (read <= 0) {
                break
            }
            total += read
        }
        return buffer.copyOf(total)
    }

    fun sniff(header: ByteArray, length: Int = header.size): ContainerType {
        val size = minOf(length, header.size)
        if (size < 4) {
            return ContainerType.UNKNOWN
        }
        if (matches(header, size, 0, "RIFF") && size >= 12) {
            return when {
                matches(header, size, 8, "AVI ") -> ContainerType.AVI
                matches(header, size, 8, "WAVE") -> ContainerType.WAV
                else -> ContainerType.UNKNOWN
            }
        }
        if (matches(header, size, 0, "OggS")) {
            return ContainerType.OGG
        }
        if (matches(header, size, 0, "fLaC")) {
            return ContainerType.FLAC
        }
        if (matches(header, size, 0, "FLV") && (header[3].toInt() and 0xFF) == 1) {
            return ContainerType.FLV
        }
        if (matches(header, size, 0, "#!AMR")) {
            return ContainerType.AMR
        }
        if (matches(header, size, 0, "MThd")) {
            return ContainerType.MIDI
        }
        if (matches(header, size, 0, ".RMF")) {
            return ContainerType.REALMEDIA
        }
        if (isEbml(header)) {
            return if (containsAscii(header, size, "webm")) ContainerType.WEBM else ContainerType.MKV
        }
        if (size >= 8 && matches(header, size, 4, "ftyp")) {
            val brand = ascii(header, 8, 4, size)
            return when {
                brand == "qt  " -> ContainerType.MOV
                brand.startsWith("3gp") || brand.startsWith("3g2") -> ContainerType.THREE_GP
                else -> ContainerType.MP4
            }
        }
        if (isAsf(header, size)) {
            return ContainerType.ASF
        }
        if (matches(header, size, 0, "ID3")) {
            return ContainerType.MP3
        }
        if ((header[0].toInt() and 0xFF) == 0xFF) {
            val b1 = header[1].toInt() and 0xFF
            if ((b1 and 0xE0) == 0xE0) {
                return if ((b1 and 0x06) == 0x00) ContainerType.AAC_ADTS else ContainerType.MP3
            }
        }
        if ((header[0].toInt() and 0xFF) == 0x47 &&
            (size < 189 || (header[188].toInt() and 0xFF) == 0x47)) {
            return ContainerType.MPEG_TS
        }
        if ((header[0].toInt() and 0xFF) == 0x00 &&
            (header[1].toInt() and 0xFF) == 0x00 &&
            (header[2].toInt() and 0xFF) == 0x01 &&
            (header[3].toInt() and 0xFF) == 0xBA) {
            return ContainerType.MPEG_PS
        }
        return ContainerType.UNKNOWN
    }

    private fun matches(header: ByteArray, size: Int, offset: Int, text: String): Boolean {
        if (offset + text.length > size) {
            return false
        }
        for (i in text.indices) {
            if ((header[offset + i].toInt() and 0xFF) != text[i].code) {
                return false
            }
        }
        return true
    }

    private fun ascii(header: ByteArray, offset: Int, count: Int, size: Int): String {
        if (offset + count > size) {
            return ""
        }
        val chars = CharArray(count)
        for (i in 0 until count) {
            chars[i] = (header[offset + i].toInt() and 0xFF).toChar()
        }
        return String(chars)
    }

    private fun containsAscii(header: ByteArray, size: Int, text: String): Boolean {
        if (size < text.length) {
            return false
        }
        for (start in 0..(size - text.length)) {
            if (matches(header, size, start, text)) {
                return true
            }
        }
        return false
    }

    private fun isEbml(header: ByteArray): Boolean =
        (header[0].toInt() and 0xFF) == 0x1A &&
            (header[1].toInt() and 0xFF) == 0x45 &&
            (header[2].toInt() and 0xFF) == 0xDF &&
            (header[3].toInt() and 0xFF) == 0xA3

    private fun isAsf(header: ByteArray, size: Int): Boolean {
        val guid = intArrayOf(
            0x30, 0x26, 0xB2, 0x75, 0x8E, 0x66, 0xCF, 0x11,
            0xA6, 0xD9, 0x00, 0xAA, 0x00, 0x62, 0xCE, 0x6C,
        )
        if (size < guid.size) {
            return false
        }
        for (i in guid.indices) {
            if ((header[i].toInt() and 0xFF) != guid[i]) {
                return false
            }
        }
        return true
    }
}
