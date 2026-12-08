// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（临时目录，不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.data.DownloadTask
import com.saki.linkdeck.feature.files.data.SegmentState
import com.saki.linkdeck.feature.files.data.TaskState
import com.saki.linkdeck.feature.files.data.TaskStore
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TaskStoreTest {

    private fun task(id: String) = DownloadTask(
        id = id,
        providerId = "mega",
        providerName = "Mega",
        link = "https://mega.nz/file/ABCDEFGH#abcdefghij",
        passcode = null,
        nodeId = "ABCDEFGH",
        nodeName = "notes.txt",
        nodeSize = 4099L,
        nodeMeta = mapOf("kind" to "file", "key" to "abcdefghij", "handle" to "ABCDEFGH"),
        state = TaskState.RUNNING,
        partPath = "/data/user/0/app/files/downloads/parts/notes.txt.part",
        totalSize = 4099L,
        supportsRange = true,
        segments = listOf(
            SegmentState(0, 0L, 2048L, 100L, false),
            SegmentState(1, 2049L, 4098L, 0L, false)
        ),
        createdAt = 1L,
        updatedAt = 2L,
        errorCode = null,
        errorMessage = null,
        finalUri = null,
        finalName = null,
        checksumKind = "MEGA_MAC",
        checksumValue = "AAAAAAAAAAA",
        checksumConditional = false
    )

    @Test
    fun roundTripsTaskWithSegmentsAndNodeMeta() {
        runBlocking {
            val dir = Files.createTempDirectory("m3-tasks").toFile()
            val store = TaskStore(dir)
            val original = task("t1")
            store.save(original)

            val loaded = store.load("t1")
            assertNotNull(loaded)
            assertEquals(original, loaded)
            assertEquals(
                mapOf("kind" to "file", "key" to "abcdefghij", "handle" to "ABCDEFGH"),
                loaded!!.nodeMeta
            )
            assertEquals(2, loaded.segments.size)
            assertEquals(100L, loaded.segments[0].downloaded)
            assertEquals(TaskState.RUNNING, loaded.state)
            assertEquals("MEGA_MAC", loaded.checksumKind)

            assertEquals(1, store.loadAll().size)
            store.delete("t1")
            assertNull(store.load("t1"))
            dir.deleteRecursively()
        }
    }

    @Test
    fun loadAllReturnsEverySavedTask() {
        runBlocking {
            val dir = Files.createTempDirectory("m3-tasks-many").toFile()
            val store = TaskStore(dir)
            store.save(task("a"))
            store.save(
                task("b").copy(
                    state = TaskState.COMPLETED,
                    finalUri = "content://media/external/downloads/1",
                    finalName = "notes.txt"
                )
            )
            val all = store.loadAll()
            assertEquals(2, all.size)
            assertEquals(setOf("a", "b"), all.map { it.id }.toSet())
            dir.deleteRecursively()
        }
    }

    @Test
    fun corruptJsonIsIgnored() {
        runBlocking {
            val dir = Files.createTempDirectory("m3-tasks-bad").toFile()
            File(dir, "bad.json").writeText("{ this is not json")
            val store = TaskStore(dir)
            assertNull(store.load("bad"))
            assertEquals(0, store.loadAll().size)
            dir.deleteRecursively()
        }
    }
}
