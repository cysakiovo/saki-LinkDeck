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

### Q20 ADR §2.4 的迁移映射漏了 `color_spec`
- 现状：ADR 只映射 `color_mode` / `key_color` / `color_style` / `enable_blur`，旧键 `color_spec` 无对应新键，升级后 `ColorSpec` 设置会丢。
- 决定：M1 增加 `color_spec` 键（`default` / `spec_2025`），迁移时一并读取。
- 影响：与 ADR 字面有偏差，但避免升级丢设置。

### Q21 迁移映射做了保外观修正
- 现状：ADR 字面映射「非 MONET → builtin」会让旧安装升级后从系统动态色跳到内置配色。
- 决定：非 Monet 且 `key_color == 0` 时映射为 `system_monet`（旧版 Material 实际渲染系统动态色）；`enable_blur` 由 false 同步回 true 时回到 `MANUAL + MEDIUM`。
- 影响：升级前后外观一致；需真机确认 miuix 分支（`miuix_monet` 开关）的观感。

### Q22 `ThemeState` 与 DataStore 新增了 ADR 之外的字段与键
- 现状：ADR §2.2 / §2.4 未包含配色方案 id、ColorSpec、自动遮罩开关、内置方案 id。
- 决定：新增 `colorSchemeId` / `colorSpec` / `autoMask` 字段与 `color_builtin_id` / `color_spec` / `bg_auto_mask` 键。
- 影响：模型比 ADR 更宽；后续若按 ADR 严格对齐需做一次键名迁移。

### Q23 默认配色方案 id 用 `TonalSpot` 而非 ADR 字面的 `tonal_spot`
- 现状：旧调色板页用 `PaletteStyle.valueOf(color_style)` 解析，非法字符串会崩。
- 决定：默认值与回写值统一为 materialKolor 枚举名 `TonalSpot`。
- 影响：与 ADR 字面默认值不一致，但避免旧页崩溃。

### Q24 `device_capability` 用竖线键值对而非 JSON
- 现状：`:core:data` 没有引入序列化依赖。
- 决定：存 `v1|runtime=1|render=1|mem=8000|gpu=MID|first=0|ts=<epochMs>`。
- 影响：格式与 ADR 描述不同；后续若要 JSON 需迁移解析。

### Q25 `firstFrameMs` 未采集、JankStats 运行时自动降档推迟
- 现状：首帧耗时无采集手段；JankStats 掉帧监控未实现。
- 决定：M1 的 AUTO 档只按内存 / GPU 能力 / 能力标记一次性分档，`firstFrameMs` 固定 0（视为未知，不参与降档）。
- 影响：ADR §4.2 的运行时自动降档与 Snackbar 提示未实现。

### Q26 内置壁纸 `assets/wallpapers` 未随包提供
- 现状：M1 没有可登记来源的内置壁纸。
- 决定：保留 `ImageSource.BuiltIn` 模型与 resolve（存在则复制进私有目录），列表为空。
- 影响：个性化页只提供「从相册选择」。

### Q27 miuix `Colors` 没有 `outlineVariant`
- 现状：ADR Q9 要求 LOW 档描边跟 `scheme.outlineVariant` alpha 0.18；miuix 0.9.4 的 `Colors` 只有 `outline`。
- 决定：LOW 档 1dp 描边改用 `MiuixTheme.colorScheme.outline.copy(alpha = 0.18f)`。
- 影响：描边颜色与 ADR 描述略有差异。

### Q28 个性化页统一用 Material3 实现
- 现状：ADR §6 要求 Material 与 Miuix 两套界面。
- 决定：M1 只做 Material3 一套（Miuix 外壳推迟）；预览卡用 `BackgroundHost` + 色调药丸近似，未复用真实玻璃组件（Q12）。
- 影响：miuix 模式下个性化页外观与其他页不一致。

### Q29 背景取色缓存的 key 不含文件 mtime
- 现状：`PaletteBackgroundAnalyzer` 用 source 字符串做 LruCache key。
- 影响：`SafUri` 指向的文件被替换后不会重新取色。

### Q30 主题初始化入口放在 `MainActivity`
- 现状：`TemplateApplication` 不在 M1 可改范围。
- 决定：`ThemeModule.ensureInitialized()` 由 `MainActivity.onCreate` 调用（幂等）。
- 影响：若有其他入口（如 widget / 服务）需要主题状态，需另行初始化。

### Q31 `ShapeSpec` 未接线到渲染；图片焦点 UI 未做
- 现状：`cornerScale` / `borderEnabled` / `shadowEnabled` 只写进状态；`focusX` / `focusY` 只有模型与渲染，无拖动 UI。
- 影响：形状与质感分组在个性化页可改但不改变组件外观。

### Q32 迁移单测未在 CI 执行
- 现状：`core/data/src/test/java/com/saki/linkdeck/data/theme/ThemeMigrationTest.kt` 已写（7 个用例），但 CI 只跑 `:app:assembleDebug`（见 Q11）。
- 影响：单测的正确性依赖后续 CI 增加 `testDebugUnitTest` 或本地执行。

### Q33 CI 存在与代码无关的瞬时插件解析失败
- 现状：曾出现 `Plugin [id: 'org.jetbrains.kotlin.android', version: '2.4.20'] was not found`（配置阶段 18 秒失败）；`settings.gradle.kts` 的 `pluginManagement` 只有 google / mavenCentral，且不在 M1 可改范围。
- 影响：需重推触发新 run；installation token 无 re-run 权限。
