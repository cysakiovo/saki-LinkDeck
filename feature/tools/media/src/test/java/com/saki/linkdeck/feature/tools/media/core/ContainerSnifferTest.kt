// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerSnifferTest {

    private fun ascii(text: String): ByteArray = ByteArray(text.length) { text[it].code.toByte() }

    private fun join(vararg parts: ByteArray): ByteArray {
        val total = parts.sumOf { it.size }
        val out = ByteArray(total)
        var offset = 0
        for (part in parts) {
            part.copyInto(out, offset)
            offset += part.size
        }
        return out
    }

    private fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

    private fun mp4Like(brand: String): ByteArray =
        join(bytes(0x00, 0x00, 0x00, 0x20), ascii("ftyp"), ascii(brand))

    @Test
    fun mp4Family() {
        assertEquals(ContainerType.MP4, ContainerSniffer.sniff(mp4Like("isom")))
        assertEquals(ContainerType.MOV, ContainerSniffer.sniff(mp4Like("qt  ")))
        assertEquals(ContainerType.THREE_GP, ContainerSniffer.sniff(mp4Like("3gp4")))
        assertEquals(ContainerType.THREE_GP, ContainerSniffer.sniff(mp4Like("3g2a")))
    }

    @Test
    fun riffFamily() {
        assertEquals(ContainerType.WAV, ContainerSniffer.sniff(join(ascii("RIFF"), bytes(0, 0, 0, 0), ascii("WAVE"))))
        assertEquals(ContainerType.AVI, ContainerSniffer.sniff(join(ascii("RIFF"), bytes(0, 0, 0, 0), ascii("AVI "))))
        assertFalse(ContainerType.AVI.media3Supported)
        assertTrue(ContainerType.WAV.media3Supported)
    }

    @Test
    fun ebmlFamily() {
        val magic = bytes(0x1A, 0x45, 0xDF, 0xA3)
        assertEquals(ContainerType.MKV, ContainerSniffer.sniff(join(magic, ascii("matroska"))))
        assertEquals(ContainerType.WEBM, ContainerSniffer.sniff(join(magic, ascii("webm"))))
    }

    @Test
    fun simpleMagicNumbers() {
        assertEquals(ContainerType.OGG, ContainerSniffer.sniff(ascii("OggS")))
        assertEquals(ContainerType.FLAC, ContainerSniffer.sniff(ascii("fLaC")))
        assertEquals(ContainerType.FLV, ContainerSniffer.sniff(bytes(0x46, 0x4C, 0x56, 0x01)))
        assertEquals(ContainerType.AMR, ContainerSniffer.sniff(ascii("#!AMR")))
        assertEquals(ContainerType.MIDI, ContainerSniffer.sniff(ascii("MThd")))
        assertEquals(ContainerType.REALMEDIA, ContainerSniffer.sniff(ascii(".RMF")))
        assertEquals(ContainerType.MP3, ContainerSniffer.sniff(join(ascii("ID3"), bytes(0x03, 0x00, 0x00, 0x00, 0x00, 0x00, 0x0A))))
        assertEquals(ContainerType.UNKNOWN, ContainerSniffer.sniff(ascii("ID3")))
    }

    @Test
    fun mpegFamilies() {
        assertEquals(ContainerType.MPEG_TS, ContainerSniffer.sniff(bytes(0x47, 0x40, 0x00, 0x10)))
        assertEquals(ContainerType.MPEG_PS, ContainerSniffer.sniff(bytes(0x00, 0x00, 0x01, 0xBA)))
        assertEquals(ContainerType.AAC_ADTS, ContainerSniffer.sniff(bytes(0xFF, 0xF1, 0x50, 0x80)))
        assertEquals(ContainerType.MP3, ContainerSniffer.sniff(bytes(0xFF, 0xFB, 0x90, 0x00)))
    }

    @Test
    fun unknownHeaders() {
        assertEquals(ContainerType.UNKNOWN, ContainerSniffer.sniff(bytes(0x01, 0x02)))
        assertEquals(ContainerType.UNKNOWN, ContainerSniffer.sniff(ascii("not-a-media-file")))
        assertFalse(ContainerType.UNKNOWN.media3Supported)
    }

    @Test
    fun readHeaderRespectsLimit() {
        val stream = ByteArrayInputStream(ascii("0123456789"))
        val header = ContainerSniffer.readHeader(stream, 4)
        assertEquals(4, header.size)
        assertEquals("0123", String(header))
    }
}
