// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频内核服务定位器）
package com.saki.linkdeck.core.common.video

import android.content.Context

/** 前台服务宿主：由 :app 实现，:feature:video 不直接依赖服务类。 */
interface VideoServiceHost {
    fun start()
    fun stop()
}

/** 打开/分享已下载文件：由 :app 实现（需要 FileProvider）。 */
interface VideoFileOpener {
    fun open(context: Context, path: String): Boolean
    fun share(context: Context, path: String): Boolean
}

/** Application 启动时注册实现，:feature:video 只通过这里取接口。 */
object VideoEngineLocator {
    @Volatile
    private var engineRef: VideoEngine? = null

    @Volatile
    private var mergerRef: VideoMerger? = null

    @Volatile
    private var serviceHostRef: VideoServiceHost? = null

    @Volatile
    private var fileOpenerRef: VideoFileOpener? = null

    fun install(engine: VideoEngine, merger: VideoMerger) {
        engineRef = engine
        mergerRef = merger
    }

    fun installServiceHost(host: VideoServiceHost) {
        serviceHostRef = host
    }

    fun installFileOpener(opener: VideoFileOpener) {
        fileOpenerRef = opener
    }

    fun engine(): VideoEngine? = engineRef
    fun merger(): VideoMerger? = mergerRef
    fun serviceHost(): VideoServiceHost? = serviceHostRef
    fun fileOpener(): VideoFileOpener? = fileOpenerRef
}
