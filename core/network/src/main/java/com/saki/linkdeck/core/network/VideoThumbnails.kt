// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频封面缩略图）
package com.saki.linkdeck.core.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

/** 缩略图加载：走统一 OkHttp 客户端，带小容量内存缓存，失败返回 null。 */
object VideoThumbnails {

    private val cache = LruCache<String, Bitmap>(32)

    suspend fun load(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        cache.get(url)?.let { cached -> return@withContext cached }
        val request = Request.Builder().url(url).build()
        try {
            HttpClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bytes = response.body?.bytes() ?: return@withContext null
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                cache.put(url, bitmap)
                bitmap
            }
        } catch (error: IOException) {
            null
        }
    }
}
