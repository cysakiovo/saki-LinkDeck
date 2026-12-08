// Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频 Tab 联网判断）
package com.saki.linkdeck.core.common.video

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

object VideoNetwork {

    fun isConnected(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
