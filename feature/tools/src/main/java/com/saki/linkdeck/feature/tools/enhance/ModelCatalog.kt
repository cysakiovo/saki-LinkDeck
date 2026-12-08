// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.enhance

import android.content.Context
import com.saki.linkdeck.enhance.EnhanceNative
import org.json.JSONObject

class ModelCatalogException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * 模型清单：从 assets/enhance_models.json 读取（只含元数据，不含权重）。
 */
object ModelCatalog {

    const val ASSET_NAME = "enhance_models.json"

    data class ModelFile(
        val name: String,
        val url: String,
        val fallbackUrls: List<String>,
        val sha256: String,
        val sizeBytes: Long
    )

    data class Model(
        val id: String,
        val subdir: String,
        val title: String,
        val kind: Int,
        val files: List<ModelFile>,
        val licenseSpdx: String,
        val licenseUrl: String,
        val sourceUrl: String,
        val licenseVerified: Boolean,
        val licenseNote: String,
        val placeholder: Boolean
    ) {
        val totalBytes: Long get() = files.sumOf { it.sizeBytes }

        fun allUrls(file: ModelFile): List<String> = listOf(file.url) + file.fallbackUrls
    }

    @Volatile
    private var cache: List<Model>? = null

    fun load(context: Context): List<Model> {
        cache?.let { return it }
        val text = try {
            context.assets.open(ASSET_NAME).use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (t: Throwable) {
            throw ModelCatalogException("模型清单读取失败：" + (t.message ?: t.javaClass.simpleName), t)
        }
        val parsed = parse(text)
        cache = parsed
        return parsed
    }

    fun find(context: Context, subdir: String): Model? = load(context).firstOrNull { it.subdir == subdir }

    fun parse(text: String): List<Model> {
        val root = try {
            JSONObject(text)
        } catch (t: Throwable) {
            throw ModelCatalogException("模型清单不是合法 JSON", t)
        }
        val arr = root.optJSONArray("models") ?: throw ModelCatalogException("模型清单缺少 models 数组")
        val out = ArrayList<Model>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val subdir = o.optString("subdir")
            if (id.isEmpty() || subdir.isEmpty()) continue
            val filesArr = o.optJSONArray("files") ?: continue
            val files = ArrayList<ModelFile>(filesArr.length())
            for (j in 0 until filesArr.length()) {
                val f = filesArr.optJSONObject(j) ?: continue
                val name = f.optString("name")
                val url = f.optString("url")
                val sha = f.optString("sha256")
                if (name.isEmpty() || url.isEmpty() || sha.isEmpty()) continue
                val fallback = ArrayList<String>()
                val fbArr = f.optJSONArray("fallbackUrls")
                if (fbArr != null) {
                    for (k in 0 until fbArr.length()) {
                        val u = fbArr.optString(k)
                        if (u.isNotEmpty()) fallback.add(u)
                    }
                }
                files.add(ModelFile(name, url, fallback, sha.lowercase(), f.optLong("sizeBytes", 0L)))
            }
            if (files.isEmpty()) continue
            out.add(
                Model(
                    id = id,
                    subdir = subdir,
                    title = o.optString("title", id),
                    kind = kindFor(subdir),
                    files = files,
                    licenseSpdx = o.optString("licenseSpdx", "NOASSERTION"),
                    licenseUrl = o.optString("licenseUrl"),
                    sourceUrl = o.optString("sourceUrl"),
                    licenseVerified = o.optBoolean("licenseVerified", false),
                    licenseNote = o.optString("licenseNote"),
                    placeholder = o.optBoolean("placeholder", false)
                )
            )
        }
        return out
    }

    private fun kindFor(subdir: String): Int =
        if (subdir == EnhanceNative.RIFE_SUBDIR) EnhanceNative.KIND_RIFE else EnhanceNative.KIND_UPSCALE
}
