// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.promotion

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.saki.linkdeck.ui.screen.me.MeListItem
import com.saki.linkdeck.ui.screen.me.MeSection

data class PromotionItem(
    val id: String,
    val title: String,
    val description: String,
    val url: String,
    val sourceNote: String,
)

/**
 * C01 联盟推广位的数据源。
 *
 * 链接与文案复用旧版 saki-VideoCut 工具页（用户拍板 2026-12-08），原始出处：
 * app/src/main/java/com/saki/videocut/ui/ToolsScreen.kt:66-115 与
 * app/src/main/res/values/strings_tools.xml。
 * 三条都是带推广参数的邀请链接，点击后在浏览器打开第三方网站；
 * 应用不对这些网站的内容与服务负责（见免责声明 v2 第 8 条）。
 */
object PromotionRepository {
    val items: List<PromotionItem> = listOf(
        PromotionItem(
            id = "ginka",
            title = "GINKA API",
            description = "AI 模型中转站 · 按分组计价\n" +
                "我自己拿它跑 Claude Code 和 Codex，分组倍率低至 ×0.05；累计充到 30 元之后，每天还能跟着瓜分一大笔 token。\n" +
                "海外渠道 ✓ · 26 个模型 / 7 家厂商 · 倍率低至 ×0.05 · 充 30 元后每天瓜分 token",
            url = "https://api.ginka.asia/sign-up?aff=pyus",
            sourceNote = "推广链接（邀请参数 aff=pyus），来源：旧版 saki-VideoCut 工具页",
        ),
        PromotionItem(
            id = "yyssr",
            title = "瑶瑶领先",
            description = "入门级梯子 · 我自己拿它刷外网视频\n" +
                "我自己用下来 9.9 元就有 380G 每月，电脑安卓苹果鸿蒙都能装、订阅一键导入；就是 IP 不太干净，适合刷外网视频，登录账号容易撞风控。\n" +
                "仅国内线路 · 9.9 元 / 380G 每月 · 电脑安卓苹果鸿蒙 · 适合刷外网视频",
            url = "https://lpmc20.yyssr.net/auth/register?code=41b889d221",
            sourceNote = "推广链接（邀请参数 code=41b889d221），来源：旧版 saki-VideoCut 工具页",
        ),
        PromotionItem(
            id = "yzt",
            title = "柚子兔网络",
            description = "进阶级梯子 · 多协议 + 全球节点\n" +
                "我自己用下来是专线加家宽节点，IP 干净，16 元 100G 日常够用；挂着 Claude 这类账号没被封过。\n" +
                "海外渠道 ✓ · 16 元 / 100G 每月 · 家宽节点 · IP 干净 · 挂 Claude 稳",
            url = "https://yzt.moe/register?code=L7kXLRTb",
            sourceNote = "推广链接（邀请参数 code=L7kXLRTb），来源：旧版 saki-VideoCut 工具页",
        ),
    )

    fun hasItems(): Boolean = items.isNotEmpty()
}

/**
 * 推广位列表组件：空列表时不渲染。
 * onOpen 缺省时用系统浏览器打开链接。
 */
@Composable
fun PromotionSection(
    title: String = "推荐 · 推广链接",
    onOpen: ((PromotionItem) -> Unit)? = null,
) {
    val items = PromotionRepository.items
    if (items.isEmpty()) return
    val context = LocalContext.current
    val open: (PromotionItem) -> Unit = onOpen ?: { item ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
        }
    }
    val rows: List<@Composable () -> Unit> = items.map { item ->
        val row: @Composable () -> Unit = {
            MeListItem(
                title = item.title,
                summary = item.description,
                onClick = { open(item) },
            )
        }
        row
    }
    MeSection(title = title, items = rows)
}
