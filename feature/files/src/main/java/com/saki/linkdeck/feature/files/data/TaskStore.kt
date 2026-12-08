// Modified by saki-LinkDeck, 2026-12-08: M3 任务 JSON 持久化（ADR-003 §3.1，Room 推迟）
package com.saki.linkdeck.feature.files.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File

/** 私有目录里的任务日志：每个任务一个 JSON，写入走临时文件 + rename。 */
class TaskStore(private val dir: File) {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    private fun fileOf(id: String): File = File(dir, id + ".json")

    suspend fun loadAll(): List<DownloadTask> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val out = ArrayList<DownloadTask>()
            val files = dir.listFiles()
            if (files != null) {
                for (f in files) {
                    if (!f.name.endsWith(".json")) continue
                    val text = runCatching { f.readText(Charsets.UTF_8) }.getOrNull()
                    val task = decode(text)
                    if (task != null) out.add(task)
                }
            }
            out.sortedBy { it.createdAt }
        }
    }

    suspend fun load(id: String): DownloadTask? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val f = fileOf(id)
            if (!f.isFile) {
                null
            } else {
                decode(runCatching { f.readText(Charsets.UTF_8) }.getOrNull())
            }
        }
    }

    suspend fun save(task: DownloadTask): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            dir.mkdirs()
            val tmp = File(dir, task.id + ".tmp")
            tmp.writeText(encode(task), Charsets.UTF_8)
            val target = fileOf(task.id)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    suspend fun delete(id: String): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            val f = fileOf(id)
            if (f.exists()) f.delete()
            Unit
        }
    }

    private fun encode(task: DownloadTask): String {
        val obj = buildJsonObject {
            put("id", task.id)
            put("providerId", task.providerId)
            put("providerName", task.providerName)
            put("link", task.link)
            put("passcode", task.passcode)
            put("nodeId", task.nodeId)
            put("nodeName", task.nodeName)
            put("nodeSize", task.nodeSize)
            put(
                "nodeMeta",
                buildJsonObject {
                    for ((metaKey, metaValue) in task.nodeMeta) put(metaKey, metaValue)
                },
            )
            put("state", task.state.name)
            put("partPath", task.partPath)
            put("totalSize", task.totalSize)
            put("supportsRange", task.supportsRange)
            put("createdAt", task.createdAt)
            put("updatedAt", task.updatedAt)
            put("errorCode", task.errorCode)
            put("errorMessage", task.errorMessage)
            put("finalUri", task.finalUri)
            put("finalName", task.finalName)
            put("checksumKind", task.checksumKind)
            put("checksumValue", task.checksumValue)
            put("checksumConditional", task.checksumConditional)
            put(
                "segments",
                buildJsonArray {
                    for (seg in task.segments) {
                        add(
                            buildJsonObject {
                                put("index", seg.index)
                                put("start", seg.start)
                                put("end", seg.end)
                                put("downloaded", seg.downloaded)
                                put("done", seg.done)
                            },
                        )
                    }
                },
            )
        }
        return obj.toString()
    }

    private fun decode(text: String?): DownloadTask? {
        if (text.isNullOrBlank()) return null
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val id = o.str("id") ?: return null
            val segments = ArrayList<SegmentState>()
            val raw = o["segments"] as? JsonArray
            if (raw != null) {
                for (element in raw) {
                    val seg = element as? JsonObject ?: continue
                    segments.add(
                        SegmentState(
                            index = seg.int("index"),
                            start = seg.lng("start"),
                            end = seg.lng("end"),
                            downloaded = seg.lng("downloaded"),
                            done = seg.bool("done"),
                        ),
                    )
                }
            }
            DownloadTask(
                id = id,
                providerId = o.str("providerId") ?: "direct-http",
                providerName = o.str("providerName") ?: "",
                link = o.str("link") ?: return null,
                passcode = o.str("passcode"),
                nodeId = o.str("nodeId") ?: return null,
                nodeName = o.str("nodeName") ?: "download.bin",
                nodeSize = o.lng("nodeSize"),
                nodeMeta = run {
                    val meta = o["nodeMeta"] as? JsonObject
                    val out = LinkedHashMap<String, String>()
                    if (meta != null) {
                        for ((metaKey, metaValue) in meta) {
                            val text = (metaValue as? JsonPrimitive)?.contentOrNull
                            if (text != null) out[metaKey] = text
                        }
                    }
                    out
                },
                state = runCatching { TaskState.valueOf(o.str("state") ?: "QUEUED") }.getOrDefault(TaskState.QUEUED),
                partPath = o.str("partPath") ?: "",
                totalSize = o.lng("totalSize"),
                supportsRange = o.bool("supportsRange"),
                segments = segments,
                createdAt = o.lng("createdAt"),
                updatedAt = o.lng("updatedAt"),
                errorCode = o.str("errorCode"),
                errorMessage = o.str("errorMessage"),
                finalUri = o.str("finalUri"),
                finalName = o.str("finalName"),
                checksumKind = o.str("checksumKind"),
                checksumValue = o.str("checksumValue"),
                checksumConditional = (o["checksumConditional"] as? JsonPrimitive)?.booleanOrNull ?: true,
            )
        } catch (e: Exception) {
            null
        }
    }
}

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.lng(key: String): Long = (this[key] as? JsonPrimitive)?.longOrNull ?: 0L

private fun JsonObject.int(key: String): Int = (this[key] as? JsonPrimitive)?.intOrNull ?: 0

private fun JsonObject.bool(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull ?: false
