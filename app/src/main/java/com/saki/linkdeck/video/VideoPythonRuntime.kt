// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 Python 运行时启动）
package com.saki.linkdeck.video

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

/** Chaquopy 运行时只启动一次；重复调用安全。 */
object VideoPythonRuntime {
    @Volatile
    private var started = false

    fun start(context: Context) {
        if (started) return
        synchronized(this) {
            if (started) return
            runCatching { Python.start(AndroidPlatform(context.applicationContext)) }
                .onSuccess { started = true }
                .onFailure {
                    if (runCatching { Python.getInstance() }.isSuccess) started = true
                }
        }
    }
}
