// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.content.Context
import com.saki.linkdeck.enhance.EnhanceNative
import java.io.File

/**
 * 模型落盘位置：context.filesDir/models/<subdir>/。权重永不随 APK 分发。
 */
object ModelStore {

    const val ROOT_NAME = "models"

    fun root(context: Context): File {
        val dir = File(context.filesDir, ROOT_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun modelDir(root: File, subdir: String): File = File(root, subdir)

    /** 每个模型的 param / bin 文件名。 */
    fun fileNames(subdir: String): Pair<String, String> =
        if (subdir == EnhanceNative.RIFE_SUBDIR) {
            "flownet.param" to "flownet.bin"
        } else {
            "model.param" to "model.bin"
        }

    fun modelFilesReady(root: File, subdir: String): Boolean {
        val dir = modelDir(root, subdir)
        if (!dir.isDirectory) return false
        val names = fileNames(subdir)
        return isNonEmpty(File(dir, names.first)) && isNonEmpty(File(dir, names.second))
    }

    /**
     * 交给原生层的模型目录候选：先根目录（历史布局），再子目录。
     * 只有子目录里文件齐全时才会追加子目录。
     */
    fun nativeModelDirCandidates(root: File, subdir: String): List<String> {
        val out = ArrayList<String>(2)
        out.add(root.absolutePath)
        if (modelFilesReady(root, subdir)) out.add(modelDir(root, subdir).absolutePath)
        return out
    }

    fun installedBytes(root: File, subdir: String): Long {
        val dir = modelDir(root, subdir)
        if (!dir.isDirectory) return 0L
        var sum = 0L
        val names = fileNames(subdir)
        val param = File(dir, names.first)
        val bin = File(dir, names.second)
        if (param.isFile) sum += param.length()
        if (bin.isFile) sum += bin.length()
        return sum
    }

    fun deleteModel(root: File, subdir: String): Boolean {
        val dir = modelDir(root, subdir)
        if (!dir.exists()) return true
        return dir.deleteRecursively()
    }

    private fun isNonEmpty(file: File): Boolean = file.isFile && file.length() > 0L
}
