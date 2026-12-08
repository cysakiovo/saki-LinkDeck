# 老项目「工具」功能盘点与迁移矩阵

> 计划书 §5.4 步骤 1 产出。**待用户确认后才动手迁移**（§5.4 步骤 2）。
>
> - 调研对象（只读）：`/root/app开发/saki-videocut`（saki-VideoCut，包名 `com.saki.videocut`）
> - 调研日期：2026-12-08
> - 路径基准：本文所有 `路径:行号` **相对旧项目根**；Kotlin 源码统一在 `app/src/main/java/com/saki/videocut/`（下称 SRC）
> - 行数 / 体积均为实测（`wc -l` / `du` / `ls -l`），未执行 `./gradlew`，未改动旧项目

---

## 0. 结论摘要（TL;DR）

1. **字面「工具」Tab 里没有任何处理功能**：它是 3 条第三方联盟推广链接（GINKA API / 瑶瑶领先 / 柚子兔网络），无 native、无本地处理、无图片功能。真正需要迁移的「工具型」功能散落在剪辑页、增强页、文件页与首页二级页。
2. 共盘点 **37 项功能**（工具类候选 29 + 系统/杂项 8），其中 **图片类 8 项**（含 1 项与视频截帧重叠）。
3. 迁移建议分布：**保留 30**（工具 Tab 重写 21 / 归入其它 Tab 或设置 9）、**合并 6**（进修图 5 / 进视频 Tab 1）、**砍掉 1**（推荐工具推广位 3 条）。
4. **三个硬冲突必须先决策**：
   - AI 模型 13 MB 随 APK 打包（`assets/enhance`）↔ 计划书要求「模型不随 APK、按需下载 + sha256 + 许可展示」；
   - Vulkan 编译期被强制关闭（真机路径未验证），`libenhance.so` 只有 CPU 路径；
   - 业务层反向依赖 UI 层（`AppViewModel` 直接 import `ui.BackgroundAnalyzer` / `ui.BgPalette` / `ui.ImageCache`），与 §5.4「业务层不依赖 UI」相悖，必须反转。

---

## 1. 旧项目快照

### 1.1 工程结构

| 项 | 实测值 | 出处 |
|---|---|---|
| 模块 | 仅 `:app`（`rootProject.name = "saki-VideoCut"`） | `settings.gradle.kts` |
| compileSdk / minSdk / targetSdk | 35 / 24 / 35 | `app/build.gradle.kts` |
| NDK / CMake | ndkVersion `26.1.10909125`，CMake `3.22.1`，`cppFlags += "-O2"` | `app/build.gradle.kts:96-117` |
| ABI | `abiFilters += listOf("arm64-v8a")`（注释：预编译 ncnn 只带了 arm64-v8a） | `app/build.gradle.kts:96` |
| Vulkan | `-DENHANCE_ENABLE_VULKAN=OFF`、`-DENHANCE_LINK_VULKAN=OFF`（注释：Vulkan 真机路径未验证，跳过 GPU 初始化避免 native 崩溃绕过 CPU 回退） | `app/build.gradle.kts:99-110` |
| 源码规模 | 146 个 `.kt`（无 Java），共 **33642 行**；`ui/` 29 文件 10804 行 | `wc -l` |
| 架构 | 无 Hilt / 无 Coil / 无 Room；单 `AppViewModel`（1634 行）+ 单一 `UiState`；全 Compose Material3 + 自研 `ui/Theme.kt`（207 行） | 源码 |

### 1.2 依赖（`app/build.gradle.kts:186-205`）

androidx.core-ktx 1.15.0、activity-compose 1.9.3、lifecycle 2.8.7、compose-bom 2024.10.01、material3、material-icons-extended、**media3 1.5.1**（exoplayer / exoplayer-hls / ui / transformer / effect / common）、okhttp 4.12.0、gson 2.11.0、kotlinx-coroutines-android 1.9.0。

> 计划书 §2 已列「计划沿用、尚未迁入」：Media3 1.5.1、ncnn（arm64-v8a 预编译）+ RIFE v4.6 + Real-ESRGAN、okhttp、gson、coroutines —— 与本盘点一致。

### 1.3 native 与体积（实测）

| 资产 | 实测大小 | 路径 |
|---|---|---|
| `libenhance.so`（已 strip，arm64-v8a） | **11,615,784 B（11.6 MB）** | `app/build/intermediates/stripped_native_libs/release/stripReleaseDebugSymbols/out/lib/arm64-v8a/libenhance.so` |
| `libandroidx.graphics.path.so` | 10,096 B | 同目录 |
| 模型 RIFE v4.6 | flownet.bin 10,614,320 B + flownet.param 16,532 B | `app/src/main/assets/enhance/rife-v4.6/` |
| 模型 Real-ESRGAN general-x4v3 | model.bin 2,435,272 B + model.param 6,339 B | `app/src/main/assets/enhance/realesr-general-x4v3/` |
| `assets/enhance` 合计 | **13 MB** | `du -sh` |
| C++ 源码树（含 third_party） | 19 MB（`libncnn.a` 11.5 MB、`libglslang.a` 6.55 MB、`rife.cpp` 173,361 B） | `app/src/main/cpp/` |
| 发布包 | app-beta.apk 48,098,077 B（45.9 MB，1.6.0-beta）；dist/saki-VideoCut-1.7.0-debug.apk 47,653,483 B；dist/saki-VideoCut-1.4.0-debug.apk 59,485,333 B | `app/build/outputs/apk/beta/`、`dist/` |
| 工具推广封面图 | tool_cover_ginka.png 116,666 B、tool_cover_yyssr.png 8,628 B、tool_cover_yzt.png 81,437 B（合计 ≈ 213 KB） | `app/src/main/res/drawable*/` |

无 `jniLibs` 目录，全部 native 由 CMake 构建产出。

### 1.4 权限（`app/src/main/AndroidManifest.xml`）

INTERNET、ACCESS_NETWORK_STATE、WRITE_EXTERNAL_STORAGE（maxSdk 28）、READ_EXTERNAL_STORAGE（maxSdk 32）、READ_MEDIA_VIDEO / READ_MEDIA_IMAGES / READ_MEDIA_AUDIO、FOREGROUND_SERVICE、FOREGROUND_SERVICE_MEDIA_PROCESSING、FOREGROUND_SERVICE_DATA_SYNC、WAKE_LOCK、POST_NOTIFICATIONS、REQUEST_INSTALL_PACKAGES。

> 与新基线（minSdk 31 + 修图走系统 Photo Picker 不申请存储权限）冲突：迁移时改为 Photo Picker / SAF，删除 legacy 存储权限分支。

---

## 2. 字面「工具」Tab 的真实内容

底部导航 5 项定义在 `app/src/main/java/com/saki/videocut/ui/AppShell.kt:101-106`（HOME / FILES / **TOOLS** / HISTORY / ME），Tab 枚举 `AppState.kt:72-78`；内容分支 `ui/AppShell.kt:433-437`（`Tab.TOOLS -> ToolsScreen`）。全屏页分支 `ui/AppShell.kt:212-225`（Player / Editor / Enhance），个性化与设置 `ui/AppShell.kt:186-189`。

| ID | 功能 | 入口 | 核心实现 | 依赖 | 体积 | UI 反向依赖 | 已知问题 |
|---|---|---|---|---|---|---|---|
| C01 | **推荐工具（联盟推广链接，3 条）**：① GINKA API（AI 模型中转站）② 瑶瑶领先 ③ 柚子兔网络 | `app/src/main/java/com/saki/videocut/ui/ToolsScreen.kt:118`（`ToolsScreen`），列表数据 `:66-115`，卡片 `:161`，封面 `:224` | `ui/ToolsScreen.kt`（281 行）；文案 `app/src/main/res/values/strings_tools.xml`（含 values-en / ja / zh-rTW） | 无 native、无第三方库；系统浏览器 `startActivity`（`:263`）、`ClipboardManager`（`:273`） | 封面图 ≈ 213 KB | 纯 Compose Material3 | 推广文案含「梯子」「刷外网视频」等表述；页脚自带免责声明「以上均为第三方服务，与本应用无隶属关系」；与新项目定位无关且有合规观感风险 |

**结论：字面「工具」Tab 无任何可迁移的处理能力。** 下面 §3 起盘点的是「工具型候选」功能（剪辑 / 增强 / 封装 / 截帧 / 字幕等），它们才是 §5.4 真正要迁移的对象。

---

## 3. 功能清单 · 视频 / 音频处理（工具 Tab 候选，22 项）

### 3.1 剪辑组（Editor）

工具分组枚举 `app/src/main/java/com/saki/videocut/ui/EditorToolPanel.kt:74-81`：CLIP / PICTURE / COLOR / SPEED_AUDIO / WATERMARK / CONCAT；参数模型 `media/EditSpec.kt:6-35`；导出实现 `media/VideoEditor.kt`（类注释 `:54-57`：全默认走 `Muxer.remux` 不重编码，否则 Media3 Transformer 重编码 H.264+AAC）。

| ID | 功能 | 入口（类名 + 路径:行号） | 核心实现 | 依赖 | 体积 | UI 反向依赖 | 已知问题 |
|---|---|---|---|---|---|---|---|
| A01 | 片段裁剪（起止时间） | `EditorTool.CLIP` `ui/EditorToolPanel.kt:74`；面板 `ClipPanel` `:494`、`TimeStepper` `:538` | `media/EditSpec.kt`（startMs/endMs）；`media/VideoEditor.kt:89 export` | Media3 Transformer 1.5.1 | 无额外 | Compose Material3 + `ui/Theme.kt` | 长按连触 `repeatingClickable`（`:112`）思路来自 devhyper/open-video-editor，迁移需登记许可 |
| A02 | 画面裁切比例 / 旋转 / 翻转 / 目标高度 | `EditorTool.PICTURE` `ui/EditorToolPanel.kt:75`；`PicturePanel` `:587` | `EditSpec`（cropAspect / rotateDegrees / flipHorizontal / targetHeight）；`VideoEditor.kt:355 normalizeRotation` | Media3 Transformer | 无额外 | 同上 | 能力与修图 Must「裁剪 / 旋转 / 翻转」重叠，但这里是视频帧级；参数模型可复用，代码不可直接搬 |
| A03 | 调色（亮度 / 对比度 / 饱和度） | `EditorTool.COLOR` `ui/EditorToolPanel.kt:76`；`ColorPanel` `:644`；滑杆 `TuneSlider` `:379` | `VideoEditor.kt:350 contrastToMedia3`（Media3 Contrast 因子 `(1+c)/(1.0001-c)`） | Media3 Effect | 无额外 | 同上 | 与修图 Must「基础调色」重叠 |
| A04 | 变速 / 音量 / 静音 | `EditorTool.SPEED_AUDIO` `ui/EditorToolPanel.kt:77`；`SpeedAudioPanel` `:669` | `EditSpec`（speed / volume / mute） | Media3 Transformer | 无额外 | 同上 | — |
| A05 | 文字水印 | `EditorTool.WATERMARK` `ui/EditorToolPanel.kt:78`；`WatermarkPanel` `:690` | `VideoEditor.kt:327 buildWatermarkEffect` | Media3 `TextOverlay` | 无额外 | 同上 | 注释 `VideoEditor.kt:326`：TextOverlay 字号固定 100px，只能用 `OverlaySettings.setScale` 控制最终大小 |
| A06 | 多段拼接 | `EditorTool.CONCAT` `ui/EditorToolPanel.kt:79`；`ConcatPanel` `:704`、`OrderButton` `:859` | `VideoEditor.kt:117 concat`；`AppViewModel.kt:705 exportEdited`（拼接且 spec 非默认时先导出 head_ 临时文件，finally 删除） | Media3 Transformer | 无额外 | 同上 | 临时文件残留风险已由 finally 兜住 |
| A07 | 导出（remux 优先 / 重编码回退） | `ui/EditorScreen.kt:241`、再次导出 `:467` → `AppViewModel.kt:705` | `media/VideoEditor.kt:89`、`:137 runTransformer`、`:220 buildEditedMediaItem`、`:363 validate`、`:374 requireReadable`、`:384 probeVideo`、`:82 cancel` | Media3 Transformer + 平台 MediaExtractor | 无额外 | 导出进度回写 `UiState` | **重复判定逻辑**：`EditSpec.isPassthrough`（`media/EditSpec.kt:24`）与扩展 `AppViewModel.kt:82-85 isDefault()` 语义重复，watermarkText 一个用 `isEmpty()` 一个用 `isBlank()`，两处需同步维护 |
| A08 | 截帧导出 JPG（**图片输出**） | `ui/EditorScreen.kt:249` → `AppViewModel.kt:729 grabFrame` | `media/FrameGrabber.kt:15`（MediaMetadataRetriever，JPEG_QUALITY=92），输出 `<name>_frame_<秒>s.jpg` 到 exports | 平台 API | 无额外 | — | 同一 `FrameGrabber` 还被 `ui/FrameTimelineTrack.kt:512 grabBitmap` 用于时间轴缩略图，迁移时需一并处理 |
| A09 | 提取音频 | `ui/EditorScreen.kt:257` → `AppViewModel.kt:741 extractAudio` | `media/Muxer.kt`（`:17` 注释：不重编码封装，只用平台 MediaExtractor / MediaMuxer），输出 `<name>_audio.m4a` | 平台 API | 无额外 | — | — |
| A10 | 无损封装 remux | 编辑器导出默认路径 | `media/Muxer.kt`（357 行） | 平台 API | 无额外 | — | — |
| A11 | 媒体完整性校验 | 文件页 / 播放页提示 | `media/MediaIntegrity.kt:14`（`State { COMPLETE, INCOMPLETE, UNKNOWN }`） | 平台 API | 无额外 | — | 只扫 MP4 系列顶层 box、不解码；其它容器返回 UNKNOWN 且不提示，用户可能误判「没问题」 |

剪辑页配套 UI：`ui/EditorScreen.kt` 473、`ui/FrameTimelineTrack.kt` 520、`ui/EditorPreview.kt` 411、`ui/EditorTransportBar.kt` 159、`ui/EditorExportSheet.kt` 130、`ui/EditorBrand.kt` 101。

### 3.2 画质增强组（Enhance，native）

| ID | 功能 | 入口 | 核心实现 | 依赖 | 体积 | UI 反向依赖 | 已知问题 |
|---|---|---|---|---|---|---|---|
| A12 | 补帧 RIFE v4.6（60 / 90 / 120 fps） | `ui/FilesScreen.kt:163` → `AppViewModel.kt:1174 openEnhance`；预设 `ui/EnhanceScreen.kt:76 FPS_PRESETS`；启动 `:137` / `:146` → `AppViewModel.kt:1290 startEnhance` | `enhance/EnhancePipelineImpl.kt` 932、`enhance/VideoDecoder.kt` 435、`enhance/VideoEncoder.kt` 532、`enhance/PixelConvert.kt` 681、`enhance/SceneDetector.kt` 80（镜头切换检测，避免硬切鬼影）、`enhance/EnhanceTuning.kt` 99（线程规划 / 大小核 / fp16 阈值，与 C++ 同名实现逐条对齐） | `libenhance.so` + ncnn + `assets/enhance/rife-v4.6`；JNI `app/src/main/cpp/enhance_jni.cpp:45-175` | so 11.6 MB + 模型 10.6 MB | 进度 / 失败面板 `EnhanceFailurePanel` `ui/EnhanceScreen.kt:606` | Vulkan 编译期关闭（`app/build.gradle.kts:99-110`），仅 CPU；仅 arm64-v8a |
| A13 | 超分 Real-ESRGAN general-x4v3（1.5x / 2x） | `ui/EnhanceScreen.kt:79 UPSCALE_OPTIONS`；开关 `:387`、`:411` | `enhance/EnhanceNative.kt:215 upscaleSafe`；模型 4x 后双线性缩到目标倍率 | 同上 + `assets/enhance/realesr-general-x4v3` | 模型 2.4 MB | 同上 | **降噪仅在超分开启时可用**（`ui/EnhanceScreen.kt:125`、`:407-412`，提示 `enhance_hint_denoise_upscale_only`）；新修图 Tab 计划复用同一 native 做图片超分，需新增「单张图片输入」通路（现管线只吃视频） |
| A14 | 局部预览增强（前 5 秒） | `ui/EnhanceScreen.kt:126`（`previewSeconds = if (preview) 5 else 0`） | `enhance/EnhanceTypes.kt:26 EnhanceJob` | 同上 | 无额外 | — | — |
| A15 | 性能跑分 | `ui/EnhanceScreen.kt:501` → `AppViewModel.kt:1229 runEnhanceBenchmark` | `enhance/EnhanceTypes.kt:44 BenchmarkResult`、`:53 EnhanceEstimate`、`:79 EnhanceMath` | 同上 | 无额外 | — | 建议降级为设置页诊断入口，不占工具 Tab 主界面 |
| A16 | 增强参数：线程数 / FP16 / 后端显示 | `ui/EnhanceScreen.kt:430` / `:442`（线程）、`:464`（FP16）；设置页 `ui/SettingsScreen.kt:345` / `:355` / `:388` → `AppViewModel.kt:1148` / `:1158` | `enhance/EnhanceNative.kt:146 setThreadsSafe`、`:151 effectiveThreadsSafe`、`:159 detectedCoresSafe`、`:167 fp16SupportedSafe`、`:175 setFp16Safe`、`:188 fp16FallbackTriggeredSafe`、`:196 clearFp16FallbackSafe`、`:205 setTileSizeSafe`；后端名 `ui/EnhanceScreen.kt:594 backendName` | `libenhance.so` | 无额外 | 设置项写死 Material3 Switch（`ui/SettingsScreen.kt:283/386/423/445/471`） | `EnhanceTuning` 常量与 `cpp/enhance_core.cpp` 必须同步改，跨语言重复定义 |
| A17 | 后台增强：前台服务 + 唤醒锁 + 任务浮窗 | `enhance/EnhanceService.kt`（214 行，`foregroundServiceType="dataSync|mediaProcessing"`，exported=false）；浮窗 `ui/TaskFloat.kt` 196；最小化 `AppViewModel.kt:199 taskMinimized` | `enhance/EnhanceService.kt`、`enhance/EnhanceWakeLock.kt` 113、`enhance/ForegroundTypes.kt` 30、`enhance/EnhanceConcurrency.kt` 29 | 平台前台服务 + 通知权限 | 无额外 | 浮窗为自绘 Compose 悬浮窗，与新 UI 框架（KernelSU-Style-UI-Kit / miuix）不兼容 | 需按新架构重做；权限组需按 targetSdk 37 复核 |
| — | （内部）内存预算守卫 | 管线内部 | `enhance/EnhanceGuard.kt:1-30`（384 MB 默认预算；超分原生 4x 中间缓冲 48 B/px 等） | 纯 Kotlin，可 JVM 单测 | 无 | 无 | 注释 `:22-24` 明确：数字是「按代码推出来的上界」，**不是实测值**，真机 OOM 阈值未验证，超预算直接抛中文异常拒绝执行 |
| — | （内部）native 安全封装 | — | `enhance/EnhanceNative.kt:80 guard()` 全量 try/catch、`:99 loadModelSafe`、`:134 loadModelAttempts`、`:231 available`、`:234 lastError` | — | 无 | 无 | 该「native 崩溃不拖垮 App」的封装模式建议原样保留 |

### 3.3 文件 / 媒体工具

| ID | 功能 | 入口 | 核心实现 | 依赖 | 体积 | UI 反向依赖 | 已知问题 |
|---|---|---|---|---|---|---|---|
| A18 | 字幕提取（仅 B 站）：轨选择 + 预览 + 复制 + 下载 txt | `ui/HomeScreen.kt:676` → `AppViewModel.kt:939 openSubtitles`；弹窗 `ui/SubtitleDialog.kt:42`，复制 `:156`，下载 `AppViewModel.kt:1013 saveSubtitleTxt` | `ui/SubtitleDialog.kt` 174、`bili/SubtitleApi.kt` 295 | okhttp | 无额外 | 提示写在弹窗内而非全局 Snackbar（`SubtitleDialog.kt:139` 注释） | 注释 `:39`：目前仅支持 B 站；跨 Tab 依赖视频解析结果，迁移需经接口解耦 |
| A19 | 在线预览 | `ui/HomeScreen.kt:651` → `AppViewModel.kt:382 previewOnline`；播放页 `ui/PlayerScreen.kt:309` | `extract/WebViewSniffer.kt` 956 + 各平台 Extractor | WebView + okhttp | 无额外 | — | 属视频 Tab 能力，不应放工具 Tab |
| A20 | 本地导入 | `ui/FilesScreen.kt:70` → `AppViewModel.kt:680 importLocal` | 拷到 downloads，`queryName` 取显示名 | SAF | 无额外 | — | 旧项目走存储权限，新项目应改 Photo Picker / SAF |
| A21 | 保存到相册（视频 / 音频 / 图片） | `ui/FilesScreen.kt:120`、`ui/EnhanceScreen.kt:549` → `AppViewModel.kt:673 saveToGallery` | `data/MediaStoreSaver.kt:16` | MediaStore | 无额外 | — | 与修图 Must「保存到相册」可共用同一实现 |
| A22 | 文件删除 | `ui/FilesScreen.kt:139` → `AppViewModel.kt:667` | — | 平台 API | 无额外 | — | — |

---

## 4. 图片类功能（候选归入「修图」Tab，8 项）

| ID | 功能 | 入口 | 核心实现 | 依赖 | 体积 | 与修图 Tab 关系 |
|---|---|---|---|---|---|---|
| B01 | 截帧导出 JPG（= A08） | `ui/EditorScreen.kt:249` → `AppViewModel.kt:729` | `media/FrameGrabber.kt:15` | 平台 API | 无 | 视频 → 图片的入口，留在工具；产物可直接送进修图 |
| B02 | 下载视频封面 | `ui/HomeScreen.kt:667` → `AppViewModel.kt:629 downloadCover` | OkHttp 拉 `info.coverUrl`，存 `exports/<title>_cover.jpg` | okhttp | 无 | 属视频 Tab，不进修图 |
| B03 | 封面加载 + 磁盘缓存 | 列表 / 播放页 | `ui/RemoteImage.kt` 206（自写 `ImageCache`，无 Coil） | okhttp + 磁盘缓存 | 缓存随使用增长 | **合并到 core**（网络图片缓存），修图与视频共用；不作为独立功能 |
| B04 | 取色器 | 个性化页 | `ui/ColorPicker.kt` 274 | 纯 Compose | 无 | 对应修图 Should「取色调色板」，也可入 `core:theme` |
| B05 | 背景调色板 / 背景分析 | 个性化页 | `ui/BackgroundPalette.kt` 193（`BackgroundAnalyzer` / `BgPalette`） | 纯 Kotlin | 无 | **合并到 `core:theme`**（§6 背景层），工具与修图只通过接口取色 |
| B06 | 自选图片设为 App 背景 | `ui/PersonalizeScreen.kt` → `vm.setAppearance(a.copy(bgMode = 2, imageUri = …))` | `ui/PersonalizeScreen.kt` 655、`ui/PersonalizePrewarm.kt` 121 | SAF | 无 | **直接对应修图 Must「一键设为 App 背景」**：能力保留、实现重写 |
| B07 | 图片缓存占用统计与清理 | `ui/SettingsScreen.kt:93`（`AppViewModel.kt:1465 refreshImageCacheSize`）、`:514`（`:1473 clearImageCache`） | `ui/RemoteImage.kt` + `util/CacheCleaner.kt` 29 | — | 无 | 保留在「我的 / 设置」 |
| B08 | 裁剪 / 旋转 / 翻转（图像版） | 旧项目仅有视频帧版（A02） | `media/EditSpec.kt` 参数模型可参考 | Media3 | 无 | **合并进修图 Must**：代码不迁移，按 ImageToolbox 路线实现 |

> 旧项目**没有**任何图片编辑能力（无裁剪图片、无格式转换、无 EXIF、无滤镜链、无标注层、无撤销重做）。修图 Tab 的 Must 清单基本要全新实现，本盘点只能提供 B04 / B05 / B06 三块可复用能力。

---

## 5. 系统 / 杂项功能（8 项）

| ID | 功能 | 入口 | 核心实现 | 依赖 | 体积 | 已知问题 |
|---|---|---|---|---|---|---|
| C01 | 推荐工具联盟链接（3 条） | `ui/ToolsScreen.kt:118` | 见 §2 | 无 | 封面 ≈ 213 KB | 见 §2，建议砍掉 |
| C02 | 诊断收集与分享 | 设置页复制诊断；`AppViewModel.kt:825 copyFeedbackGroup`（`ui/AppShell.kt` 调用） | `util/DiagnosticsCollector.kt` 403（采集 App 版本 / 设备 / ABI / 增强线程 / native lastError / 模型版本与文件 / 最近日志）、`util/DiagnosticsShare.kt` 181 | — | 无 | 采集项与 native 状态强绑定，迁移后需按新模块重写采集接口 |
| C03 | 缓存清理 | 设置页 | `util/CacheCleaner.kt`（dirSize / deleteContents） | — | 无 | — |
| C04 | 应用更新（检查 / 下载 / 安装 / 未知来源） | 设置页 `checkUpdate(manual = true)`；`ui/AppDialogs.kt`（startUpdateDownload / installUpdate / cancelUpdateDownload / openUnknownSourceSettings） | `update/UpdateManager.kt` 761、`update/UpdateConfig.kt` 125 | okhttp、REQUEST_INSTALL_PACKAGES | 无 | 新项目「构建只在 GitHub Actions」，更新链路需重新设计（签名 / 渠道） |
| C05 | 语言切换 | `ui/SettingsScreen.kt` → `setLanguage` | `util/LocaleManager.kt` 70 | — | 无 | 多语言资源含 values-en / ja / zh-rTW |
| C06 | 通知开关 | `ui/SettingsScreen.kt` → `setNoticeEnabled` | — | POST_NOTIFICATIONS | 无 | — |
| C07 | 历史清空 | `ui/SettingsScreen.kt` → `clearHistory` | `data/HistoryStore.kt` 50、`data/HistoryQuery.kt` 80 | — | 无 | — |
| C08 | 任务浮窗开关 | `ui/SettingsScreen.kt` → `setTaskFloatEnabled` / `Snap` | `ui/TaskFloat.kt` 196 | 悬浮窗权限 | 无 | 与 A17 一并重做 |

---

## 6. 对 UI 的反向依赖（迁移必须处理）

1. **业务层 import UI 层**：`app/src/main/java/com/saki/videocut/AppViewModel.kt:76-79` 直接 import `ui.BackgroundAnalyzer`、`ui.BgPalette`、`ui.ImageCache`。§5.4 要求「业务层不依赖 UI；与 `core:theme` 的取色、背景、缓存只通过接口交互」——必须反转依赖方向。
2. **全部页面为 Compose Material3 + 自研 `ui/Theme.kt`（207 行）**，与新基线（KernelSU-Style-UI-Kit + miuix 0.9.4 + navigation3 + 液态玻璃容器）不兼容：UI 层整体重写，仅业务算法可参考。
3. **单一 `AppViewModel`（1634 行）+ 单一 `UiState`（`AppState.kt` 264 行）** 承载全部功能状态，迁移需按 feature 拆分。
4. **状态写死颜色 / 主题**：设置页 Switch、编辑器面板等直接取 `MaterialTheme`（如 `ui/SettingsScreen.kt:283/386/423/445/471`），违反 §5.4「不写死颜色」。
5. **提示文案与 UI 耦合**：如 `SubtitleDialog.kt:139` 把提示写在弹窗内而非全局 Snackbar，属于 UI 决策，迁移时重新设计。

---

## 7. 已知问题汇总（按严重度）

| # | 问题 | 出处 | 影响 |
|---|---|---|---|
| 1 | AI 模型 13 MB 随 APK 打包（assets），与「模型不随 APK、按需下载 + sha256 + 许可展示」冲突 | `enhance/ModelInstaller.kt:7-14`、`app/src/main/assets/enhance/` | 体积 + 许可合规，必须改造为下载式安装 |
| 2 | Vulkan 路径未验证，编译期强制关闭，`libenhance.so` 仅 CPU | `app/build.gradle.kts:99-110` | 增强性能上限低；如需 GPU 需先做真机 spike |
| 3 | 仅 arm64-v8a | `app/build.gradle.kts:96` | x86_64 模拟器 / 部分设备不可用（与新计划一致，可接受） |
| 4 | `EditSpec.isPassthrough` 与 `AppViewModel.isDefault()` 重复且判定不一致（isEmpty vs isBlank） | `media/EditSpec.kt:24`、`AppViewModel.kt:82-85` | 导出走错分支（remux vs 重编码）的潜在风险 |
| 5 | 内存预算为推算上界、非实测，超预算直接拒绝执行 | `enhance/EnhanceGuard.kt:22-24` | 大分辨率视频可能被误拒；需真机标定 |
| 6 | `ModelInstaller` 返回路径不可直接喂给 `loadModelSafe`（注释警告） | `enhance/ModelInstaller.kt:245` | API 误用陷阱，迁移时改成类型安全接口 |
| 7 | 完整性校验只覆盖 MP4 系列，其它容器静默返回 UNKNOWN | `media/MediaIntegrity.kt:14` | 用户可能误判文件完好 |
| 8 | 存储权限为 legacy 方案（READ_MEDIA_* / WRITE_EXTERNAL_STORAGE） | `app/src/main/AndroidManifest.xml` | 新 minSdk 31 + Photo Picker 路线下需重写 |
| 9 | 水印字号固定 100px，只能靠 scale 控制 | `media/VideoEditor.kt:326-327` | 水印尺寸与分辨率不匹配时观感差 |
| 10 | 降噪只在超分开启时可用 | `ui/EnhanceScreen.kt:125`、`:407-412` | 功能限制，需在 UI 明示（已有 hint） |
| 11 | 字幕仅支持 B 站 | `ui/SubtitleDialog.kt:39` | 跨 Tab 依赖视频解析 |
| 12 | 推广文案含「梯子」「刷外网视频」 | `app/src/main/res/values/strings_tools.xml` | 合规观感风险，建议随 C01 一起移除 |
| 13 | `EnhanceTuning` 常量与 `cpp/enhance_core.cpp` 双份定义 | `enhance/EnhanceTuning.kt` 头部注释 | 改一处漏一处 |
| 14 | 长按连触组件思路来自 devhyper/open-video-editor | `ui/EditorToolPanel.kt:112` | 需按 §3.1 登记来源与许可 |

---

## 8. 迁移矩阵建议（待用户确认）

图例：**保留** = 在新架构重写（业务逻辑参考，UI 全新）；**合并** = 能力并入其它 Tab / core；**砍掉** = 不迁移。

| ID | 功能 | 建议 | 理由 |
|---|---|---|---|
| A01 | 片段裁剪 | 保留（工具） | 视频处理核心，无 native 依赖，Media3 已在计划沿用清单 |
| A02 | 画面裁切 / 旋转 / 翻转 / 目标高度 | 保留（工具） | 视频侧必需；参数模型 `EditSpec` 可参考，代码不搬 |
| A03 | 调色 | 保留（工具） | 同上；与修图调色共享思路但不共享代码 |
| A04 | 变速 / 音量 / 静音 | 保留（工具） | Media3 原生能力，成本低 |
| A05 | 文字水印 | 保留（工具） | 成本低；需重做字号适配（问题 #9） |
| A06 | 多段拼接 | 保留（工具） | Media3 原生能力 |
| A07 | 导出（remux / 重编码） | 保留（工具） | 必选；需消除 isPassthrough / isDefault 重复判定（问题 #4） |
| A08 | 截帧导出 JPG | 保留（工具） | 视频 → 图片桥梁，产物可送修图 |
| A09 | 提取音频 | 保留（工具） | 平台 API，无依赖 |
| A10 | 无损封装 remux | 保留（工具） | 平台 API |
| A11 | 完整性校验 | 保留（工具） | 成本极低；需扩展容器覆盖或明示限制（问题 #7） |
| A12 | 补帧 RIFE | 保留（工具） | 计划书已列 ncnn + RIFE 沿用；需模型改按需下载（问题 #1） |
| A13 | 超分 Real-ESRGAN | 保留（工具）+ 与修图共享 native | 计划书修图 Should 明确「复用 native 的 Real-ESRGAN」；需新增单张图片输入通路 |
| A14 | 局部预览增强 | 保留（工具） | 长任务体验必需 |
| A15 | 性能跑分 | 保留（降级到设置 / 诊断） | 用户价值低，不占工具 Tab 主界面 |
| A16 | 增强线程 / FP16 / 后端 | 保留（设置） | 与 C02 诊断合并展示 |
| A17 | 后台增强服务 + 唤醒锁 + 浮窗 | 保留（工具，UI 重做） | 长任务必需；浮窗与新 UI 框架冲突，需重做 |
| A18 | 字幕提取 | 保留（工具，独立入口） | 跨 Tab 依赖需经接口；仅 B 站需明示 |
| A19 | 在线预览 | 合并到视频 Tab | 依赖 WebViewSniffer + 各平台 Extractor，属视频能力 |
| A20 | 本地导入 | 保留（工具 / 文件） | 改 Photo Picker / SAF |
| A21 | 保存到相册 | 保留（工具 + 修图共用） | 修图 Must 也需要同一实现 |
| A22 | 文件删除 | 保留（文件） | 基础能力 |
| B01 | 截帧导出 JPG | 保留（= A08） | 同 A08 |
| B02 | 下载视频封面 | 保留（视频 Tab） | 与工具无关 |
| B03 | 封面加载 + 磁盘缓存 | 合并到 core | 视频与修图共用；现为自写缓存，新项目可换 Coil |
| B04 | 取色器 | 合并进修图 / `core:theme` | 修图 Should「取色调色板」 |
| B05 | 背景调色板 / 背景分析 | 合并到 `core:theme` | §6 背景层能力，工具与修图只走接口 |
| B06 | 自选图片设为 App 背景 | 合并进修图（Must） | 修图 Must「一键设为 App 背景」，本项目独有价值 |
| B07 | 图片缓存统计与清理 | 保留（设置） | 基础运维能力 |
| B08 | 裁剪 / 旋转 / 翻转（图像版） | 合并进修图（Must） | 旧项目无实现，按 ImageToolbox 路线新写 |
| C01 | 推荐工具联盟链接（3 条） | **砍掉** | 与定位无关；含「梯子」「刷外网视频」文案，合规观感风险；可省 ≈ 213 KB 封面图 |
| C02 | 诊断收集与分享 | 保留（设置） | 排查 native 问题必备；采集接口需重写 |
| C03 | 缓存清理 | 保留（设置） | 基础能力 |
| C04 | 应用更新 | 保留（设置，链路重做） | 新项目构建在 GitHub Actions，签名 / 渠道需重新设计 |
| C05 | 语言切换 | 保留（core） | 多语言基础 |
| C06 | 通知开关 | 保留（设置） | 与 A17 前台服务配套 |
| C07 | 历史清空 | 保留（设置） | 基础能力 |
| C08 | 任务浮窗开关 | 保留（设置，随 A17 重做） | 同 A17 |

### 分布统计

| 建议 | 数量 | 明细 |
|---|---|---|
| 保留 | **30** | 工具 Tab 重写 21（A01–A18、A20–A22）；归入其它 Tab / 设置 9（B02、B07、C02–C08） |
| 合并 | **6** | 进修图 5（B03、B04、B05、B06、B08）；进视频 Tab 1（A19） |
| 砍掉 | **1** | C01（3 条推广位） |
| 合计 | **37** | 图片类 8 项（B01–B08，其中 B01 = A08） |

---

## 9. 待用户确认的决策点

1. **C01 推荐工具（3 条联盟链接）是否确认砍掉？** 若要保留，需要新的合规文案与来源说明。
2. **AI 模型改为按需下载**（sha256 + 许可展示）后，RIFE 10.6 MB + Real-ESRGAN 2.4 MB 的下载源与镜像由谁提供？是否保留「assets 兜底」作为离线包？
3. **Vulkan 是否启用？** 现状编译期关闭（真机未验证）。若要启用需先做真机 spike，并重新评估 so 体积与崩溃风险。
4. **超分是否同时服务修图 Tab？** 若是，需新增单张图片输入通路，并统一模型下载 / 许可展示。
5. **A15 性能跑分**是否保留为设置页隐藏入口，还是直接砍掉？
6. **A17 任务浮窗**在新 UI 框架下是否保留？若保留需重做悬浮窗。
7. **是否需要把 `EditSpec` 参数模型原样移植**为工具与修图共用的 core 数据结构（需先消除 isPassthrough / isDefault 重复判定）？

---

## 10. 附录：文件规模速查（`wc -l` 实测）

工具相关主要文件：`ui/EditorToolPanel.kt` 871、`ui/EnhanceScreen.kt` 655、`ui/EditorScreen.kt` 473、`ui/FrameTimelineTrack.kt` 520、`ui/EditorPreview.kt` 411、`media/VideoEditor.kt` 409、`media/Muxer.kt` 357、`media/FrameGrabber.kt` 108、`media/MediaIntegrity.kt` 91、`media/EditSpec.kt` 36、`enhance/EnhancePipelineImpl.kt` 932、`enhance/PixelConvert.kt` 681、`enhance/VideoEncoder.kt` 532、`enhance/VideoDecoder.kt` 435、`enhance/EnhanceNative.kt` 282、`enhance/ModelInstaller.kt` 278、`enhance/EnhanceService.kt` 214、`enhance/EnhanceGuard.kt` 160、`enhance/EnhanceWakeLock.kt` 113、`enhance/EnhanceTuning.kt` 99、`enhance/SceneDetector.kt` 80、`ui/ToolsScreen.kt` 281、`ui/SubtitleDialog.kt` 174、`ui/RemoteImage.kt` 206、`ui/ColorPicker.kt` 274、`ui/BackgroundPalette.kt` 193、`ui/PersonalizeScreen.kt` 655、`ui/SettingsScreen.kt` 646、`util/DiagnosticsCollector.kt` 403、`util/DiagnosticsShare.kt` 181、`update/UpdateManager.kt` 761、`AppViewModel.kt` 1634。
