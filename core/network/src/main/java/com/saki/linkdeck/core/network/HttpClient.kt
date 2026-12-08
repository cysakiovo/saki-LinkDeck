// Modified by saki-LinkDeck, 2026-12-08: 新增（从 TemplateApplication 拆出）
package com.saki.linkdeck.core.network

import com.saki.linkdeck.core.common.BuildConfig
import com.saki.linkdeck.core.common.templateApp
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.Locale

object HttpClient {

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cache(Cache(File(templateApp.cacheDir, "okhttp"), 10 * 1024 * 1024))
            .addInterceptor { block ->
                block.proceed(
                    block.request().newBuilder()
                        .header("User-Agent", "saki-LinkDeck/${BuildConfig.APP_VERSION_CODE}")
                        .header("Accept-Language", Locale.getDefault().toLanguageTag())
                        .build()
                )
            }
            .build()
    }
}
