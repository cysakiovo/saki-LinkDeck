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
- 现状：`ThemeState`（只含 `schemaVersion` / `glass` / `darkMode`）、`GlassParams`（ADR `2.2 的 12 个字段，无默认值）、`ThemeRepository` 接口与 `InMemoryThemeRepository`；`:core:data` 的 `data/theme/` 包只有 `.gitkeep`。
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

### Q20 为读取裁剪框给上游 cropper 加了一个公开方法
- 现状：复制改造的 `feature/photo/src/main/java/com/saki/linkdeck/photo/crop/ImageCropperState.kt` 里，上游的 `captureSnapshot` / `currentSnapshot` 都是 private，外部拿不到归一化裁剪框；本片新增了公开方法 `fun normalizedCropRect(): Rect?`（返回 `androidx.compose.ui.geometry.Rect`，未布局时为 null），`PhotoEditor` 的裁剪页在「完成」时读它写入 `PhotoOp.Crop`。
- 选项：A 长期保留这个公开方法；B 改成 `internal` 并把裁剪页放进同一模块（当前已是同一模块，可行）；C 改为让 `ImageCropper` 回调裁剪矩形（改动上游更多）。
- 影响：影响将来与上游 `lib/cropper` 的同步成本；A 最省事但扩大了 API 面。

### Q21 裁剪只做了矩形，未接形状遮罩与全分辨率路径
- 现状：裁剪页用 `RectCropShape` + `OutlineType.Rect`，并且 `sourceImageUri = null`（不走上游 `BitmapRegionDecoder` 的全分辨率区域解码）；导出时按归一化矩形在 ≤48 MP 的导出位图上 `Bitmap.createBitmap` 裁剪。
- 选项：A 保持现状（矩形 + 预览坐标系）；B 接入上游的圆角 / 切角 / 椭圆 / 多边形 / 图片遮罩轮廓（需要 `CropAgent.crop` 的形状遮罩路径）；C 接入 `sourceImageUri` 全分辨率路径（>48 MP 的图可保留更多像素，但与预览坐标系耦合、且会写缓存文件）。
- 影响：B / C 会显著增加单测与真机验证面；C 还涉及与导出 48 MP 上限的取舍。

### Q22 EXIF 改写对 PNG / WebP 的可靠性未验证
- 现状：`ExifTools.applyToFile` 用上游 exif 8.4.4 的 `setAttribute(tag, null)` + `saveAttributes()`；该 API 在 JPEG 上可靠，PNG / WebP 未在真机验证。「一键清除全部 EXIF」用「导出文件不写 EXIF 段」实现，不依赖写能力。
- 选项：A 只在 JPEG 上启用「改写标签 / 仅清位置」，PNG / WebP 强制降级为清除或保留；B 等真机验证后再放开；C 换 `androidx.exifinterface`（不支持写 EXIF 3.1）。
- 影响：若在 PNG / WebP 上静默失败，用户会以为改写生效；需要 UI 提示或限制。

### Q23 EXIF 依赖：是否在 app 模块启用 core library desugaring 以换回 JitPack exif 8.4.4
- 现状：首选 `com.github.T8RIN.ImageToolboxLibs:exif:8.4.4` 在首次 CI（run 47997169772）失败于 `:app:checkDebugAarMetadata`（该 AAR 的 `aar-metadata.properties` 要求 `coreLibraryDesugaringEnabled=true`）；`app/build.gradle.kts` 未启用 desugaring 且是本片禁区。已按任务书回退条款改用 `androidx.exifinterface:exifinterface:1.4.2`（Google Maven，`coreLibraryDesugaringEnabled=false`，`minCompileSdk=34`）。
- 选项：A 保持 androidx.exifinterface 1.4.2（当前实现，无需改禁区）；B 由 lead 在 `app/build.gradle.kts` 加 `compileOptions { isCoreLibraryDesugaringEnabled = true }` 与 `coreLibraryDesugaring(...)` 依赖后换回 JitPack exif 8.4.4（多 14 个 XMP 类标签，且依赖 JitPack 可用性）。
- 影响：A 零风险但少 14 个标签；B 能拿回完整标签集，但引入 desugaring（包体与方法数增量）与 JitPack 单点依赖。选 B 时需同步改 `ExifTools` / `CropAgent` 的 import 与 `gradle/libs.versions.toml`。
- 备注：exif 8.4.4 的 AAR sha256 `8848ea5b880c3fb91c8a58a92ffaadbf1dbcd00854c5c710bec2958a93f94bf8`、POM sha256 `598aede6e7777c4bf8da9e3a6b504a7088cb5e3c6f737bd928ddc4a5c8868820`（备份已从仓库删除，需要时按此校验重新下载）。

### Q24 修图模块的单测没有在 CI 里跑
- 现状：`feature/photo/src/test/java/com/saki/linkdeck/feature/photo/session/{NormalizedRectTest,OpLogTest}.kt` 已写（纯 JVM，无 Android 依赖），但 `.github/workflows/build.yml` 只跑 `:app:assembleDebug`，不编译 test 源（与 Q11 同一缺口）。
- 选项：A 在 workflow 里加 `./gradlew :feature:photo:testDebugUnitTest`；B 等 M6 统一补测试任务。
- 影响：本片 `PhotoOp` / `OpLog` / `NormalizedRect` 的行为目前只有本地 `python3` 级自检与 CI 编译覆盖，没有执行覆盖。

### Q25 导出文件不写 EXIF ORIENTATION
- 现状：旋转 / 翻转用 `Matrix` 烘焙进像素，导出时不写 ORIENTATION 标签（`ExifTools` 的黑名单里含 ORIENTATION）；源图的 EXIF 方向在解码时由解码器处理。
- 选项：A 保持现状（像素即真相，任何查看器都一致）；B 保留原 ORIENTATION 并在旋转后同步改写（需要额外维护方向与像素的一致性）。
- 影响：A 最简单且不会出错，但「保留 EXIF」时 ORIENTATION 这一项会被丢掉，EXIF 面板应明确不展示它（本片已把它列入不复制标签）。

## 三、M5 追加（2026-12-08）

### M5 已做决定（已落地，供追溯）

- `.github/workflows/build.yml` 的「按需安装 NDK 与 CMake」条件由 lead 授权增加 `[ -f native/enhance/src/main/cpp/CMakeLists.txt ]`（仅此一行），使 CI 真的编出 `libenhance.so`；见 `docs/ADR-tools-native-implementation.md` §2.5。
- `:native:enhance` 的 externalNativeBuild 采用探测式启用（`-PenhanceNative=true|false|auto`，默认 auto 时要求 SDK 目录下同时存在 `ndk/26.1.10909125` 与 `cmake/3.22.1`），探测结果写入 `BuildConfig.ENHANCE_NATIVE_BUILT`。

### Q26 Real-ESRGAN 权重许可未核对

- 现状：`realesr-general-x4v3`（`model.param` 6,339 字节 + `model.bin` 2,435,272 字节）按需下载，不随 APK。`feature/tools/src/main/assets/enhance_models.json` 里 `licenseSpdx=NOASSERTION`、`licenseVerified=false`，模型管理页在下载前弹窗展示许可与来源并提示「该权重许可尚未核对，仅记录事实」。事实：上游 README 无 License 段；DIV2K / Flickr2K / OST 训练数据许可未核；`native/enhance/src/main/cpp/THIRD_PARTY_LICENSES.md`（随旧项目迁入）把它记为 BSD-3-Clause。`docs/licenses-audit.md` §4.1 的口径是「许可未声明，核清前不打包」，本次不打包。
- 选项：A 核清上游与训练数据许可后再开放下载；B 维持现状（不打包、按需下载、下载前确认）；C 暂不提供该权重下载。
- 影响：只记录事实，不下结论；需要 lead 拍板是否允许在许可未核清时提供按需下载。
- 备注：Practical-RIFE 权重 `rife-v4.6` 许可为 MIT（hzwer/Practical-RIFE），已核对。

### Q27 模型下载 URL 为占位，上线前必须替换

- 现状：`enhance_models.json` 两个模型的 `url` 指向 GitHub Release（cysakiovo/saki-LinkDeck，tag `models-v1`）占位地址，`fallbackUrls` 为阿里云 OSS 占位，`placeholder=true` 并带 `todo` 字段；`sha256` 与 `sizeBytes` 是旧项目真实模型文件的值（`model.bin` 8fdd6052f8931091164a570ee7b5c5b2d1dcd991112d464eb9ae1a5b52ece553 / 2,435,272；`model.param` 2611415cdfc93813ca61e3375301139710f02171db991dfd3074a56a960db1d3 / 6,339；`flownet.bin` f334ed2260149ce0188a6dcf049844e8b0cdd912e01cbcfb63553157d2508958 / 10,614,320；`flownet.param` 724569596bcd1e7b9fa50455c604777ebed99746d2ef40aa86e31b5725f1053c / 16,532）。
- 选项：A 上传模型到 GitHub Release 并回填 url；B 用阿里云 OSS 作主源、GitHub 作备源；C 两者都配。
- 影响：占位期间下载必然失败（界面显示失败原因，工具显示「需要先下载模型」）；回填后必须重新核对 sha256 与 sizeBytes。

### Q28 内存预算仍是推算值，线程数与 FP16 未接设置（A16）

- 现状：`EnhanceGuard.ENHANCE_DEFAULT_BUDGET_BYTES` = 384 MB（384 * 1024 * 1024）是旧项目的推算值，管线与图片通路都用它做 `fitsUpscaleBudget` / `fitsInterpolateBudget` 前置检查；`EnhanceTuning` 的线程选项与 FP16 开关尚未接入设置页（`threadOptions`、`normalizeThreadChoice`、`fp16Effective` 已就位）。
- 选项：A Slice 2 按真机实测重写预算（按机型分档）；B 保持 384 MB 并在超预算时提示；C 接入设置页暴露线程数 / FP16。
- 影响：预算过小会拒绝本可处理的大图，过大可能 OOM（原生侧 std::bad_alloc 被吃掉并返回 false，只表现为失败）。

### Q29 Slice 2 完成度与验收口径

- 现状：A12 工具条目 `enhance.interpolate` 已登记并指向视频 Tab，管线已支持 targetFps 补帧（≤120），但未按 Slice 2 完整验收；A14 局部预览增强未实现；A20 已按 Photo Picker / SAF 实现；A21 的 `GallerySaver` 接口与 `MediaStoreSaver` 实现已就位（`com.saki.linkdeck.feature.tools.save`），修图 Tab 尚未接入（`feature/photo` 是本片禁区）。
- 选项：A Slice 1 只验收 A13 / A17，A12 / A14 留到 Slice 2；B 在 Slice 1 里补 A12 验收。
- 影响：需要 lead 确认 Slice 1 的验收口径，以及 feature/photo 接入 `GallerySaver` 的时机。

### Q30 前台服务 onTimeout 降级续跑未真机验证

- 现状：`EnhanceService` 同时 override `onTimeout(int)` 与 `onTimeout(int, int)`，收到时限后 `stopForeground(STOP_FOREGROUND_DETACH)` 并继续跑，任务状态标记 degraded，完成时用普通通知收尾。
- 选项：A 真机（targetSdk 37）验证时限触发与续跑；B 时限后改为暂停并等待用户重新启动。
- 影响：detach 后进程被回收的风险与续跑是否被系统允许需实测；本机无法验证。

### Q31 ncnn 与 glslang 预编译库的上游 commit 未记录

- 现状：`third_party/ncnn/arm64-v8a/lib/libncnn.a` 等预编译静态库取自 `ncnn-20261020-android-vulkan.zip`（版本号 20261020），未记录发行包 sha256 与上游 commit；`libglslang.a`（6,551,502 字节，41 个目标文件）与 `libglslang-default-resource-limits.a`（52,654 字节）同包。
- 选项：A 记录发行包 sha256 与上游 commit；B 改为从源码构建（CI 构建时间与成本上升）。
- 影响：可复现性；分发时需要能指明这些二进制的来源与许可（许可全文已随源码保留）。

### Q32 内存预算改为运行时推导，每像素系数仍为推算值

- 现状：Slice 2 新增 `EnhanceBudget`（`feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceBudget.kt`），预算从固定 384 MB 改为 `ActivityManager.getMemoryInfo().availMem * 0.35` 并夹在 96 MB–384 MB 之间；`EnhancePipelineImpl` 的三处预算检查（`fitsUpscaleBudget`、`fitsInterpolateBudget`、`suggestTileSize`）与 `ImageUpscaler` 的单图检查均改用该值。`EnhanceGuard` 里的每像素字节系数（UPSCALE_NATIVE_BIG 48、KOTLIN_SRC 6、KOTLIN_UPWORK 12、INTERPOLATE_NATIVE 9、INTERPOLATE_NCNN 36、INTERPOLATE_KOTLIN 12）仍是旧项目的推算值。
- 选项：A 真机实测峰值内存后按模型重写系数；B 保留推算系数，只调比例 0.35。
- 影响：系数偏大则浪费可用分辨率（分块变多、变慢），偏小则在低内存设备上 OOM（原生侧 `std::bad_alloc` 被吃掉返回 false，表现为任务失败）。需真机实测，见 ADR §5。

### Q33 Slice 2 完成度与修图 Tab 接入

- 现状：A12 目标帧率预设已改为 0 / 60 / 90 / 120（管线约束 ≤120）；A14 局部预览已加开关（`previewSeconds = 5`，`EnhanceService.runVideo` 已透传给 `EnhanceJob`）；A16 线程数与 FP16 已接设置页 `enhance.settings`（`EnhanceSettings` + `EnhanceSettingsScreen`，在 `EnhanceNative.init()` 前后调用 `applyTuning()`）；A20 图片与视频均提供 Photo Picker 与 SAF 两条入口；A21 视频结果已支持「保存到相册」（`MediaStoreSaver.saveVideo` → Movies/LinkDeck）与 SAF 另存为（`CreateDocument("video/mp4")`）。修图 Tab 仍未接入 `GallerySaver`（`feature/photo` 是本片禁区）。
- 选项：A 由 lead 在修图 Tab 接入 `com.saki.linkdeck.feature.tools.save.GallerySaver`；B 保持两套落盘实现。
- 影响：接入后图片/视频落盘逻辑可复用，避免重复实现；本片不越界修改。
