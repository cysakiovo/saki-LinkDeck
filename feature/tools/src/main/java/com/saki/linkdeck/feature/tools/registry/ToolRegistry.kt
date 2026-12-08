// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.registry

import java.util.ServiceLoader

/**
 * 一组工具的提供者。
 *
 * 实现类必须有公开无参构造，并在
 * feature/tools/src/main/resources/META-INF/services/com.saki.linkdeck.feature.tools.registry.ToolProvider
 * 里逐行登记全限定类名，这样各工具包互不引用也能被 ToolRegistry 发现。
 */
interface ToolProvider {
    fun entries(): List<ToolEntry>
}

/** 用 ServiceLoader 汇总所有 ToolProvider；按分组、再按标题排序，ID 去重。 */
object ToolRegistry {
    fun all(): List<ToolEntry> =
        ServiceLoader.load(ToolProvider::class.java, ToolRegistry::class.java.classLoader)
            .flatMap { it.entries() }
            .distinctBy { it.id }
            .sortedWith(compareBy({ it.group.ordinal }, { it.title }))
}
