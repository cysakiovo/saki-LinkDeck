// Modified by saki-LinkDeck, 2026-12-08: M3 文件/网盘 Provider 标识
package com.saki.linkdeck.feature.files.provider

/** Provider 稳定标识，用于注册表、任务持久化与 UI 分组。 */
data class ProviderId(val value: String) {
    override fun toString(): String = value

    companion object {
        val DIRECT_HTTP = ProviderId("direct-http")
        val MEGA = ProviderId("mega")
        val PAN123 = ProviderId("pan123")
        val BAIDU = ProviderId("baidu")
        val QUARK = ProviderId("quark")
    }
}
