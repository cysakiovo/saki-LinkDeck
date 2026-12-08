// Modified by saki-LinkDeck, 2026-12-08: 新增（从 TemplateApplication 拆出）
package com.saki.linkdeck.core.common

import android.content.pm.ApplicationInfo

object BackInvokedCompat {

    fun setEnableOnBackInvokedCallback(appInfo: ApplicationInfo, enable: Boolean) {
        runCatching {
            val applicationInfoClass = ApplicationInfo::class.java
            val method = applicationInfoClass.getDeclaredMethod(
                "setEnableOnBackInvokedCallback",
                Boolean::class.javaPrimitiveType,
            )
            method.isAccessible = true
            method.invoke(appInfo, enable)
        }
    }
}
