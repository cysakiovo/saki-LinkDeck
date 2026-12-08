package com.example.kernelsustyleuikit

import android.content.Context
import android.util.Log
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

/**
 * spike V1：验证 Chaquopy 运行时能否启动、能否 import yt-dlp。
 * 只记录日志，不抛出异常，不影响应用启动。
 */
object ChaquopySpike {

    private const val TAG = "ChaquopySpike"

    fun run(context: Context): String {
        return try {
            if (!Python.isStarted()) {
                Python.start(AndroidPlatform(context.applicationContext))
            }
            val result = Python.getInstance()
                .getModule("spike_probe")
                .callAttr("probe")
                .toString()
            Log.i(TAG, "probe result: " + result)
            result
        } catch (t: Throwable) {
            val message = "Chaquopy spike failed: " + t.javaClass.name + ": " + t.message
            Log.e(TAG, message, t)
            message
        }
    }
}
