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

### Q7（已关闭 2026-12-08）`assets/webview/` 10 个文件来源与许可
- 结论：上游核定为 tiann/KernelSU（GPL-3.0，main 分支 `manager/app/src/main/assets/webview`，目录最后修改 commit `bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf`），与本项目许可相同，可随正式版分发。
- 取证：7 个文件与上游 main 逐字节一致（sha256 比对）；markdown.js、template.html、template_dark.html 为 kit 修改版，差异与本地 sha256 记在 `docs/PROVENANCE.md` 的备注列。已排除 JingMatrix/Vector（其仓库无任何 webview/css/html/js 资产）。
- 落点：`THIRD_PARTY_NOTICES.md` §4 与 §1 kit 行；`docs/PROVENANCE.md` webview 十条备注。

### Q8（已关闭 2026-12-08）commonmark-java 0.30.0 及 4 个扩展的许可
- 结论：`org.commonmark:commonmark:0.30.0` POM 声明 BSD-2-Clause；4 个扩展 POM 无 `<licenses>`，父 POM `org.commonmark:commonmark-parent:0.30.0` 声明 BSD-2-Clause。
- 落点：`THIRD_PARTY_NOTICES.md` §1 commonmark 行与 §4；许可全文 `docs/licenses/BSD-2-Clause-commonmark.txt`（取自上游 `LICENSE.txt`，sha256 `db0ca9fbe898f07ba8a637e6f7b53ce7f8669c67673a8edcf30562e62935e8bb`）。

### Q9（已关闭 2026-12-08）`org.lsposed.lsplugin.apksign` 1.4
- 结论：选 B（换用 Android Gradle Plugin 自带签名配置）。integration/v1.0.0 的 commit `5640a6a` 已在 `app/build.gradle.kts` 用 `signingConfigs` + 环境变量密钥库实现 release 签名；全仓 `*.kts` / `*.toml` 已无 apksign 引用，未使用、不随 APK 分发。

### Q10（已关闭 2026-12-08）miuix/effect 7 个文件声明来源但没有许可标识
- 结论：上游规范仓库 compose-miuix-ui/miuix（`miuix-kotlin-multiplatform/miuix` 会 301 跳转到它）根 LICENSE 为 Apache-2.0，example 目录无独立 LICENSE，由根 LICENSE 覆盖；7 个文件已补 `License: Apache-2.0` 与 `SPDX-License-Identifier: Apache-2.0` 文件头，`scripts/check-license-headers.sh` 的 4b 告警归零。
- 保留事实：文件为改名包后的镜像，未与上游 example 源做逐字节比对。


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
### Q26 是否把 ABI 过滤到只剩 arm64-v8a
- 现状：Chaquopy 强制要求 `ndk.abiFilters`，Python 3.13 只提供 `arm64-v8a` 与 `x86_64`（`armeabi-v7a` / `x86` 仅 Python 3.11 及更早提供），M2 按这两个 ABI 构建；APK 内 `lib/` 两个 ABI 各 9 个条目、合计 42 个 `.so`，`PT_LOAD` 的 `p_align` 最小 0x4000（16 KB 就绪）。
- 影响：x86_64 一路占 7,310,758 B（`lib/x86_64/` 5,105,731 B + `assets/chaquopy/*x86_64*` 2,205,027 B）；去掉后 x86_64 模拟器装不上。
- 选项：A 保留两个 ABI（现状）；B 只留 `arm64-v8a`。
- 决定（lead，2026-12-08，主人授权自行决定）：v1.0.0 保持 A（arm64-v8a + x86_64）。理由：删 x86_64 只能省 7,310,758 B，却要重跑 Chaquopy 打包与 16 KB 对齐核验并失去模拟器可装性；主人本轮目标是尽快出安装包，改 ABI 的收益不抵风险。1.1 再评估。

### Q27 quickjs-ng 未打包，YouTube 部分格式可能解析失败
- 现状：yt-dlp 2026.12.6 的 YouTube 签名挑战需要外部 JS 运行时可执行文件（`quickjs` / `quickjs-ng` / `deno`）；pip 的 `quickjs` 包是 C 扩展绑定、不提供可执行文件，Chaquopy 的 PyPI 索引里也没有 `quickjs` / `quickjs-ng`，M2 未打包任何 JS 运行时。
- 影响：YouTube 的部分格式可能解析失败或拿不到全部清晰度；其它站点不受影响。
- 选项：A 接受限制（现状）；B 用 NDK 自建 quickjs-ng 可执行文件并打进 `lib/`（需 16 KB 对齐核验）；C 改用带内置 JS 引擎的提取器。
- 决定：M2 取 A，按任务要求记为已知限制。

### Q28 Media3 Transformer 合并与 HLS 转 MP4 未经真机验证
- 现状：音视频分离格式用 `androidx.media3.transformer` 1.11.1 的 Composition 合并，HLS/TS 用单序列 transmux 转 MP4；CI 没有设备，未跑过真实流。
- 影响：某类流若 Media3 处理不了，任务会落到「合并失败」错误态；按任务要求不临时去编 ffmpeg。
- 选项：A 保持零 ffmpeg 并把失败记为已知限制（现状）；B 后续引入 ffmpeg（需 LGPL 合规与 16 KB 对齐核验）。
- 决定：M2 取 A；验证步骤见 `docs/VERIFY-m2-video.md`。

### Q29 yt-dlp extras 的取舍
- 现状：只打包纯 Python 的 `certifi==2026.11.20`（MPL-2.0）；`brotli`、`pycryptodomex`、`mutagen`、`urllib3`、`requests`、`websockets`、`curl-cffi` 都没有打包。
- 影响：缺 brotli → 部分站点的压缩响应回落 gzip/deflate；缺 pycryptodomex → AES 解密走 yt-dlp 的纯 Python 回退（只有 RSA 路径受影响，登录不在 M2 范围）；缺 mutagen → 不能写封面/元数据；缺 urllib3/requests → 只影响备用后端；缺 websockets → twitcasting 等个别站点不可用；缺 curl-cffi → 无法 impersonate，部分站点可能 403。体积上 `requirements-common.imy` 为 5,843,010 B（含 yt-dlp、yt-dlp-ejs、certifi）。
- 选项：A 保持最小集合（现状）；B 按真机实测的失败站点逐个补。
- 决定：M2 取 A；补包前先在真机复现缺失症状。

### Q30 播放列表与合集只解析第一条
- 现状：probe 固定 `noplaylist` + `playlistend=1`，`VideoInfo.playlistCount` 只用于提示。
- 影响：合集链接只能下第一条，选集 UI 推迟。
- 决定：M2 不做选集，记入推迟清单。

### Q31 下载队列不持久化
- 现状：`VideoDownloadManager` 的任务只在内存里；`install()` 扫描 `filesDir/video` 恢复「已完成」历史（最多 50 条），排队/暂停中的任务在进程被杀后不恢复。
- 影响：杀进程会丢进行中的任务（已落盘分片还在，重新解析后下载会续传）。
- 选项：A 保持现状；B 用 DataStore/Room 持久化队列（与 M1 起的替换计划合并）。
- 决定：M2 取 A。

### Q32 CI workflow 增加了 setup-python 3.13
- 现状：`.github/workflows/build.yml` 在「安装 JDK 21」之后新增 `actions/setup-python@v5`（`python-version: "3.13"`），因为 Chaquopy 的 `buildPython("python3.13")` 要求构建机 Python 次版本一致。
- 影响：该文件不在 M2 任务的「可改」清单内，属必要的最小增量；与并行分支合并时若也改了 workflow，需要保留这一步。
- 决定：已执行，请 lead 在合并时确认。

### Q33 yt-dlp-ejs 的许可是复合表达式
- 现状：`yt_dlp_ejs-0.9.0.dist-info/METADATA` 的 `License-Expression` 为 `Unlicense AND MIT AND ISC`；包内 `dist-info/licenses/LICENSE`（1,212 B）只有 Unlicense 全文，MIT 与 ISC 的版权声明内嵌在 `yt_dlp_ejs/yt/solver/lib.min.js` 文件头（David Bonnet，MIT；KFlash and others，ISC）。
- 影响：保留义务靠 APK 内随包文件满足；台账必须同时登记两处落点，只写 Unlicense 会漏掉 MIT/ISC 段。
- 决定：已在 `THIRD_PARTY_NOTICES.md` §1 登记两处落点；后续升级 ejs 时重新核对文件头。
### Q34 ADR §2.4 的迁移映射漏了 `color_spec`
- 现状：ADR 只映射 `color_mode` / `key_color` / `color_style` / `enable_blur`，旧键 `color_spec` 无对应新键，升级后 `ColorSpec` 设置会丢。
- 决定：M1 增加 `color_spec` 键（`default` / `spec_2025`），迁移时一并读取。
- 影响：与 ADR 字面有偏差，但避免升级丢设置。

### Q35 迁移映射做了保外观修正
- 现状：ADR 字面映射「非 MONET → builtin」会让旧安装升级后从系统动态色跳到内置配色。
- 决定：非 Monet 且 `key_color == 0` 时映射为 `system_monet`（旧版 Material 实际渲染系统动态色）；`enable_blur` 由 false 同步回 true 时回到 `MANUAL + MEDIUM`。
- 影响：升级前后外观一致；需真机确认 miuix 分支（`miuix_monet` 开关）的观感。

### Q36 `ThemeState` 与 DataStore 新增了 ADR 之外的字段与键
- 现状：ADR §2.2 / §2.4 未包含配色方案 id、ColorSpec、自动遮罩开关、内置方案 id。
- 决定：新增 `colorSchemeId` / `colorSpec` / `autoMask` 字段与 `color_builtin_id` / `color_spec` / `bg_auto_mask` 键。
- 影响：模型比 ADR 更宽；后续若按 ADR 严格对齐需做一次键名迁移。

### Q37 默认配色方案 id 用 `TonalSpot` 而非 ADR 字面的 `tonal_spot`
- 现状：旧调色板页用 `PaletteStyle.valueOf(color_style)` 解析，非法字符串会崩。
- 决定：默认值与回写值统一为 materialKolor 枚举名 `TonalSpot`。
- 影响：与 ADR 字面默认值不一致，但避免旧页崩溃。

### Q38 `device_capability` 用竖线键值对而非 JSON
- 现状：`:core:data` 没有引入序列化依赖。
- 决定：存 `v1|runtime=1|render=1|mem=8000|gpu=MID|first=0|ts=<epochMs>`。
- 影响：格式与 ADR 描述不同；后续若要 JSON 需迁移解析。

### Q39 `firstFrameMs` 未采集、JankStats 运行时自动降档推迟
- 现状：首帧耗时无采集手段；JankStats 掉帧监控未实现。
- 决定：M1 的 AUTO 档只按内存 / GPU 能力 / 能力标记一次性分档，`firstFrameMs` 固定 0（视为未知，不参与降档）。
- 影响：ADR §4.2 的运行时自动降档与 Snackbar 提示未实现。

### Q40 内置壁纸 `assets/wallpapers` 未随包提供
- 现状：M1 没有可登记来源的内置壁纸。
- 决定：保留 `ImageSource.BuiltIn` 模型与 resolve（存在则复制进私有目录），列表为空。
- 影响：个性化页只提供「从相册选择」。

### Q41 miuix `Colors` 没有 `outlineVariant`
- 现状：ADR Q9 要求 LOW 档描边跟 `scheme.outlineVariant` alpha 0.18；miuix 0.9.4 的 `Colors` 只有 `outline`。
- 决定：LOW 档 1dp 描边改用 `MiuixTheme.colorScheme.outline.copy(alpha = 0.18f)`。
- 影响：描边颜色与 ADR 描述略有差异。

### Q42 个性化页统一用 Material3 实现
- 现状：ADR §6 要求 Material 与 Miuix 两套界面。
- 决定：M1 只做 Material3 一套（Miuix 外壳推迟）；预览卡用 `BackgroundHost` + 色调药丸近似，未复用真实玻璃组件（Q12）。
- 影响：miuix 模式下个性化页外观与其他页不一致。

### Q43 背景取色缓存的 key 不含文件 mtime
- 现状：`PaletteBackgroundAnalyzer` 用 source 字符串做 LruCache key。
- 影响：`SafUri` 指向的文件被替换后不会重新取色。

### Q44 主题初始化入口放在 `MainActivity`
- 现状：`TemplateApplication` 不在 M1 可改范围。
- 决定：`ThemeModule.ensureInitialized()` 由 `MainActivity.onCreate` 调用（幂等）。
- 影响：若有其他入口（如 widget / 服务）需要主题状态，需另行初始化。

### Q45 `ShapeSpec` 未接线到渲染；图片焦点 UI 未做
- 现状：`cornerScale` / `borderEnabled` / `shadowEnabled` 只写进状态；`focusX` / `focusY` 只有模型与渲染，无拖动 UI。
- 影响：形状与质感分组在个性化页可改但不改变组件外观。

### Q46 迁移单测未在 CI 执行
- 现状：`core/data/src/test/java/com/saki/linkdeck/data/theme/ThemeMigrationTest.kt` 已写（7 个用例），但 CI 只跑 `:app:assembleDebug`（见 Q11）。
- 影响：单测的正确性依赖后续 CI 增加 `testDebugUnitTest` 或本地执行。

- 决定（lead，2026-12-08）：随 Q63 一起把主题迁移单测纳入 CI；CI 已加 `testDebugUnitTest` 步骤（首轮 continue-on-error 观察）。
### Q47 CI 存在与代码无关的瞬时插件解析失败
- 现状：曾出现 `Plugin [id: 'org.jetbrains.kotlin.android', version: '2.4.20'] was not found`（配置阶段 18 秒失败）；`settings.gradle.kts` 的 `pluginManagement` 只有 google / mavenCentral，且不在 M1 可改范围。
- 影响：需重推触发新 run；installation token 无 re-run 权限。
### Q48 B站直播搜索的 Wbi 签名未实现
- 现状：`search` 降级为「推荐 + 前 6 个父分区首页」聚合后的本地关键词过滤，capabilities 标注 `searchIsLocalFilter`。
- 原因：Wbi 签名属平台风控，可行性文档刻意不记录算法，红线禁止实现绕过风控的逻辑。
- 影响：搜索结果不完整，无法翻到远端结果。
- 建议：主人拍板是否允许实现 Wbi 签名；否则 v1.0.0 保持本地过滤。
### Q49 斗鱼播放地址需要请求签名
- 现状：capabilities.playUrls = false，只做分区 / 列表 / 详情；留 `DouyuStreamSigner` SPI 占位。
- 原因：`did / tt / auth / enc_data` 的生成属风控签名，开放 API 不提供流地址。
- 影响：斗鱼房间页只能看状态，不能播放。
- 建议：主人拍板是否允许实现签名；若不允许，斗鱼在 v1.0.0 定位为「仅浏览」。
### Q50 虎牙 HLS 线路匿名 403 与 http 明文流（Q2）
- 现状：虎牙 FLV 把 http 改写为 https 实测 200（Content-Type video/x-flv），可用；HLS（`stream.hls.multiLine`）http 与 https 均 403，本片一律标记不可用并在 UI 禁用。
- 影响：虎牙只能用 FLV 播放；需要明文放行时受 Q2 阻塞。
- 建议：Q2 拍板是否放行明文（需改 app 的 network_security_config，属禁区）；或确认虎牙 HLS 是否需要特定 UA / 参数。
- 决定（lead，2026-12-08）：v1.0.0 不放行 http 明文流。虎牙只用 https FLV 多线路，自定义地址只接受 https HLS / FLV；明文放行要改 app 资源（Q55），推到 1.1。
### Q51 虎牙弹幕握手未在本机验证
- 现状：按可行性文档字段形态实现（Tars 二进制 + 两条 WupReq + RegisterGroupReq + 60 秒心跳 + S2C_MsgPushReq 映射）；本机匿名探测连接成功但 12 秒内无任何回包。
- 影响：字段 tag 可能与真实协议不一致，弹幕可能收不到。
- 建议：真机抓包核对 tag；或由主人决定 v1.0.0 先关闭虎牙弹幕。
### Q52 B站弹幕 getDanmuInfo 在本机 IP 恒返回 -352
- 现状：已实现 buvid3 匿名指纹 + Referer / Origin 流程，-352 映射为可读风控错误；本机多种组合均 -352。
- 影响：本机无法验证弹幕链路。
- 建议：真机验证；若普遍 -352，考虑是否需要用户自行提供的 Cookie（Q6）。
### Q53 B站弹幕 protover=3（brotli）未实现
- 现状：认证包固定 protover=2（zlib）；解析器遇到 version=3 直接跳过。
- 影响：若服务端只推 brotli 包，会丢弹幕。
- 建议：真机确认服务端实际下发的 protover；需要时再引入 brotli 解码依赖。
### Q54 PiP / MediaSession 需要改 app manifest
- 现状：本片未做（`app/**` 属禁区）。
- 建议：lead 派单在 app 模块声明 PiP 与 MediaSession 后再接入。
### Q55 明文 http 流放行需要改 app 资源
- 现状：本片只播 https；app 的 network_security_config 属禁区。
- 建议：Q2 拍板后由 lead 在 app 模块按域名白名单最小化放行。
- 决定（lead，2026-12-08）：v1.0.0 不改 app 资源放行明文 http（与 Q50 一致），推到 1.1。
### Q56 直播模块的 HTTP 客户端归属
- 现状：`:feature:live` 自建 OkHttpClient（libs.okhttp 5.5.0），不依赖 `:core:network`（m2-video 正在改）。
- 建议：m2-video 合并稳定后评估是否改用共享 HttpClient，以统一 UA / 超时 / 代理策略。
### Q57 直播平台范围（Q3）待确认
- 现状：抖音 / 快手 / YouTube 仅占位（capabilities 全 false），`ExternalLiveResolver` 留接口。
- 建议：主人确认首批是否追加抖音 / 快手 / 自定义 YouTube；YouTube 推 1.1（Q15）。
- 决定（lead 暂定，2026-12-08）：v1.0.0 首批 = B站 / 虎牙 / 斗鱼 + 自定义地址；抖音 / 快手 / YouTube 保持占位并推到 1.1；斗鱼弹幕与搜索不做（不降级 TLS）。理由：抖音需 ttwid + a_bogus、快手需 Cookie 与约 6 分钟指纹签名、YouTube 私有端点带 expire 且绑客户端 IP，超出 v1.0.0 工期与稳定性要求。主人早前拍板首批含抖音 / 快手 / 自定义 YT，此处按可行性收敛。
- 决定（主人 2026-12-08 原话「直播首批平台范围就按你的来」）：采纳上面的 lead 暂定方案，不再等确认。v1.0.0 首批 = B站 / 虎牙 / 斗鱼 + 自定义地址（自定义地址可解析 YT）；抖音 / 快手 / YouTube 保持占位推到 1.1。
### Q58 Mega 匿名接口的长期可用性
- 现状：M3 自研实现依赖 g.api.mega.co.nz 的公开协议（动作名、字段名、错误码），行为事实来自 docs/pandl-behavior.md §3.5；fixtures 里的向量是自生成的，不含真实响应。
- 影响：接口字段或错误码变化时需要更新 MegaApiClient / MegaErrorMapper 与 fixtures，本机无法预判。
- 选项：A 真机回归后把脱敏的真实响应补进 fixtures；B 保持只测自生成向量。
### Q59 任务 JSON 持久化了 Mega 分享与节点密钥
- 现状：DownloadTask.nodeMeta 会写入 filesDir/downloads/tasks/<id>.json，其中包含 Mega 分享密钥与节点密钥（文件夹内节点续传必须重建节点密钥）；日志、通知与 UI 均不出现（UI 用 ProviderHttp.redact 去掉 query 与 fragment）。
- 影响：应用私有目录被导出（备份、root）时密钥会随之泄露；删除任务会同时删除 JSON 与 .part。
- 选项：A 增加「清除任务记录」入口；B 备份时排除该目录；C 不落盘、续传时重新解析链接（需重新拉文件夹树）。
- 决定（lead，2026-12-08）：选 B。任务 JSON 继续落盘以支持续传，同时在 `core/ui/src/main/res/xml/backup_rules.xml`（API ≤ 30）与 `data_extraction_rules.xml`（`cloud-backup` + `device-transfer`）中排除 `files/downloads/tasks` 与 `files/downloads/parts`。A 的「清除任务记录」入口留到 M6 与历史清空一并评估；C 不采纳（文件夹续传需重新拉树）。root 导出场景无法用应用侧规则覆盖。
### Q60 Android 15 dataSync 前台服务 6 小时上限的真机实测
- 现状：targetSdk 37，dataSync 前台服务 24 小时内累计 6 小时上限适用；Worker 内用 ForegroundBudget（5h45m）主动降级为普通后台 Work 续传。
- 影响：阈值是否足够、后台续传是否被系统进一步限制，只有真机能确认。
- 待验证：见 docs/ADR-files-implementation.md §9 第 6 项。
### Q61 MediaStore Downloads 落盘的重名与崩溃清理
- 现状：publish 用 MediaStore.Downloads + RELATIVE_PATH=Download + IS_PENDING，查重后重名追加 " (1)"；写入失败会删除脏 Uri。
- 影响：部分 OEM 的重名探测可能与实际写入竞争；IS_PENDING 期间进程被杀可能留下占位条目。
- 待验证：真机重名、杀进程后残留条目清理。
### Q62 gradle/libs.versions.toml 的 M3 增量
- 现状：M3 在 [versions] 追加 work = "2.12.0"，在 [libraries] 追加 androidx-work-runtime-ktx；未加 plugin 别名，未改已有条目。
- 影响：其它分支（m2-video 等）若同时改 catalog，合并时可能冲突。
- 建议：lead 合并时只保留本分支新增的两行。
### Q63 单元测试未纳入 CI 门禁
- 现状：.github/workflows/build.yml 只执行 :app:assembleDebug，不执行任何 test 任务；M3 的 15 个测试类 / 68 个用例由本机 kotlinc + JUnitCore 验证通过。
- 影响：后续改动可能让单测编译或断言失效而不被 CI 发现。
- 选项：A 后续里程碑给 CI 加 test 任务（需 lead 决定是否改 workflow）；B 保持现状，测试仅作本机自证。
- 决定（lead，2026-12-08）：在 .github/workflows/build.yml 增加 `testDebugUnitTest` 步骤，首轮 continue-on-error: true 观察是否全部通过，全绿后改为门禁。
### Q64 标记层恒排在渲染链最后，几何操作不作用于标记
- 现状：Pipeline.steps 把标记层拼到 base 之后，保证调色不改标记颜色；代价是标记之后的裁剪 / 旋转 / 翻转 / 调整尺寸不会变换已画的标记。PhotoViewModel.applyOp 目前在已有标记层时拒绝新的几何操作并提示。
- 选项：A 保持拒绝（当前，输出不会错，但用户必须先删标记）；B 给 MarkupGeometry 加随几何变换的坐标映射，让标记跟着裁剪 / 旋转；C 把标记改为按顺序渲染（调色会作用到标记像素上）。
- 影响：B 最符合直觉，但要重写归一化坐标的变换（含旋转后的矩形 / 箭头朝向）；C 会让黑白滤镜把红色标记也变灰。
- 决定（lead，2026-12-08）：选 A，保持「已有标记层时拒绝几何操作」。B 要重写归一化坐标变换（含旋转后的矩形 / 箭头朝向），C 会让滤镜改标记颜色；v1.0.0 不需要，1.1 再评估 B。
### Q65 调色 / 滤镜与标记层没有自动化测试
- 现状：ToneProgram、ColorMatrixMath、Lut3D、LutFilters、Pipeline、MarkupGeometry 都是纯 Kotlin，但 CI 不跑单测（见 Q24），本片只由 CI 编译覆盖；本机禁止跑 Gradle，无法自证。
- 选项：A 由 lead 在 workflow 加 :feature:photo:testDebugUnitTest 后补断言；B 等 M6 统一补测试任务。
- 影响：矩阵 / LUT 的数值正确性、色温方向、强度混合、标记归一化坐标都只有真机目视验证。
- 决定（lead，2026-12-08）：选 A。由 m5-photo3 追加纯 Kotlin 单测（ColorMatrixMath / Lut3D / ToneProgram / MarkupGeometry，不依赖 Android），lead 在 CI 加单元测试步骤（见 Q63）。
### Q66 「应用到全部」把标记层套到长宽比不同的图片上会变形
- 现状：标记坐标按宽高分别归一化，线宽按 min(w, h) 缩放；批量套到长宽比不同的图片时，圆 / 箭头 / 文字会按比例拉伸，位置相对不变。
- 选项：A 保持（与主流修图 App 的批量行为一致）；B 批量时只应用调色链，跳过标记层；C 用等比缩放 + 居中映射。
- 影响：A 零改动；B 需要在 applyToAll 里过滤 Markup 步骤；C 需要在 MarkupGeometry 增加目标尺寸参数。

## 三、M5 追加（2026-12-08）

### M5 已做决定（已落地，供追溯）

- `.github/workflows/build.yml` 的「按需安装 NDK 与 CMake」条件由 lead 授权增加 `[ -f native/enhance/src/main/cpp/CMakeLists.txt ]`（仅此一行），使 CI 真的编出 `libenhance.so`；见 `docs/ADR-tools-native-implementation.md` §2.5。
- `:native:enhance` 的 externalNativeBuild 采用探测式启用（`-PenhanceNative=true|false|auto`，默认 auto 时要求 SDK 目录下同时存在 `ndk/26.1.10909125` 与 `cmake/3.22.1`），探测结果写入 `BuildConfig.ENHANCE_NATIVE_BUILT`。

### Q67 Real-ESRGAN 权重许可未核对

- 现状：`realesr-general-x4v3`（`model.param` 6,339 字节 + `model.bin` 2,435,272 字节）按需下载，不随 APK。`feature/tools/src/main/assets/enhance_models.json` 里 `licenseSpdx=NOASSERTION`、`licenseVerified=false`，模型管理页在下载前弹窗展示许可与来源并提示「该权重许可尚未核对，暂不提供下载」。事实：上游 README 无 License 段；DIV2K / Flickr2K / OST 训练数据许可未核；`native/enhance/src/main/cpp/THIRD_PARTY_LICENSES.md`（随旧项目迁入）把它记为 BSD-3-Clause。`docs/licenses-audit.md` §4.1 的口径是「许可未声明，核清前不打包」，本次不打包。
- 选项：A 核清上游与训练数据许可后再开放下载；B 维持现状（不打包、按需下载、下载前确认）；C 暂不提供该权重下载。
- 决定（lead，2026-12-08）：选 C——许可核清前**不提供**该权重下载。已落地：`feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/ui/ModelScreen.kt` 在 `licenseVerified == false` 时禁用「下载 / 重新下载」按钮与确认弹窗的「同意并下载」，文案改为「该权重许可尚未核对，暂不提供下载」「许可未核对，暂不可下载」。因此 v1.0.0 的 A13 超分（工具 Tab 与修图 Tab）在 Real-ESRGAN 权重许可核清并把 `licenseVerified` 置 true 之前不可用；RIFE 补帧（A12）不受影响。核清后只需把清单里 `licenseVerified` 改 true 并回填真实 URL（见 Q68），无需改代码。
- 备注：Practical-RIFE 权重 `rife-v4.6` 许可为 MIT（hzwer/Practical-RIFE），已核对。

### Q68 模型下载 URL 为占位，上线前必须替换

- 现状：`enhance_models.json` 两个模型的 `url` 指向 GitHub Release（cysakiovo/saki-LinkDeck，tag `models-v1`）占位地址，`fallbackUrls` 为阿里云 OSS 占位，`placeholder=true` 并带 `todo` 字段；`sha256` 与 `sizeBytes` 是旧项目真实模型文件的值（`model.bin` 8fdd6052f8931091164a570ee7b5c5b2d1dcd991112d464eb9ae1a5b52ece553 / 2,435,272；`model.param` 2611415cdfc93813ca61e3375301139710f02171db991dfd3074a56a960db1d3 / 6,339；`flownet.bin` f334ed2260149ce0188a6dcf049844e8b0cdd912e01cbcfb63553157d2508958 / 10,614,320；`flownet.param` 724569596bcd1e7b9fa50455c604777ebed99746d2ef40aa86e31b5725f1053c / 16,532）。
- 选项：A 上传模型到 GitHub Release 并回填 url；B 用阿里云 OSS 作主源、GitHub 作备源；C 两者都配。
- 影响：占位期间下载必然失败（界面显示失败原因，工具显示「需要先下载模型」）；回填后必须重新核对 sha256 与 sizeBytes。

### Q69 内存预算仍是推算值，线程数与 FP16 未接设置（A16）

- 现状：`EnhanceGuard.ENHANCE_DEFAULT_BUDGET_BYTES` = 384 MB（384 * 1024 * 1024）是旧项目的推算值，管线与图片通路都用它做 `fitsUpscaleBudget` / `fitsInterpolateBudget` 前置检查；`EnhanceTuning` 的线程选项与 FP16 开关尚未接入设置页（`threadOptions`、`normalizeThreadChoice`、`fp16Effective` 已就位）。
- 选项：A Slice 2 按真机实测重写预算（按机型分档）；B 保持 384 MB 并在超预算时提示；C 接入设置页暴露线程数 / FP16。
- 影响：预算过小会拒绝本可处理的大图，过大可能 OOM（原生侧 std::bad_alloc 被吃掉并返回 false，只表现为失败）。

### Q70 Slice 2 完成度与验收口径

- 现状：A12 工具条目 `enhance.interpolate` 已登记并指向视频 Tab，管线已支持 targetFps 补帧（≤120），但未按 Slice 2 完整验收；A14 局部预览增强未实现；A20 已按 Photo Picker / SAF 实现；A21 的 `GallerySaver` 接口与 `MediaStoreSaver` 实现已就位（`com.saki.linkdeck.feature.tools.save`），修图 Tab 尚未接入（`feature/photo` 是本片禁区）。
- 选项：A Slice 1 只验收 A13 / A17，A12 / A14 留到 Slice 2；B 在 Slice 1 里补 A12 验收。
- 影响：需要 lead 确认 Slice 1 的验收口径，以及 feature/photo 接入 `GallerySaver` 的时机。

### Q71 前台服务 onTimeout 降级续跑未真机验证

- 现状：`EnhanceService` 同时 override `onTimeout(int)` 与 `onTimeout(int, int)`，收到时限后 `stopForeground(STOP_FOREGROUND_DETACH)` 并继续跑，任务状态标记 degraded，完成时用普通通知收尾。
- 选项：A 真机（targetSdk 37）验证时限触发与续跑；B 时限后改为暂停并等待用户重新启动。
- 影响：detach 后进程被回收的风险与续跑是否被系统允许需实测；本机无法验证。

### Q72 ncnn 与 glslang 预编译库的上游 commit 未记录

- 现状：`third_party/ncnn/arm64-v8a/lib/libncnn.a` 等预编译静态库取自 `ncnn-20261020-android-vulkan.zip`（版本号 20261020），未记录发行包 sha256 与上游 commit；`libglslang.a`（6,551,502 字节，41 个目标文件）与 `libglslang-default-resource-limits.a`（52,654 字节）同包。
- 选项：A 记录发行包 sha256 与上游 commit；B 改为从源码构建（CI 构建时间与成本上升）。
- 影响：可复现性；分发时需要能指明这些二进制的来源与许可（许可全文已随源码保留）。

### Q73 内存预算改为运行时推导，每像素系数仍为推算值

- 现状：Slice 2 新增 `EnhanceBudget`（`feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceBudget.kt`），预算从固定 384 MB 改为 `ActivityManager.getMemoryInfo().availMem * 0.35` 并夹在 96 MB–384 MB 之间；`EnhancePipelineImpl` 的三处预算检查（`fitsUpscaleBudget`、`fitsInterpolateBudget`、`suggestTileSize`）与 `ImageUpscaler` 的单图检查均改用该值。`EnhanceGuard` 里的每像素字节系数（UPSCALE_NATIVE_BIG 48、KOTLIN_SRC 6、KOTLIN_UPWORK 12、INTERPOLATE_NATIVE 9、INTERPOLATE_NCNN 36、INTERPOLATE_KOTLIN 12）仍是旧项目的推算值。
- 选项：A 真机实测峰值内存后按模型重写系数；B 保留推算系数，只调比例 0.35。
- 影响：系数偏大则浪费可用分辨率（分块变多、变慢），偏小则在低内存设备上 OOM（原生侧 `std::bad_alloc` 被吃掉返回 false，表现为任务失败）。需真机实测，见 ADR §5。

### Q74 Slice 2 完成度与修图 Tab 接入

- 现状：A12 目标帧率预设已改为 0 / 60 / 90 / 120（管线约束 ≤120）；A14 局部预览已加开关（`previewSeconds = 5`，`EnhanceService.runVideo` 已透传给 `EnhanceJob`）；A16 线程数与 FP16 已接设置页 `enhance.settings`（`EnhanceSettings` + `EnhanceSettingsScreen`，在 `EnhanceNative.init()` 前后调用 `applyTuning()`）；A20 图片与视频均提供 Photo Picker 与 SAF 两条入口；A21 视频结果已支持「保存到相册」（`MediaStoreSaver.saveVideo` → Movies/LinkDeck）与 SAF 另存为（`CreateDocument("video/mp4")`）。修图 Tab 仍未接入 `GallerySaver`（`feature/photo` 是本片禁区）。
- 选项：A 由 lead 在修图 Tab 接入 `com.saki.linkdeck.feature.tools.save.GallerySaver`；B 保持两套落盘实现。
- 影响：接入后图片/视频落盘逻辑可复用，避免重复实现；本片不越界修改。

## M5 媒体工具（feature/tools/media，m5-media 分支）待决问题

1. A09 提取音频：Media3 1.11.1 不含 MP3 编码器，当前只输出 AAC/m4a 并在 UI 明示。是否接受该限制，或允许后续引入第三方 MP3 编码（需另行评估许可）？
2. A10 无损封装转换：Media3 默认 muxer 只能写 MP4，输出容器固定 MP4（可无损去掉不兼容的源容器）。是否需要 MKV / WebM 输出？如需要，需评估 media3-muxer 之外的方案。
3. Media3 版本固定 1.11.1（最新稳定版），1.12.0-rc01 未采用。是否在 v1.0.0 冻结前允许升级？
4. 无损裁剪依赖 Transformer 的实验性开关（experimentalSetMp4EditListTrimEnabled / experimentalSetTrimOptimizationEnabled），只在单段 MP4 上可能生效；结果页会回报实际路径与 optimizationResult。是否接受实验性 API 带来的播放器兼容性风险（部分播放器不认 edit list，会从裁剪起点前的关键帧开始播）？
5. 截帧与完整性校验使用 media3-inspector-frame 与 media3-inspector（UnstableApi）。是否接受在 v1.0.0 使用 UnstableApi？
6. A11 完整性校验不覆盖 AVI / ASF / RealMedia（Media3 Extractor 不支持），已在 UI 明示。是否需要额外覆盖，或维持明示即可？
7. 单测已写（src/test），但 CI 当前只跑 :app:assembleDebug，不编译 test 源码，本 Slice 单测未执行。是否需要新增 test job（.github/workflows/** 在本任务禁区内，未改动）？
8. media3-transformer 的调试/诊断开关（setUsePlatformDiagnostics）未开启；如真机排查导出问题需要，是否允许在 debug 构建开启？
### Q75 Release 资产未附 `.sha256` 时不做完整性校验
- 现状：应用内更新在 release 里找到 `<apk>.sha256` 或同名 `.sha256` 时才校验；找不到时照常下载并在更新页提示「发布未提供校验值」。
- 决定：不内置签名指纹校验（签名由 CI 与系统安装器负责），保持提示即可。
- 影响：若下载链路被劫持，App 只会提示无校验值，不会拦截；建议 release 流程固定产出 `.sha256` 资产。
### Q76 前台服务 `onTimeout` 只覆写 2 参重载
- 现状：targetSdk 37 要求前台服务实现超时回调；本机无 Android SDK，无法核对 API 36 新增的 3 参重载签名。
- 决定：`UpdateService` 只覆写 `onTimeout(startId: Int, fgsType: Int)`，超时后 `stopForeground(STOP_FOREGROUND_REMOVE)` 并在更新页提示已降级为后台下载。
- 影响：若 3 参重载不回调 2 参版本，超时降级不会触发（下载仍在协程里继续）；真机验证清单里需覆盖超长下载场景。
### Q77 语言切换在 API 31–32 置灰
- 现状：语言切换用 `android.app.LocaleManager.applicationLocales`（API 33+），minSdk 为 31。
- 决定：API 31–32 时该项置灰并在摘要写明原因，不做 `AppCompatDelegate.setApplicationLocales` 回退（会引入新依赖）。
- 影响：Android 12 及以下用户只能跟随系统语言。
### Q78 增强参数因 `:native:enhance` 缺失整组置灰
- 现状：`settings.gradle.kts` 没有 `:native:enhance`，`native/` 目录为空；设置页用反射探测 `com.saki.linkdeck.enhance.EnhanceEngine` 判断可用性。
- 决定：探测不到时线程数 / FP16 / 后端三项整组置灰并写明原因；偏好值仍可写入 DataStore。
- 影响：等 M5 native 落地并提供探测类名后，需回来更新 `EnhanceAvailability.ENGINE_CLASS` 与可用性判定。
### Q79 缓存清理未调用 Coil 磁盘缓存 API
- 现状：本机 Gradle 缓存里没有 coil jar，无法核对 `DiskCache` 清理接口签名。
- 决定：清缓存只调 `ThemeModule.imageLoader.memoryCache?.clear()` 并递归删除 `cacheDir/theme_bg` 目录内容。
- 影响：若 Coil 磁盘缓存目录与 `cacheDir/theme_bg` 不一致，图片磁盘缓存会残留（统计值可能偏小）；真机验证清单需核对清理前后目录大小。
### Q80 M6 单测未纳入 CI
- 现状：CI 只跑 `:app:assembleDebug`，不编译 `src/test`；新增的 5 个单测文件（公告解析 / 版本过滤、免责声明版本判定、版本比较与 ETag、缓存统计）未在 CI 执行。
- 决定：本轮只在交付报告里列出单测清单与本机可跑方式，不改 `.github/workflows/**`（禁区）。
- 影响：单测正确性由代码审查保证；若后续要入 CI，需 lead 在 workflow 里加 `testDebugUnitTest` 任务。
### Q81 C01 联盟推广文案与链接（已关闭）
- 现状：`me/promotion/Promotion.kt` 原本只有数据模型与列表组件，`PromotionRepository.items` 为空列表。
- 决定（主人 2026-12-08）：复用旧版 saki-VideoCut 工具页的三条推广链接与卡片文案（GINKA API / 瑶瑶领先 / 柚子兔网络），填入 `PromotionRepository.items`；`PromotionSection` 挂到「我的」页 Miuix 与 Material 两套 UI 的末尾，点击用系统浏览器打开。
- 决定（主人 2026-12-08 原话「新文案你自己看着写根据之前的」）：不再等主人提供新文案 / 链接 / 来源说明，沿用旧版风格由 lead 定稿；本条到此关闭，不再新增待确认。
- 影响：三条链接带推广参数，已在免责声明 v2 第 8 条声明应用不对其内容与服务负责；每条的来源说明写在 `sourceNote`。
### Q82 免责声明 Gate 需要 app 模块接线
- 现状：首次启动必须弹窗并点「同意」才进主界面，`DisclaimerGate` 需包住 `MainActivity` 的全部内容。
- 决定：已按 lead 授权只改 `app/src/main/java/com/saki/linkdeck/ui/MainActivity.kt`（公告 / 免责声明路由换成真实页面、最外层包 `DisclaimerGate`），未动 `ThemeModule.ensureInitialized()`、背景层、底栏与头像入口。
- 影响：若后续重构 `MainActivity` 的 NavDisplay 外层结构，需保持 `DisclaimerGate` 仍在最外层，否则会绕过同意流程。
### Q83 GitHub 匿名 API 限流与 6 小时检查间隔
- 现状：更新检查匿名调 `https://api.github.com/repos/cysakiovo/saki-LinkDeck/releases/latest`，不带任何 token；最小间隔 6 小时，用户手动「检查更新」可强制刷新。
- 决定：限流或网络异常时回退上次缓存的 release 并显示错误，不重试、不排队。
- 影响：同一出口 IP 下多设备共享 60 次/小时额度，强制刷新过多会暂时拿不到新版（界面已有错误提示）。
### Q84 增强参数可用性判定已对齐 M5 native 入口（更新 Q78）
- 现状：`origin/integration/v1.0.0` 已合入 `:native:enhance`（tip d1667d9），真实入口是 Kotlin object `com.saki.linkdeck.enhance.EnhanceNative`（`available()` / `setThreadsSafe()` / `setFp16Safe()` / `backendSafe()`），仓库里没有 `EnhanceEngine`；m6-me 的基线 6edce72 早于该合入，本分支 classpath 里没有该模块。
- 决定：`EnhanceAvailability` 改为按 `ENGINE_CLASSES`（`EnhanceNative` → `EnhanceEngine`）反射探测类是否在，并用反射调用 `available()` 判断原生库是否真正可用（在 IO 线程调用，反射失败按可用处理）；`BACKEND_OPTIONS` 收敛为 `auto / cpu / vulkan`（当前构建 Vulkan 编译期关闭）。本分支仍判定不可用，线程数 / FP16 / 后端三项整组置灰并写明原因。
- 影响：lead 把 m6-me 合入含 `:native:enhance` 的 integration 后，设置页会自动点亮三项；偏好值仍只写 DataStore（`enhanceThreads` / `enhanceFp16` / `enhanceBackend`），真正下发到引擎由 m5-native 负责。
### Q85 更新 provider 用 FileProvider 子类规避清单合并冲突
- 现状：app 已声明 authority 为应用包名加 `.fileprovider` 的 `androidx.core.content.FileProvider`（meta-data `@xml/filepaths`）；feature/me 再声明一个同名类、不同 authority 的 provider 时，清单合并器按 `android:name` 把两个 `<provider>` 当成同一元素，`:app:processDebugMainManifest` 报 `Attribute meta-data#android.support.FILE_PROVIDER_PATHS@resource value=(@xml/filepaths) ... is also present at [:feature:me] ... value=(@xml/update_file_paths)`（CI run 48011364565）。
- 决定：feature/me 改用子类 `com.saki.linkdeck.me.update.UpdateFileProvider`（`class UpdateFileProvider : FileProvider()`），authority 仍为应用包名加 `.updateprovider`，paths 仍只暴露 `cacheDir/updates`；不动 app/**。
- 影响：`FileProvider.getUriForFile(context, authority, file)` 按 authority 解析 provider，运行时行为不变；后续若再新增 provider，同样需要独立子类名。

### Q86 免责声明文案按旧版重置为 v2（已关闭）
- 现状：v1 初稿未随任何版本发布；主人要求按旧版 saki-VideoCut 的「安全声明」重置一版。
- 决定（主人 2026-12-08）：文案 v2 共 8 条（源码公开与授权 / 隐私保护 / 内容版权 / 免责声明 / 许可声明 / 提取限制 / AI 模型 / 推广链接），删去旧版专属内容（SESSDATA、鸣谢名单、PolyForm 非商用条款），许可改为本仓库的 GPL-3.0；`DisclaimerContent.CURRENT_VERSION` 升到 2，内置资产改为 `app/src/main/assets/disclaimer_v2.md`，单测同步改为断言 2。
- 影响：已同意 v1 的安装（仅开发机上的测试包）会重新弹确认；v1 资产已删除，变更记录在 `docs/DISCLAIMER.md`。

### Q87 Release 签名改为本地签名（已关闭）
- 现状：计划书 DoD 要求「Release 由 CI 签名」，需要仓库配置 4 个签名 secrets。
- 决定（主人 2026-12-08）：v1.0.0 由维护者用本地密钥库 `/root/work/_apps/_keystore/saki-release.jks`（别名 `saki`，与旧版 saki-VideoCut 同一证书）签名 CI 产出的未签名 Release APK；`release.yml` 的标签门禁从「未配置签名即失败」改为「warning 并跳过创建 Release」，签名后手动上传到 GitHub Release。步骤见 `docs/RELEASE.md` 第 6 节。
- 影响：DoD 第 1 条「Release 由 CI 签名」对 v1.0.0 不成立，改为本地签名 + `SHA256SUMS`；配置 secrets 后 CI 签名路径仍可用。

### Q88 网盘任务 JSON 明文保存分享链接密钥（接受现状，1.1 整改）
- 现状：`feature/files/src/main/java/com/saki/linkdeck/feature/files/data/TaskStore.kt:84-94` 把 Mega 分享链接（fragment 即密钥）、passcode、`nodeMeta` 里的 key 以明文 JSON 写入 `filesDir/downloads/tasks`，用于断点续传与任务列表恢复。备份与设备转移已排除（`core/ui/src/main/res/xml/backup_rules.xml:14-15`、`core/ui/src/main/res/xml/data_extraction_rules.xml:9-15`），只有取得 root 或应用数据目录可读时才能拿到。
- 决定（2026-12-08）：v1.0.0 接受现状并在 README「已知限制」写明；改动需同时改 `TaskStore` / `TaskModels` 与旧任务迁移，回归风险大于收益。
- 影响：1.1 用 Android Keystore 做字段级加密（密钥只存 Keystore，密文落盘），迁移时对旧任务一次性解密重写；加密后若 Keystore 丢失则任务不可恢复，需在 UI 提示「清除任务列表」。
## 四、M5 修图 Slice 3 追加（m5-photo3 分支，2026-12-08）

### 已做决定（供追溯）

- Must 12「一键设为 App 背景」：空 OpLog 也走同一条导出路径（不复用源 Uri），统一为 JPEG q92、最长边 4096 px、StripAll EXIF。理由：EXIF 方向与编辑器预览一致、分辨率与体积可控、背景文件不带 GPS。
- Must 12 不调用 imageStore.delete 删除旧背景：任务书要求删除只归「我的 → 个性化」管；只在本次导入成功但写主题失败时回收自己刚导入的那一份。
- 取色器取色不写入 OpLog（非破坏性操作），不参与撤销 / 重做与导出。
- Q64 选 A（已有标记层时拒绝几何操作，1.1 再评估 B）；Q65 选 A（补纯 Kotlin 单元测试，不新增依赖）。

### Q89 解码不应用 EXIF 方向
- 现状：SafeBitmapDecoder 解码不按 TAG_ORIENTATION 旋转（exif/ExifTools.kt 只读取方向），编辑器预览、导出与设为背景三者像素一致，但相机竖拍照片会侧躺。
- 选项：A 在 SafeBitmapDecoder 统一按方向旋转（预览 / 导出 / 背景一起改，需回归修图前两片与 cropper）；B 只在导出与设为背景时旋转；C 维持现状。
- 影响：选 A 会改变既有导出像素方向，需要重新验证导出、裁剪与标记坐标。

### Q90 旧背景文件不清理
- 现状：每次「设为 App 背景」都会在 filesDir/theme/bg 新增一份文件，旧背景文件只由个性化页在导入新图时删除，本入口不删（任务书约束）。
- 选项：A 在个性化页加「清理未引用背景」；B 主题侧记录引用计数；C 维持现状。
- 影响：长期使用会累积文件（每份约 1–6 MB）。

### Q91 背景导出的格式与参数
- 现状：固定 JPEG q92、最长边 4096 px、StripAll EXIF；确认框只给模糊 / 压暗 / 亮度 / 饱和度四项，未提供个性化页的缩放 scale 与焦点 focusX / focusY。
- 选项：A 保持固定口径；B 增加 WebP 或保留 EXIF 选项；C 确认框补 scale 与 focus 两项。
- 影响：B 会增加导出分支并改变体积口径；C 需要在确认框里做裁切预览。

### Q92 取色器取的是预览位图
- 现状：取色在不超过 2 MP 的预览位图上取（预览可能已降采样），与全分辨率原图同一点的颜色可能有细微差异，长按 3×3 均值同样基于预览像素。
- 选项：A 维持（快、无额外解码）；B 记录归一化坐标后在全分辨率上重新取样（需二次解码，受 MemoryBudget 约束）。
- 影响：选 B 取色更准，但每次取色都要解码原图，交互成本高。

### Q93 一次性撤销只存在内存
- 现状：「恢复之前的背景」把上一份 BackgroundSpec 记在 PhotoViewModel 内存里，进程重启后丢失，且只保留一份。
- 选项：A 维持；B 把上一份背景持久化到 DataStore（需在 core/data 加键，属本片禁区）。
- 影响：选 B 可跨进程撤销，但要改 core/data。

### Q94 单元测试覆盖范围与 CI 门禁
- 现状：交付 C 的 7 个测试类只覆盖纯数值层（ColorMatrixMath / Lut3D / LutFilters / ToneProgram / Pipeline / MarkupGeometry / ColorPickerMath），MarkupRenderer / ToneRenderer / BitmapOps 等依赖 android.* 的渲染层未覆盖；CI 的 testDebugUnitTest 目前是观察期步骤（失败不拦门）。
- 选项：A 维持观察期；B 升为拦门步骤；C 另加 Robolectric（需新依赖，违反硬约束）。
- 影响：选 B 能在合入后持续保证测试可编译可运行，但会拉长 CI 时长。
- 决定（lead，2026-12-08，主人授权自行决定）：采纳 B。依据：v1.0.0 标签 run 48026696040 与 main run 48026673304 的 `testDebugUnitTest` 均已 success，观察期目标达成。已改 `.github/workflows/build.yml`：步骤改名「运行单元测试（拦门）」并删除 `continue-on-error: true`（保留 3 次重试以吸收 Maven Central 偶发 429）。渲染层仍未覆盖，1.1 再评估 Robolectric（需主人批准新增依赖）。本条关闭。

## 五、主人拍板与 lead 自决（2026-12-08）

> 主人原话（m01864）：「直播首批平台范围就按你的来，新文案你自己看着写根据之前的，性能优化看着做就行，123网盘可以推到1.1，尽快出安装包」

### Q95 性能优化范围（不再等性能目标数值）
- 现状：`docs/BASELINE.md:64-73` 的性能基线全空，`docs/perf/` 不存在；此前一直等主人给性能目标数值（冷启动、帧率、内存）。
- 决定（主人 2026-12-08 授权 lead 自行决定）：v1.0.0 不新增专项性能优化，保留已落地的运行时约束——修图预览 ≤2 MP / 导出 ≤48 MP 的 `MemoryBudget`、解码可取消与进度、列表与解析走 IO 协程、长任务走前台服务通知。性能目标数值推迟到真机实测后再回填 `docs/BASELINE.md`，不在 v1.0.0 发布前阻塞发布。
- 影响：发布前不做性能门禁；真机实测后按实测值补基线。

### Q96 123 网盘支持推到 1.1
- 现状：网盘聚合提取按 PanDL 思路自研，已支持 Mega 等；123 网盘未接入。
- 决定（主人 2026-12-08 原话「123网盘可以推到1.1」）：v1.0.0 不接入 123 网盘，1.1 再做。
- 影响：文件 Tab 的网盘列表不含 123；1.1 接入时同样遵守「只参考行为事实、不复制代码」的合规红线自研。

### Q97 v1.0.0 发布目标改为「尽快出安装包」
- 决定（主人 2026-12-08）：发布优先级高于剩余打磨项；本轮剩余待办按「出可安装的 Release APK」收敛：合入 m5-photo3 → CI 绿 → 本地签名出包 → 合入 main → 打 v1.0.0 标签。
- 影响：DoD 中「真机验证」类条目（主题背景、性能基线、更新通道端到端）在 v1.0.0 记为待真机，不阻塞出包；`docs/VERIFY-m7-integration.md` 已按此口径列出 P0 清单。
