// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class MeCacheManagerTest {
    private fun tempDir(): File = Files.createTempDirectory("m6-cache-test").toFile()

    @Test
    fun directorySizeCountsNestedFiles() {
        val root = tempDir()
        try {
            val nested = File(root, "a/b")
            assertTrue(nested.mkdirs())
            File(root, "top.bin").writeBytes(ByteArray(100))
            File(nested, "inner.bin").writeBytes(ByteArray(50))
            assertEquals(150L, MeCacheManager.directorySize(root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun directorySizeOfMissingIsZero() {
        assertEquals(0L, MeCacheManager.directorySize(null))
        assertEquals(0L, MeCacheManager.directorySize(File(tempDir(), "nope")))
    }

    @Test
    fun deleteContentsFreesChildrenButKeepsRoot() {
        val root = tempDir()
        try {
            val nested = File(root, "a")
            assertTrue(nested.mkdirs())
            File(nested, "inner.bin").writeBytes(ByteArray(30))
            File(root, "top.bin").writeBytes(ByteArray(20))
            assertEquals(50L, MeCacheManager.deleteContents(root))
            assertTrue(root.exists())
            assertEquals(0L, MeCacheManager.directorySize(root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun deleteContentsOfSingleFile() {
        val root = tempDir()
        try {
            val file = File(root, "one.bin")
            file.writeBytes(ByteArray(10))
            assertEquals(10L, MeCacheManager.deleteContents(file))
            assertFalse(file.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun formatBytesUsesHumanUnits() {
        assertEquals("0 B", MeCacheManager.formatBytes(0L))
        assertEquals("1023 B", MeCacheManager.formatBytes(1023L))
        assertEquals("1.0 KB", MeCacheManager.formatBytes(1024L))
        assertEquals("1.5 KB", MeCacheManager.formatBytes(1536L))
        assertEquals("1.0 MB", MeCacheManager.formatBytes(1024L * 1024L))
    }
}
