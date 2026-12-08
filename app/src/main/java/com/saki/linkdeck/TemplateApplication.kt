// Modified by saki-LinkDeck, 2026-12-08: renamed package
package com.saki.linkdeck

import android.app.Application
import android.os.Build
import android.os.UserManager
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.saki.linkdeck.core.common.BackInvokedCompat
import com.saki.linkdeck.core.common.templateApp
import org.lsposed.hiddenapibypass.HiddenApiBypass
import com.saki.linkdeck.core.common.video.VideoDownloadManager
import com.saki.linkdeck.core.common.video.VideoEngineLocator
import com.saki.linkdeck.video.ChaquopyVideoEngine
import com.saki.linkdeck.video.Media3VideoMerger
import com.saki.linkdeck.video.VideoFileOpenerImpl
import com.saki.linkdeck.video.VideoPythonRuntime
import com.saki.linkdeck.video.VideoServiceHostImpl

class TemplateApplication : Application(), ViewModelStoreOwner {

    private val appViewModelStore by lazy { ViewModelStore() }

    private fun isUserUnlocked(): Boolean =
        getSystemService(UserManager::class.java)?.isUserUnlocked == true

    override fun onCreate() {
        super.onCreate()
        templateApp = this
        VideoDownloadManager.install(this)
        VideoEngineLocator.install(ChaquopyVideoEngine(this), Media3VideoMerger(this))
        VideoEngineLocator.installServiceHost(VideoServiceHostImpl(this))
        VideoEngineLocator.installFileOpener(VideoFileOpenerImpl())
        VideoPythonRuntime.start(this)

        if (!isUserUnlocked()) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val prefs = this.getSharedPreferences("settings", MODE_PRIVATE)
            val enable = prefs.getBoolean("enable_predictive_back", true)
            HiddenApiBypass.addHiddenApiExemptions("Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback")
            BackInvokedCompat.setEnableOnBackInvokedCallback(applicationInfo, enable)
        }
    }

    override val viewModelStore: ViewModelStore
        get() = appViewModelStore
}
