# 待决问题与已做决定

> 记录 M0 阶段发现但没有擅自决定的问题，以及已经执行的决定（供 M1+ 追溯）。
> 更新日期：2026-12-08

## 一、已做决定（已落地，供追溯）

| 事项 | 决定 | 理由 |
|---|---|---|
| kit 首页模板 | 删除 `ui/screen/home/**`（HomeScreen / HomeMaterial / HomeMiuix / HomeUiState / HomeUtils）、`ui/viewmodel/HomeViewModel.kt`、`ui/viewmodel/SearchViewModelHelper.kt`，以及 `test/ui/screen/home/**`、`androidTest/ui/screen/home/**` | 这些页面是 KernelSU 模板的权限模板 / 更新卡片，与 LinkDeck 无关；M0 底栏已不含首页；`SearchViewModelHelper` 的三个顶层函数（`launchSearchQueryCollector` / `searchLoadingStatusFor` / `searchResultStatusFor`）全仓无引用 |
| `ui/util/LogEvent.kt` | 保留（放在 `:core:ui`），只删掉对已删除 `home.getAppVersion` 的依赖 | `getBugreportFile` 被 `SendLogDialog.kt` 与 `SendLogBottomSheet.kt` 引用（阶段2 第 3 轮 CI 因删掉它而编译失败）；版本信息改用 `com.saki.linkdeck.core.common.BuildConfig.APP_VERSION_NAME/APP_VERSION_CODE`，bugreport 文件名前缀改为 `saki-LinkDeck_bugreport_` |
| `LocalMainPagerState` | 从 `app` 的 `ui/MainActivity.kt` 移到 `:core:ui` 的 `ui/component/bottombar/LocalMainPagerState.kt` | 四个底栏组件（`BottomBarMaterial` / `BottomBarMiuix` / `NavigationRailMaterial` / `NavigationRailMiuix`）在 `:core:ui`，不能反向依赖 `:app`（阶段2 第 3 轮 CI 的另一类编译错误） |
| `:core:theme` | 独立成模块（namespace `com.saki.linkdeck.core.theme`），不并入 `:core:ui` | 按 lead 指令与 `docs/ADR-theme-background.md` 第 7 节；M1 要在此放 ThemeState / GlassParams / ThemeRepository |
| 主题旧键 | 保留 `color_mode` / `key_color` / `color_style` / `color_spec` / `enable_blur` / `miuix_monet`，一个都没删 | M1 要做 v0→v1 映射，删了会丢用户设置 |
| 版本目录 | `gradle/libs.versions.toml` 只新增 `agp-library` 插件别名，其余条目未动；技术基线版本全部未降级 | 计划书硬约束 |
| 修改说明 | 5 个 Apache-2.0 文件加 `Modified by saki-LinkDeck, 2026-12-08: renamed package`；取自 kit 的 GPL-3.0 `.kt` 文件首行加同一行说明 | 保留原文件头 + 标注修改 |

## 二、待决问题

### Q1 关于页的源代码链接仍指向上游 kit
- 现状：`feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutScreen.kt` 用 `R.string.about_source_link`，链接是 `https://github.com/chenaizhang/KernelSU-Style-UI-Kit`。
- 选项：A 改为本仓库 `https://github.com/cysakiovo/saki-LinkDeck`；B 保留上游链接并另加本项目链接。
- 影响：GPL-3.0 要求向分发者提供修改后完整源码，指向本仓库更合规；建议 M6 重写关于页时处理。

### Q2 宽屏导航栏模式下左上角头像可能与 rail 展开按钮重叠
- 现状：`MainActivity.kt` 的 `MeAvatarEntry` 以 overlay 方式固定在 `Alignment.TopStart`；宽屏（widthDp>=840 或 >=600 且高宽比<1.2）时改用 `SideRail`，rail 自身在 header 有一个展开/收起按钮。
- 选项：A 宽屏时把头像入口移进 rail 的 header；B 宽屏时隐藏 overlay；C 保持现状。
- 影响：未在真机/模拟器上验证宽屏布局，可能出现两个按钮叠在一起。需真机确认。

### Q3 设置页作为二级页打开时底部留白未验证
- 现状：`entry<Route.Settings>` 改为 `SettingPager(navigator, bottomInnerPadding = 0.dp)`（原本它是一级底栏页，带底栏内边距）。
- 选项：A 保持 0；B 给一个固定底部内边距。
- 影响：真机上设置页底部可能贴边或留白过多，需真机确认。

### Q4 底栏五项的图标与文案是占位
- 现状：`core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/MainDestinations.kt` 用 `Videocam / Folder / LiveTv / Build / Photo`（Filled/Outlined 各一套），文案为 `tab_video / tab_files / tab_live / tab_tools / tab_photo`。
- 选项：M1 各 Tab 落地后按实际功能调整图标与文案。
- 影响：纯观感，不影响构建。

### Q5 公告与免责声明只有入口占位
- 现状：「我的」页有「公告」「免责声明」两个入口，点击进占位页（显示「开发中」）。
- 计划（lead 已定，M6 实现）：公告从仓库 `announcements.json` 拉取，`raw.githubusercontent.com` + jsDelivr 双源，失败用本地缓存，已读状态存 DataStore；免责声明用 assets 内置 markdown，首次启动弹确认，记录同意时间与文案版本号。
- 影响：M0 不阻塞；`docs/DISCLAIMER.md`、`announcements.json`、`docs/announcements.md` 已在仓库中。

### Q6 上游仓库自身的 commit hash 未记录
- 现状：`docs/PROVENANCE.md` 记录的是本仓库 `probe/kit-toolchain` 快照的 commit `6fbf3d6b68440aa3881d59f1da617ff237f51042`。
- 选项：A 到上游 GitHub 查对应 commit 并补记；B 只保留本地快照 hash。
- 影响：追溯上游改动时需要上游 hash；不影响许可合规（快照已完整入库）。

### Q7 `assets/webview/` 10 个文件来源与许可未核清，但仍在随 APK 分发
- 现状：`core/ui/src/main/assets/webview/`（10 个文件，58,270 字节）中 `syntax_dark.css` 自述来自 `primer/github-syntax-dark`；`docs/licenses-audit.md` 判定来源不明。
- 为什么没删：`ui/component/dialog/DialogMiuix.kt` 与 `DialogMaterial.kt` 引用 `MarkdownContent` → `GithubMarkdown` → assets，删除会破坏对话框的 markdown 渲染。
- 选项：A 核清来源与许可后保留；B 改用纯 Compose 渲染 markdown 后移除 assets；C 保留但在 release 打包前替换。
- 影响：release 分发前必须决策，否则存在许可风险。

### Q8 commonmark-java 0.30.0 及 4 个扩展的许可未核对
- 现状：`commonmark`、`commonmark-ext-gfm-tables`、`-gfm-strikethrough`、`-autolink`、`-task-list-items` 已在 `:core:ui` 依赖中，`docs/licenses-audit.md` 未逐条核对。
- 选项：A 核对（预期 BSD-2-Clause）并写入 `THIRD_PARTY_NOTICES.md`；B 保持待核。
- 影响：BSD-2 与 GPL-3.0 兼容，风险低，但 NOTICE 应补全。

### Q9 `org.lsposed.lsplugin.apksign` 1.4 未找到官方许可声明
- 现状：只在 `app/build.gradle.kts` 的 release 签名流程用到，debug 构建不触发。
- 选项：A 找到上游许可后登记；B 换成 Android Gradle Plugin 自带签名配置。
- 影响：release 打包前必须决策。

### Q10 miuix/effect 7 个文件声明来源但没有许可标识
- 现状：`core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/{BgEffectPainter, OS3BgFrag, BgEffectModifier, ColorBlendToken, DeviceType, BgEffectBackground, BgEffectConfig}.kt` 前两行是 `Modified by saki-LinkDeck...` 与 `// Mirrored from compose-miuix-ui example.`，没有 SPDX/Apache 标识。
- 现状处理：`scripts/check-license-headers.sh` 对这类文件只输出 `::warning::`，不判失败（不代为声明上游许可）。
- 选项：A 向 miuix 上游确认后补许可标识；B 保持现状。
- 影响：当前构建不阻塞；核清后应把脚本的 warning 升级为 error。

### Q11 迁移后的测试源没有在 CI 中编译过
- 现状：测试源已按模块迁移（`:core:ui`、`:core:common`、`:core:data`、`:feature:me`），但 CI 只跑 `./gradlew :app:assembleDebug`，不编译 `test` / `androidTest`。
- 选项：A CI 增加 `testDebugUnitTest`（会拉长构建）；B 保持现状，M1 统一补。
- 影响：迁移后的测试可能存在编译错误而未被发现。

### Q12 版本号在两处声明
- 现状：`:app` 的 `versionCode/versionName` 与 `:core:common` 的 `buildConfigField APP_VERSION_CODE/APP_VERSION_NAME` 都读 root `build.gradle.kts` 的 `extra["managerVersionCode"]` / `["managerVersionName"]`。
- 选项：A 保持（已同源）；B 改用 manifest placeholders。
- 影响：同源后不会漂移，但两处都要记得改。

### Q13 为获得 `androidx.core` 而引入 `activity-compose`
- 现状：`:core:common`、`:core:data`、`:core:ui` 都需要 `androidx.core`（`ContextCompat` / `PermissionChecker` / `toUri` / `FileProvider` / `WindowInsetsControllerCompat` / `content.edit`），而 version catalog 没有 `androidx.core` 别名；已验证只有 `activity-compose` 链到 `androidx.core:core-ktx`，所以三个模块各自显式声明了 `implementation(libs.androidx.activity.compose)`。
- 选项：A 在 version catalog 加 `androidx-core-ktx` 别名并改为显式依赖；B 保持现状。
- 影响：依赖图不够直观；`activity-compose` 还会带来 activity 依赖到 core 层。

### Q14 `:core:theme` 目前只有数据类与内存版仓库
- 现状：`ThemeState`（只含 `schemaVersion` / `glass` / `darkMode`）、`GlassParams`（ADR §2.2 的 12 个字段，无默认值）、`ThemeRepository` 接口与 `InMemoryThemeRepository`；`:core:data` 的 `data/theme/` 包只有 `.gitkeep`。
- 待做：M1 实现 `GlassLevelResolver`、`ThemeState` 补 background / color / font / shape、DataStore 版仓库与 v0→v1 映射。
- 影响：M0 不阻塞；`GlassParams` 无默认值是刻意的（由 resolver 计算）。

### Q15 `:app` 必须自带 `res/resources.properties`
- 现状：app 的 `androidResources { generateLocaleConfig = true }` 要求 app 模块自己的 res 目录有 `resources.properties`（已补，内容 `unqualifiedResLocale=en-US`），尽管全部资源已移到 `:core:ui`。
- 影响：这是 AGP 的限制，保留即可；删掉会重现 `No resources.properties file found`。

### Q16 库模块的 `AndroidManifest.xml` 是空壳
- 现状：11 个库模块各有一个 `<manifest />`（AGP 9 不再需要 `package` 属性）。
- 影响：后续某模块要加 provider / 权限 / queries 时需注意 manifest 合并。

### Q17 AGP 9 下 `com.android.library` 必须在根工程声明
- 现状：根 `build.gradle.kts` 的 `plugins` 块已加 `alias(libs.plugins.agp.library) apply false`。
- 影响：不加会报 `The request for this plugin could not be satisfied because the plugin is already on the classpath with an unknown version`（阶段2 第 1 轮 CI 失败原因）。

### Q18 kit 的更新检查工具类目前无人调用
- 现状：`ui/util/Downloader.kt`、`ui/util/LatestVersionInfo.kt`、`ui/util/Network.kt` 已在 `:core:network`，`GithubMarkdown.kt` 用 `HttpClient`；首页删除后 `Downloader` / `LatestVersionInfo` 没有调用方。
- 选项：A 保留给 M1 的更新检查；B 现在删除。
- 影响：保留只是几十行死代码，删除可减少面。

### Q19 `out/` 目录的产物管理
- 现状：`out/` 被 `.gitignore` 忽略；阶段 1 与阶段 2 的 debug APK 都取到 `out/`。
- 决定：清理 `probe/kit-toolchain` 留下的陈旧产物 `out/artifact-16129523211/` 与 `out/artifact-16129523211.zip`，只保留本分支的 APK。

### Q20 B站直播搜索的 Wbi 签名未实现
- 现状：`search` 降级为「推荐 + 前 6 个父分区首页」聚合后的本地关键词过滤，capabilities 标注 `searchIsLocalFilter`。
- 原因：Wbi 签名属平台风控，可行性文档刻意不记录算法，红线禁止实现绕过风控的逻辑。
- 影响：搜索结果不完整，无法翻到远端结果。
- 建议：主人拍板是否允许实现 Wbi 签名；否则 v1.0.0 保持本地过滤。

### Q21 斗鱼播放地址需要请求签名
- 现状：capabilities.playUrls = false，只做分区 / 列表 / 详情；留 `DouyuStreamSigner` SPI 占位。
- 原因：`did / tt / auth / enc_data` 的生成属风控签名，开放 API 不提供流地址。
- 影响：斗鱼房间页只能看状态，不能播放。
- 建议：主人拍板是否允许实现签名；若不允许，斗鱼在 v1.0.0 定位为「仅浏览」。

### Q22 虎牙 HLS 线路匿名 403 与 http 明文流（Q2）
- 现状：虎牙 FLV 把 http 改写为 https 实测 200（Content-Type video/x-flv），可用；HLS（`stream.hls.multiLine`）http 与 https 均 403，本片一律标记不可用并在 UI 禁用。
- 影响：虎牙只能用 FLV 播放；需要明文放行时受 Q2 阻塞。
- 建议：Q2 拍板是否放行明文（需改 app 的 network_security_config，属禁区）；或确认虎牙 HLS 是否需要特定 UA / 参数。

### Q23 虎牙弹幕握手未在本机验证
- 现状：按可行性文档字段形态实现（Tars 二进制 + 两条 WupReq + RegisterGroupReq + 60 秒心跳 + S2C_MsgPushReq 映射）；本机匿名探测连接成功但 12 秒内无任何回包。
- 影响：字段 tag 可能与真实协议不一致，弹幕可能收不到。
- 建议：真机抓包核对 tag；或由主人决定 v1.0.0 先关闭虎牙弹幕。

### Q24 B站弹幕 getDanmuInfo 在本机 IP 恒返回 -352
- 现状：已实现 buvid3 匿名指纹 + Referer / Origin 流程，-352 映射为可读风控错误；本机多种组合均 -352。
- 影响：本机无法验证弹幕链路。
- 建议：真机验证；若普遍 -352，考虑是否需要用户自行提供的 Cookie（Q6）。

### Q25 B站弹幕 protover=3（brotli）未实现
- 现状：认证包固定 protover=2（zlib）；解析器遇到 version=3 直接跳过。
- 影响：若服务端只推 brotli 包，会丢弹幕。
- 建议：真机确认服务端实际下发的 protover；需要时再引入 brotli 解码依赖。

### Q26 PiP / MediaSession 需要改 app manifest
- 现状：本片未做（`app/**` 属禁区）。
- 建议：lead 派单在 app 模块声明 PiP 与 MediaSession 后再接入。

### Q27 明文 http 流放行需要改 app 资源
- 现状：本片只播 https；app 的 network_security_config 属禁区。
- 建议：Q2 拍板后由 lead 在 app 模块按域名白名单最小化放行。

### Q28 直播模块的 HTTP 客户端归属
- 现状：`:feature:live` 自建 OkHttpClient（libs.okhttp 5.5.0），不依赖 `:core:network`（m2-video 正在改）。
- 建议：m2-video 合并稳定后评估是否改用共享 HttpClient，以统一 UA / 超时 / 代理策略。

### Q29 直播平台范围（Q3）待确认
- 现状：抖音 / 快手 / YouTube 仅占位（capabilities 全 false），`ExternalLiveResolver` 留接口。
- 建议：主人确认首批是否追加抖音 / 快手 / 自定义 YouTube；YouTube 推 1.1（Q15）。
