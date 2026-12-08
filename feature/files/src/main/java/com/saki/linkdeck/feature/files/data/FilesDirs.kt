// Modified by saki-LinkDeck, 2026-12-08: M3 私有目录与单例（ADR-003 §3.6）
package com.saki.linkdeck.feature.files.data

import android.content.Context
import com.saki.linkdeck.feature.files.data.fs.FileSystemGateway
import java.io.File

/** 下载相关的私有目录：任务 JSON 与 .part 临时文件都放这里，绝不进公共目录。 */
object FilesDirs {

    fun tasksDir(context: Context): File {
        val dir = File(context.filesDir, "downloads/tasks")
        if (!dir.isDirectory) dir.mkdirs()
        return dir
    }

    fun partsDir(context: Context): File {
        val dir = File(context.filesDir, "downloads/parts")
        if (!dir.isDirectory) dir.mkdirs()
        return dir
    }
}

/** 进程内单例：Worker 与 UI 共用同一个 TaskStore / FileSystemGateway。 */
object FilesRepository {

    @Volatile
    private var storeRef: TaskStore? = null

    fun store(context: Context): TaskStore {
        val existing = storeRef
        if (existing != null) return existing
        val created = TaskStore(FilesDirs.tasksDir(context.applicationContext))
        storeRef = created
        return created
    }

    fun gateway(context: Context): FileSystemGateway = FileSystemGateway(context.applicationContext)
}
