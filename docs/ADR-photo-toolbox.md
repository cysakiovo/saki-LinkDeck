# ADR：修图 Tab（M5.5）的 ImageToolbox 依赖 / 复制 / 自研划分与合规台账

| 项目 | 内容 |
| --- | --- |
| 状态 | 待拍板（问题清单见 §8） |
| 日期 | 2026-12-08 |
| 范围 | `feature:photo`（修图 Tab）v1.0.0；工具 Tab 已有能力只做映射，不迁移代码 |
| 上游快照 | ImageToolbox `master` @ `665b25bf7801cca57291e3be2ff9dcf7d3c6ceaf`；ImageToolboxLibs `master` @ `adf76e87fa6830b7abffab3d53d70d86e9d8119f`（`git ls-remote`，2026-12-08） |
| 关联文档 | 计划书 §3 / §3.1 / §5.5 / §9；`docs/licenses-audit.md`、`docs/tools-inventory.md`、`docs/PROVENANCE.md`、`docs/OPEN_QUESTIONS.md` |
| 本 ADR 边界 | 只做划分与台账；不改源码与构建脚本；不本地构建（构建只走 GitHub Actions）；所有上游事实均为 2026-12-08 实测 |

## 0. 结论摘要（5 条）

1. **依赖路线只推荐 1 个坐标**：`com.github.T8RIN.ImageToolboxLibs:exif:8.4.4`（140 KB、纯 JVM、无 native、POM 声明 Apache-2.0、16 KB 无关）。裁剪用的 `advanced-crop` 是 View 系且会传递 `material3 1.5.0`（高于本项目 `1.5.0-alpha28`）+ `coil 3.6.3` + 949 KB arm64 `.so`，不推荐。
2. **复制路线只推荐 1 处**：`lib/cropper`（34 个 `.kt`，Compose 原生、无 native、无 Hilt/Decompose），3.5 人日含合规台账；`feature/crop` 的 10 个 UI 文件不复制（耦合 Decompose / Hilt / `lib:opencv-tools` / `advanced-crop`）。
3. **必须自研**：滤镜链（上游 `core/filters` + `feature/filters` 共 800 kt，混合 GPUImage / AGSL RuntimeShader / GMIC / JHLabs）、标记层（121 kt）、撤销重做（上游无独立实现）、格式转换与压缩（平台 API 足够）。
4. **资源红线**：上游 29 个 ttf 字体与 3 个 `.onnx` 模型一律不连带复制；Real-ESRGAN 权重为 BSD-3-Clause、U-2-Net 为 Apache-2.0、ONNX Runtime 为 MIT、Noto CJK 为 SIL OFL 1.1；4x-UltraSharp 等非商业二次训练模型不打包不提供下载。
5. **工时**：Must 12 项 19.5 人日 + 大图安全基建 2.0 + 合规台账与 CI 1.5 = **23.0 人日**；建议 1.0.0 追加超分 2.0 与取色 1.0 → **26.0 人日**；背景移除 / 水印 / 拼图 / 二维码 / AVIF·JXL 建议移出 1.0.0。

## 1. 上游核实（ImageToolbox）

### 1.1 仓库、版本、许可证

| 项 | 实测值 | 证据 |
| --- | --- | --- |
| 仓库 | <https://github.com/T8RIN/ImageToolbox>，默认分支 `master` | GitHub API |
| HEAD commit | `665b25bf7801cca57291e3be2ff9dcf7d3c6ceaf` | `git ls-remote`（只读） |
| 许可证 | GitHub API `spdx_id = Apache-2.0`；`pushed_at 2026-12-07T23:12:01Z`；stars 15973；未归档 | GitHub API |
| 根 LICENSE | 11,357 字节，Apache License 2.0 全文，`sha256 c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4` | raw 抓取 + `sha256sum` |
| ImageToolboxLibs LICENSE | 与上者**字节相同**（同 sha256） | raw 抓取 + `sha256sum` |
| NOTICE | **根目录与所有模块目录均无 NOTICE** | 全仓 5463 blob 检索 |
| 版本与变体 | `versionName = "4.3.0"`、`versionCode = "283"`（`gradle/libs.versions.toml`）；`app/build.gradle.kts` 用 `System.getenv("VERSION_NAME") ?: libs.versions.versionName.get()`、`versionNameSuffix = "-foss"`、`applicationIdSuffix = ".debug"`、`archivesName = "image-toolbox-${android.defaultConfig.versionName}"` | 版本目录 + app 构建脚本 |
| 标识 | `namespace = "com.t8rin.imagetoolbox"`、`applicationId = "ru.tech.imageresizershrinker"` | 同上 |
| ABI / 打包 | `abiFilters.clear(); abiFilters += supportedAbi.toSet()`、`packaging { useLegacyPackaging = true }`、`variant.packaging.jniLibs.keepDebugSymbols.set(emptySet())` | 同上 |
| 发布形态与 native | 仓库内**无任何 maven-publish / publishing 配置**（`lib/*` 对外坐标在独立仓库 `T8RIN/ImageToolboxLibs`，JitPack）；仓库内**无 `.so` / `CMakeLists` / `.cpp` / jni 文件**，native 全部来自 Maven 依赖 | 仓库树检索 |

全仓「许可证/声明类」文件仅 5 个，均不构成 NOTICE 义务：根 `LICENSE`；`core/resources/src/main/java/com/t8rin/imagetoolbox/core/resources/icons/License.kt`（图标名）；`feature/code-preview/src/main/assets/code-preview/themes/LICENSE`（第三方主题资产自带许可）；`feature/pdf-tools/src/androidTest/assets/pdf20examples-NOTICE.md`（PDF 测试资产）；`feature/settings/.../OpenSourceLicensesSettingItem.kt`（UI 组件）。

### 1.2 模块结构

`settings.gradle.kts` 共 **104 个 include**：app 1、feature 72、core 11（`:core:filters :core:settings :core:resources :core:data :core:domain :core:ui :core:games :core:di :core:crash :core:ksp :core:utils`）、lib 18（`:lib:neural-tools :lib:collages :lib:ascii :lib:opencv-tools :lib:documentscanner :lib:snowfall :lib:curves :lib:dynamic-theme :lib:palette :lib:modalsheet :lib:qrose :lib:cropper :lib:colors :lib:gesture :lib:image :lib:zoomable :lib:fast-scroller :lib:archive`）、benchmark 1、instrumentation-tests 1。构建体系为 `includeBuild("build-logic")` + `enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")`，仓库含 google() / mavenCentral() / jitpack.io / Sonatype Snapshots / Compose Compiler Snapshots。

与本项目的架构差异：上游 Hilt + Decompose + 72 个 feature 模块；本项目为 kit + navigationevent + 12 个模块（`:core:common :core:ui :core:data :core:network :core:theme :feature:video :feature:files :feature:live :feature:tools :feature:photo :feature:me :app`）→ 整包搬运不可行，只能按 §2 逐项取用。

### 1.3 工具链要求与本项目对照

| 项 | 上游 | 本项目（实测） | 影响 |
| --- | --- | --- | --- |
| minSdk | 24 | 31（`extra["androidMinSdkVersion"]`） | 兼容（本项目更高） |
| targetSdk | 37 | 37 | 一致 |
| compileSdk | 37 + `compileSdkMinor = 2` | 37 + `minor = 0` | 复制代码若用到 minor 2 API 需 CI 验证 |
| JVM | `jvmTarget = 21` | `JavaVersion.VERSION_21` | 一致 |
| AGP | 9.5.3 | 9.4.1 | 复制路线必须在我们的工具链下重编译 |
| Kotlin | 2.4.21 | 2.4.20 | 依赖路线会传递 stdlib 2.4.21 |
| Compose | 1.13.1（直接版本） | compose-bom 2026.09.00 | 复制代码按 BOM 解析 |
| material3 | 随 Compose 1.13.1 | **1.5.0-alpha28** | `advanced-crop` 传递 1.5.0 正式版 → 冲突（§5） |
| KSP / Hilt | 2.3.14 / 2.60.1 | 无 | 上游 `di` / `screenLogic` 层不复制 |
| Coil | 3.6.3 | 未引入（计划引入） | 修图选图与加载用 Coil |
| 其他上游依赖 | zxing core 3.5.4、onnx 1.32.0、onnx-genai 0.17.0（JitPack）、opencv 5.1.0、activity-compose 1.13.0、datastore 1.3.0、work 2.12.0、serialization 1.13.0 | 无（除 activity-compose 1.13.0、serialization 1.11.0） | 按需引入，见 §5 |

### 1.4 16 KB page size 就绪情况

政策依据：Google Play 自 **2025-11-01** 起要求 targeting Android 15+ 的新应用与更新支持 16 KB page size（[官方博客](https://android-developers.googleblog.com/2025/05/prepare-play-apps-for-devices-with-16kb-page-size.html)、[开发者文档](https://developer.android.com/guide/practices/page-sizes)）。

上游声明：README（65,182 字节）检索 `16 ?kb|page size|arm64|abi|vulkan` **无任何 16 KB / ABI / Vulkan 实质声明**（仅命中 capabilities/abilities 的 `abi` 子串）；构建侧只有 `useLegacyPackaging = true`。

实测（解析 ELF `PT_LOAD` 的 `p_align`，`>= 0x4000` 视为就绪；数据取自 JitPack / Maven Central 实际 AAR）：

| 产物 | arm64-v8a 内容 | 最大 `p_align` | 结论 |
| --- | --- | --- | --- |
| `ImageToolboxLibs:advanced-crop:8.4.4` | `libAdvancedcrop.so` 949.4 KB | 0x4000 | 就绪 |
| `ImageToolboxLibs:gpuimage:8.4.4` | `libyuv-decoder.so` 249.1 KB | 0x4000 | 就绪 |
| `ImageToolboxLibs:exif / androidwm / jhlabs / histogram / awebp / tiff-coder` | 无 `.so` | — | 与 16 KB 无关 |
| `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` | `libonnxruntime.so` 35,456.8 KB + `libonnxruntime4j_jni.so` 119.3 KB | 0x4000 | 就绪 |
| `org.opencv:opencv:5.1.0` | `libopencv_java5.so` 31,936.5 KB（prefab 与 jni 各存一份）+ `libc++_shared.so` 1,262.6 KB | 0x4000 | 就绪 |

注意：同一产物的 `armeabi-v7a` 为 `p_align = 0x1000`（**不**就绪）。本项目只发 arm64-v8a（计划书 §5.5），不引入 v7a。本项目 `:native:enhance` 的 ncnn 预编译库必须用同一方法在 CI 校验（§7.4）。

### 1.5 不可连带复制的上游资产（§3.1 第 9 条）

- 字体 29 个 ttf（`core/resources/src/main/res/font/`：alegreya_sans_regular、axotrel_regular、bad_script_regular、cattedrale_regular、caveat_regular、caveat_variable、comfortaa_regular、comfortaa_varibale、dejavu_regular、frm32_regular、granite_fixed_regular、handjet_varibale、jura_variable、lcd_moving_regular、lcd_octagon_regular、minecraft_gnu_regular、montserrat_regular、montserrat_variable、nokia_pixel_regular、nothing_font_regular、nunito_variable、podkova_variable、ruslan_display_regular、tektur_variable、tokeely_brookings_regular、unisource_regular、wopr_tweaked_regular、ysabeau_sc_variable、ztivalia_regular）→ 一律不复制。
- 模型 3 个 onnx（`lib/neural-tools/src/main/assets/u2netp.onnx`、`lib/neural-tools/src/main/assets/version-RFB-320.onnx`、`lib/opencv-tools/src/main/assets/face_detection_yunet_2026may.onnx`）→ 一律不复制，按 §6 单独核对后按需下载。

## 2. 功能矩阵（计划书 §5.5 × tools-inventory B01–B08）

工时口径：AI 写码 + 人工审校的人日。OOM 依据（ARGB_8888，4 字节/像素）：12 MP = 48 MB、48 MP = 192 MB、120 MP = 480 MB、4× 超分 12 MP 输入 → 192 MP 输出 = 768 MB。建议统一上限：预览 ≤ 2 MP、导出 ≤ 48 MP，超出先降采样并提示。以下三段共用同一组列（功能 / 上游实现 / 决策 / 工时 / 大图 OOM / 建议），合起来即 §5.5 × B01–B08 的完整矩阵。

### 2.1 Must 候选（12 项）

| # | 功能 | ImageToolbox 对应实现 | 决策 | 工时 | 大图 OOM | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 选图（系统 Photo Picker，多选/批量） | `feature/media-picker`（75 kt） | 完全自研 | 0.5 | 低：只取 Uri，Coil 降采样 | Must |
| 2 | 裁剪（比例 / 自由） | `lib/cropper`（34 kt）+ `feature/crop`（10 kt，UI 不复制） | **复制并改造 `lib/cropper`** | 3.5 | 中：预览降采样、导出按需解码 | Must |
| 3 | 旋转 / 翻转 | `feature/crop/presentation/components/CropRotationSelector.kt` 等 | 完全自研（Matrix） | 0.5 | 低 | Must |
| 4 | 调整尺寸 | `feature/resize-convert` / `weight-resize` / `limits-resize`（18 kt） | 完全自研 | 1.0 | 中：`inSampleSize` + 分块 | Must |
| 5 | 格式转换与压缩（JPEG/PNG/WebP、质量、目标大小） | `feature/format-conversion` + `ImageToolboxLibs` coder 系列 | 完全自研（`Bitmap.compress` + 二分求质量） | 1.5 | 中：整图压缩需限制最大像素 | Must |
| 6 | EXIF 查看 / 编辑 / 一键清除（含位置） | `feature/delete-exif`、`feature/edit-exif` + `ImageToolboxLibs:exif` | **Gradle 依赖 `exif:8.4.4`** | 1.5 | 低：不解码像素 | Must |
| 7 | 基础调色与滤镜（≤ 20 个，可叠加成链） | `core/filters`（76 kt）+ `feature/filters`（共 800 kt） | 完全自研（ColorMatrix 链 + RenderEffect 预览） | 3.0 | 中：预览降采样、导出单次 pass | Must |
| 8 | 标记层（涂鸦 / 文字 / 形状 / 马赛克） | `feature/draw` + `feature/markup-layers`（121 kt） | 完全自研（Canvas + 图层列表） | 4.0 | 中：多图层合成 | Must（形状后置） |
| 9 | 撤销 / 重做 | 上游无独立模块（分散在各 feature state） | 完全自研（操作日志 + 重放） | 1.5 | 中：禁止全量快照 | Must |
| 10 | 保存到相册 / 指定目录 | `core/data` 保存逻辑 | 完全自研（MediaStore + SAF） | 1.0 | 低 | Must |
| 11 | 分享 | `core/data` 分享逻辑 | 完全自研（FileProvider / MediaStore Uri） | 0.5 | 低 | Must |
| 12 | 一键设为 App 背景 | 上游无对应（`feature/wallpapers-export` 语义不同） | 完全自研（接 §6 背景层，重写 B06） | 1.0 | 中：先裁比例再降采样 | Must |

### 2.2 Should 候选（8 项）

| # | 功能 | ImageToolbox 对应实现 | 决策 | 工时 | 大图 OOM | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| 13 | 背景移除（本地模型，按需下载） | `feature/erase-background`（`src/foss` 与 `src/market` 双 source set）+ `lib/neural-tools` | 自研封装 + 复用 ncnn 或引 ORT（§3.2） | 4.0 | 高：mask 回贴需全分辨率；ORT arm64 +34.7 MB | **砍（1.1.0）** |
| 14 | 超分 / AI 增强 | 上游无 Real-ESRGAN（AI 走 `lib/neural-tools` + ONNX） | 复用 `:native:enhance`，新增「单张图片输入」通路 | 2.0 | 高：4× 输出像素 16 倍，必须分块 + 限输入 | Should（已拍板共享） |
| 15 | 水印 | `feature/watermarking`（24 kt）+ `ImageToolboxLibs:androidwm` | 完全自研（Canvas） | 1.5 | 低 | **砍（1.1.0）** |
| 16 | 拼图 / 拼接 | `lib/collages` + `feature/image-stitch` + `feature/collage-maker`（102 kt） | 完全自研（横竖拼接） | 2.0 | 中：多图拼接 | **砍（1.1.0）** |
| 17 | 二维码扫描与生成 | `lib/qrose`（55 kt，vendored 于 `io.github.alexzhirkevich.qrose`）+ `feature/scan-qr-code` + `QuickieExtended:quickie-foss` | 生成用 `com.google.zxing:core:3.5.4`；扫描移到工具 Tab | 2.0 | 低 | **砍（移工具 Tab）** |
| 18 | 取色 / 调色板 | `lib/colors` + `lib/palette` + `feature/pick-color` / `palette-tools` / `color-tools`（103 kt） | 依赖 `androidx.palette:palette:1.1.0` + 复用 B04 | 1.0 | 低 | Should |
| 19 | 工具搜索 / 收藏 / 最近使用 | `feature/settings` 等 | 完全自研 | 1.0 | 低 | Should（可后置） |
| 20 | AVIF / JXL | `lib/*coder`（avifCoder 3.0.2 / jxlCoder 2.6.2）+ `feature/jxl-tools` / `webp-tools` | 不做 | 0 | 低 | **砍** |

### 2.3 既有能力映射（tools-inventory B01–B08）

| 项 | 旧项目位置（上游实现） | 决策 / 修图 Tab 处理 | 工时 | 大图 OOM | 建议 |
| --- | --- | --- | --- | --- | --- |
| B01 截帧导出 JPG（= A08） | `ui/EditorScreen.kt:249` → `AppViewModel.kt:729`、`media/FrameGrabber.kt:15` | 不迁移；入口留工具 Tab，产物可送进修图 | 0.3 | 低 | 保留 |
| B02 下载视频封面 | `ui/HomeScreen.kt:667` → `AppViewModel.kt:629 downloadCover` | 不进修图（视频 Tab） | 0 | 低 | 排除 |
| B03 封面加载 + 磁盘缓存 | `ui/RemoteImage.kt` 206（自写 `ImageCache`） | 合并到 core（网络图片缓存），修图与视频共用 | 0.5 | 低 | 合并 core |
| B04 取色器 | `ui/ColorPicker.kt` 274 行（纯 Compose） | 复用（对应 #18） | （含在 18） | 低 | 复用 |
| B05 背景调色板 / 背景分析 | `ui/BackgroundPalette.kt` 193（`BackgroundAnalyzer` / `BgPalette`） | 合并 `core:theme`，修图只调接口 | 0.5 | 低 | 合并 core |
| B06 自选图片设为 App 背景 | `ui/PersonalizeScreen.kt` 655、`ui/PersonalizePrewarm.kt` 121 | 能力保留、实现重写（对应 #12） | （含在 12） | 中 | 重写 |
| B07 图片缓存占用统计与清理 | `ui/SettingsScreen.kt:93` / `:514`、`util/CacheCleaner.kt` 29 | 保留在「我的 / 设置」 | 0 | 低 | 保留 |
| B08 裁剪 / 旋转 / 翻转（图像版） | 旧项目仅视频帧版（A02），`media/EditSpec.kt` 参数模型可参考 | 合并进 #2 / #3，代码不迁移 | （含在 2/3） | 中 | 合并 |

### 2.4 工时合计

- Must 12 项 19.5 + 大图安全基建（降采样 / 分块 / 后台可取消 / 上限提示）2.0 + 合规与台账（PROVENANCE、THIRD_PARTY_NOTICES、LICENSES、CI 脚本）1.5 = **23.0 人日**
- 建议 1.0.0 追加超分 2.0 + 取色 1.0 → **26.0 人日**
- 建议移出 1.0.0：背景移除 4.0 / 水印 1.5 / 拼图 2.0 / 二维码 2.0 = 9.5 人日

## 3. 决策依据

### 3.1 判据

- **依赖**：已发布为独立制品；纯 JVM 或 native 已 16 KB 就绪；传递依赖不与本项目冲突；体积可接受；API 稳定。
- **复制**：边界清晰（文件数 ≤ 40）；Compose 原生；无 native；不耦合上游 Hilt / Decompose / di；我们能长期维护。
- **自研**：上游实现 > 100 kt 或强耦合上游架构；或平台 API（`Bitmap` / `Canvas` / `ColorMatrix` / `MediaStore`）已足够。

### 3.2 逐项理由

**EXIF → 依赖 `exif:8.4.4`**：33 个类、140 KB、**无 native**、POM 声明 Apache-2.0；传递依赖仅 kotlin-stdlib / kotlin-parcelize-runtime / androidx.core:core-ktx / kotlinx-coroutines-core（与本项目一致或更高）。自写 EXIF 读写（Orientation 修正、HEIF、EXIF 3.1 标签）成本 ≥ 3 人日且易错；上游有 `core/data/src/androidTest/java/com/t8rin/imagetoolbox/core/data/image/Exif31MetadataInstrumentedTest.kt` 佐证 EXIF 3.1 支持。备选 `androidx.exifinterface`（官方、Maven Central、Apache-2.0），代价是不写 EXIF 3.1。

**裁剪 → 复制 `lib/cropper`**：34 个 `.kt`，Compose 原生（`ImageCropper.kt` 591 行 + `CropModifier.kt` + `state/{CropState,CropStateImpl,DynamicCropState,StaticCropState,TransformState}` + `model/{AspectRatios,CropAspectRatio,CropData,CropOutline,CropOutlineContainer,CropOutlineProperties,OutlineType}`），无 native、无 Hilt/Decompose。不选依赖 `advanced-crop` 的原因：它是 View 系（`AdvancedCropView` / `CropImageView` / `GestureCropImageView` / `TransformImageView` / `OverlayView`），Compose 里要 `AndroidView` 桥接，与「液态玻璃容器 + 统一主题」冲突；且它传递 `material3 1.5.0`（> 我们的 `1.5.0-alpha28`）、`coil 3.6.3`、`exif 8.4.4`，并带 949 KB arm64 `.so`。不选完全自研：比例吸附、网格、自由角、边界约束等手势细节自研需 4~6 人日且易出边界 bug。

**滤镜链 → 自研**：上游 `core/filters` + `feature/filters` 共 **800 kt**，混合 GPUImage、AGSL `RuntimeShader`（`ShaderEffectFilter` / `ShaderEffectGpuFilter`）、GMIC（`GMICFilterTransformation`）、JHLabs（`JhFilterTransformation`），整包复制不可行；我们只要 ≤ 20 个 ColorMatrix 级滤镜（亮度 / 对比度 / 饱和度 / 锐化 / 模糊 / 冷暖），3 人日可覆盖。

**标记层 → 自研**：`feature/draw` + `feature/markup-layers` 共 121 kt，强耦合上游 `domain` / `di` / `data/project`；涂鸦 / 文字 / 马赛克用 Canvas + 图层列表自研 4 人日。

**撤销 / 重做 → 自研**：上游无独立模块；我们必须用「操作日志 + 重放」而非全量快照（48 MP 快照 192 MB/步）。

**背景移除 → 暂缓**：ORT 1.32.0 arm64 34.7 MB（16 KB 就绪）、OpenCV 5.1.0 arm64 63.6 MB（prefab 与 jni 重复存 31.9 MB × 2）。两条路：A) 引 ORT（APK +34.7 MB）；B) 复用 `:native:enhance` 的 ncnn，把 u2netp 转 ncnn 格式（体积 0 增加，但需验证算子支持）。1.0.0 建议都不做。

**超分 → 复用**：上游 `lib/neural-tools` 不含 Real-ESRGAN；用户已拍板复用 `:native:enhance`（ncnn + Real-ESRGAN，Vulkan 编译期关闭、CPU only），只需新增「单张图片输入」通路（Bitmap ↔ ncnn mat、4× 上限、分块、可取消）。

**二维码 → 移出**：`lib/qrose` 是 vendored 的 `io.github.alexzhirkevich.qrose`（55 kt），`QuickieExtended` 在 JitPack 且带 CameraX 约束；生成用 ZXing core（Apache-2.0，Maven Central）足够，扫描属工具 Tab 场景。

**取色 → 依赖 + 复用**：`androidx.palette:palette:1.1.0`（Apache-2.0，Maven Central）+ 旧项目 B04 纯 Compose 取色器（274 行）。

### 3.3 体积与 ABI 账（arm64-v8a）

| 引入物 | APK 增量 | 说明 |
| --- | --- | --- |
| `exif:8.4.4` | ~0.14 MB | 纯 JVM，无 ABI |
| `advanced-crop:8.4.4` | ~0.95 MB + material3 / coil 升版 | 不推荐 |
| `gpuimage:8.4.4` | ~0.25 MB | 滤镜不需要 |
| `onnxruntime-android:1.32.0` | ~34.7 MB | 仅背景移除 |
| `org.opencv:opencv:5.1.0` | ~63.6 MB | 含 prefab 重复 |

→ 修图 Tab 1.0.0 建议只引 `exif`（Coil 体积另计），**native 增量为 0**。

### 3.4 版本冲突与缓解

| 冲突 | 详情 | 缓解 |
| --- | --- | --- |
| material3 | `advanced-crop` 传递 `1.5.0`（正式版）> 本项目 `1.5.0-alpha28` | 复制路线无此问题；若坚持依赖，必须升 material3（影响全项目 UI）；`force` 回 alpha28 有运行期风险，不推荐 |
| kotlin-stdlib | 传递 `2.4.21` > 本项目 Kotlin `2.4.20` | 同 minor，metadata 兼容；CI 用 `dependencyInsight` 确认，或把 Kotlin 升到 2.4.21 |
| coroutines | 传递 `1.11.0` = 本项目 `1.11.0` | 无冲突 |
| core-ktx | 传递 `1.19.1`，与 activity-compose `1.13.0` 同代 | 无冲突 |
| AGP / 工具链 | 上游 AGP 9.5.3 / Kotlin 2.4.21 / Compose 1.13.1 / compileSdk 37.2；本项目 AGP 9.4.1 / Kotlin 2.4.20 / compose-bom 2026.09.00 / compileSdk 37.0 | 复制路线必须在我们的工具链下重编译并在 CI 验证 |

## 4. 复制路线的 §3.1 合规台账（硬要求）

### 4.1 范围

只复制 `lib/cropper` 的 **34 个 `.kt`**。**不复制**：`feature/crop`（10 kt，耦合 Decompose / Hilt / `lib:opencv-tools` / `advanced-crop`）、`lib/gesture`（`AwaitPointerMotionEvent.kt` / `PointerMotionModifier.kt` / `TransformGesture.kt`，按实际 import 决定，最多补 3 个文件）、`AndroidManifest.xml`、任何 `res/` 与 `assets/`。上游 `lib/cropper/build.gradle.kts` 声明依赖 `libs.coil`、`libs.toolbox.exif`、`projects.lib.gesture`、`projects.core.resources` → 复制后必须用我们的 Coil、我们的 EXIF 方案、自研手势工具与 `core:theme` 资源替换，这是复制路线的隐藏成本（已含在 3.5 人日内）。

### 4.2 原文件头（必须原样保留，§3.1 第 2 条）

```kotlin
/*
 * ImageToolbox is an image editor for android
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */
```

实测 `lib/cropper/.../ImageCropper.kt`、`feature/crop/.../screenLogic/CropComponent.kt`、`lib/qrose/.../QrCodePainter.kt` 三处文件头**完全一致**（版权人 `T8RIN (Malik Mukhametzyanov)`，年份 2026）。

### 4.3 修改声明模板（加在原文件头**之后**，§3.1 第 3 条）

```kotlin
// Modified by saki-LinkDeck, 2026-12-08: 包名 com.t8rin.cropper → com.saki.linkdeck.photo.crop；主题色改取 core:theme；移除对 core:resources 与 lib:gesture 的依赖
```

与仓库既有惯例一致（`settings.gradle.kts`、`build.gradle.kts`、`docs/PROVENANCE.md` 已使用同一格式）。

### 4.4 逐文件台账（34 个 `.kt`）

上游前缀 `lib/cropper/src/main/java/com/t8rin/cropper/`；本项目前缀 `feature/photo/src/main/java/com/saki/linkdeck/photo/crop/`；全部「已修改」。

| # | 上游文件 | 本项目文件 | 修改摘要 |
| --- | --- | --- | --- |
| 1 | `ImageCropper.kt` | `ImageCropper.kt` | 改包名；Uri/ImageBitmap 加载换成我们的 Coil 管线；移除 `toolbox.exif` 依赖 |
| 2 | `CropModifier.kt` | `CropModifier.kt` | 改包名；手势改用自研 pointerInput |
| 3 | `ImageCropperState.kt` | `ImageCropperState.kt` | 改包名；状态提升到 ViewModel 可观察 |
| 4 | `TouchRegion.kt` | `TouchRegion.kt` | 改包名 |
| 5 | `crop/CropAgent.kt` | `crop/CropAgent.kt` | 改包名；裁剪执行改走我们的后台任务 + 可取消 |
| 6 | `draw/ImageDrawCanvas.kt` | `draw/ImageDrawCanvas.kt` | 改包名；网格/遮罩颜色取 `core:theme` |
| 7 | `draw/Overlay.kt` | `draw/Overlay.kt` | 改包名；遮罩颜色取 `core:theme` |
| 8 | `image/ImageScope.kt` | `image/ImageScope.kt` | 改包名 |
| 9 | `image/ImageWithConstraints.kt` | `image/ImageWithConstraints.kt` | 改包名；尺寸约束接入预览降采样上限 |
| 10 | `model/AspectRatios.kt` | `model/AspectRatios.kt` | 改包名；比例集合改为修图 Tab 需要的 6 项 |
| 11 | `model/CropAspectRatio.kt` | `model/CropAspectRatio.kt` | 改包名 |
| 12 | `model/CropData.kt` | `model/CropData.kt` | 改包名；序列化改用 kotlinx-serialization |
| 13 | `model/CropOutline.kt` | `model/CropOutline.kt` | 改包名 |
| 14 | `model/CropOutlineContainer.kt` | `model/CropOutlineContainer.kt` | 改包名 |
| 15 | `model/CropOutlineProperties.kt` | `model/CropOutlineProperties.kt` | 改包名；描边色取 `core:theme` |
| 16 | `model/OutlineType.kt` | `model/OutlineType.kt` | 改包名 |
| 17 | `settings/CropDefaults.kt` | `settings/CropDefaults.kt` | 改包名；默认值按修图 Tab 调整 |
| 18 | `settings/CropType.kt` | `settings/CropType.kt` | 改包名 |
| 19 | `settings/Paths.kt` | `settings/Paths.kt` | 改包名 |
| 20 | `state/CropState.kt` | `state/CropState.kt` | 改包名 |
| 21 | `state/CropStateImpl.kt` | `state/CropStateImpl.kt` | 改包名 |
| 22 | `state/DynamicCropState.kt` | `state/DynamicCropState.kt` | 改包名 |
| 23 | `state/StaticCropState.kt` | `state/StaticCropState.kt` | 改包名 |
| 24 | `state/TransformState.kt` | `state/TransformState.kt` | 改包名；与撤销/重做栈对接 |
| 25 | `util/DimensionUtil.kt` | `util/DimensionUtil.kt` | 改包名 |
| 26 | `util/DrawScopeUtils.kt` | `util/DrawScopeUtils.kt` | 改包名 |
| 27 | `util/ImageContentScaleUtil.kt` | `util/ImageContentScaleUtil.kt` | 改包名 |
| 28 | `util/OffsetUtil.kt` | `util/OffsetUtil.kt` | 改包名 |
| 29 | `util/ShapeUtils.kt` | `util/ShapeUtils.kt` | 改包名 |
| 30 | `util/ZoomLevel.kt` | `util/ZoomLevel.kt` | 改包名 |
| 31 | `util/ZoomUtil.kt` | `util/ZoomUtil.kt` | 改包名 |
| 32 | `widget/AspectRatioSlectionCard.kt` | `widget/AspectRatioSlectionCard.kt` | 改包名；卡片改液态玻璃容器（保留原文件头） |
| 33 | `widget/CropFrameDisplayCard.kt` | `widget/CropFrameDisplayCard.kt` | 改包名；UI 重写为统一主题 |
| 34 | `widget/GridImageLayout.kt` | `widget/GridImageLayout.kt` | 改包名；UI 重写为统一主题 |

可选：`lib/cropper/src/test/java/com/t8rin/cropper/ImageCropperStateTest.kt` 与 `.../crop/CropRectRoundingTest.kt`（复制后改包名，登记为「已修改」）；`lib/gesture` 的 3 个文件按实际 import 决定。

### 4.5 LICENSE 全文与 NOTICE 检查结果

| 检查项 | 结果 | 动作 |
| --- | --- | --- |
| 上游根 LICENSE | Apache-2.0 全文，11,357 B，`sha256 c71d239d…0ab4` | 复制为 `LICENSES/Apache-2.0.txt`，记录同 sha256 |
| 上游 NOTICE | 无（根目录与所有模块目录） | §3.1 第 4 条义务**当前为空**；每次升级复查（§4.7） |
| `lib/cropper` 目录内独立许可 | 无（目录仅 `.gitignore`、`build.gradle.kts`、`src/`） | 以根 LICENSE 为准 |
| 上游第三方资产许可 | `feature/code-preview/.../themes/LICENSE`、`pdf20examples-NOTICE.md` 等 | 不复制任何资产，与本项目无关 |
| 名称与商标（§3.1 第 5 条） | 不使用 ImageToolbox 名称与 Logo | 仅在 PROVENANCE / 关于页写事实说明「部分代码改编自 ImageToolbox（Apache-2.0）」 |
| 整体许可（§3.1 第 7 条） | Apache-2.0 可并入 GPL-3.0 项目 | 本项目整体仍按 GPL-3.0 分发，Apache 文件头与声明保留 |
| 关于页（§3.1 第 8 条） | 由 `THIRD_PARTY_NOTICES.md` 生成 | M5.5 实施时补「我的 → 关于 → 开源许可」条目 |

### 4.6 `docs/PROVENANCE.md` 登记字段（§3.1 第 6 条）

在现有 `docs/PROVENANCE.md` 追加一节「ImageToolbox（Apache-2.0）」，沿用现有「项目 | 内容」表 + 逐文件表：

| 字段 | 示例值 |
| --- | --- |
| 上游仓库 | <https://github.com/T8RIN/ImageToolbox> |
| 上游 commit | `665b25bf7801cca57291e3be2ff9dcf7d3c6ceaf`（master，2026-12-08） |
| 上游文件路径 | `lib/cropper/src/main/java/com/t8rin/cropper/ImageCropper.kt` |
| 取用日期 | 2026-12-08 |
| 是否修改 | 是 |
| 修改摘要 | 改包名；主题取 `core:theme`；移除 `core:resources` / `lib:gesture` 依赖 |
| 本项目文件 | `feature/photo/src/main/java/com/saki/linkdeck/photo/crop/ImageCropper.kt` |
| 许可 | Apache-2.0（LICENSE `sha256 c71d239d…0ab4`） |
| 上游文件 sha256 | 复制前逐文件 `sha256sum` 记录 |
| NOTICE 检查日期 | 2026-12-08（上游无 NOTICE） |

### 4.7 升级上游时的复查清单

1. `git ls-remote` 取新 commit；2. 检索是否新增 NOTICE；3. 重新核对 LICENSE sha256；4. 逐文件 diff 决定是否同步；5. 更新 PROVENANCE 的 commit 与取用日期；6. 重跑 §7 CI 检查；7. 复查上游是否新增第三方资产（不复制）。

## 5. 依赖路线的坐标清单

| 坐标 | 许可证 | Maven Central | 16 KB | 与本项目冲突 | 建议 |
| --- | --- | --- | --- | --- | --- |
| `com.github.T8RIN.ImageToolboxLibs:exif:8.4.4` | Apache-2.0（POM 声明） | 否（JitPack） | 无关（无 `.so`） | stdlib 2.4.21 > 2.4.20；其余一致 | **推荐** |
| `com.github.T8RIN.ImageToolboxLibs:advanced-crop:8.4.4` | Apache-2.0 | 否 | arm64 `0x4000` 就绪 | material3 1.5.0 > alpha28；coil 3.6.3；exif 8.4.4 | 不推荐 |
| `com.github.T8RIN.ImageToolboxLibs:gpuimage:8.4.4` | Apache-2.0 | 否 | arm64 `0x4000` 就绪 | 无 | 不需要 |
| `com.github.T8RIN.ImageToolboxLibs:androidwm:8.4.4` | Apache-2.0 | 否 | 无关 | 无 | 不需要（自研水印） |
| `com.github.T8RIN.ImageToolboxLibs:jhlabs:8.4.4` | Apache-2.0 | 否 | 无关 | 无 | 不需要 |
| `com.github.T8RIN.ImageToolboxLibs:histogram / awebp / tiff-coder:8.4.4` | Apache-2.0 | 否 | 无关 | 无 | 备选 |
| `com.google.zxing:core:3.5.4` | Apache-2.0 | 是 | 无关 | 无 | 二维码生成（若做） |
| `androidx.palette:palette:1.1.0` | Apache-2.0 | 是 | 无关 | 无 | 取色 |
| `androidx.exifinterface:exifinterface:1.4.x` | Apache-2.0 | 是 | 无关 | 无 | EXIF 备选（不写 EXIF 3.1） |
| `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` | MIT | 是 | arm64 `0x4000` 就绪 | 无 | 仅背景移除（+34.7 MB） |
| `org.opencv:opencv:5.1.0` | Apache-2.0 | 是 | arm64 `0x4000` 就绪 | 无 | 不引入（+63.6 MB） |
| `io.coil-kt.coil3:coil:3.6.3` | Apache-2.0 | 是 | 无关 | 与 advanced-crop 传递版本一致 | 修图选图 / 加载需要 |
| `com.github.T8RIN.QuickieExtended:quickie-foss:1.19.1` | Apache-2.0 | 否 | 需实测 | CameraX 版本约束 | 不引入 |

**Maven Central 核实**：`g:"com.t8rin"` → `numFound = 0`；`g:"io.github.t8rin"` → `numFound = 0`。T8RIN 产物只存在于 JitPack；`settings.gradle.kts` 已声明 `maven("https://jitpack.io")`。

**JitPack 风险与缓解**：JitPack 是第三方按需构建服务，存在不可用 / 产物变化风险。缓解：pin 死 `8.4.4`；记录 AAR sha256；把 `exif-8.4.4.aar` 与 pom 备份到仓库 `third_party/`（或本地 maven）并在 PROVENANCE 登记；CI 增加一次 `--offline` 回归任务。

## 6. AI 模型与字体等资源许可核对（§3.1 第 9 条）

| 资源 | 来源 | 许可结论 | 打包策略 |
| --- | --- | --- | --- |
| Real-ESRGAN 权重（x2 / x4） | `xinntao/Real-ESRGAN` | 仓库根 LICENSE = **BSD 3-Clause**（`Copyright (c) 2021, Xintao Wang`）；README 无非商业 / 署名附加条款；**无单独权重许可文件** | 不随 APK；按需下载，下载前展示来源、许可、sha256；记录上游 commit |
| Real-ESRGAN ncnn 转换模型 | `xinntao/Real-ESRGAN-ncnn-vulkan` | **MIT**（`Copyright (c) 2021 Xintao Wang`） | 同上；`:native:enhance` 已在用，需在 M0 登记 |
| ncnn 运行时 | Tencent/ncnn | 需按 M0 核对（计划书第 350 行风险项） | 已在 `:native:enhance`；CI 校验 16 KB 对齐 |
| RIFE v4.6 权重 | Practical-RIFE | 需按 M0 核对 | 视频增强用，修图不涉及 |
| u2netp.onnx（背景移除） | `xuebinqin/U-2-Net` | 仓库 LICENSE = **Apache-2.0**（实测首行 `Apache License` / `Version 2.0, January 2004`） | 不打包；按需下载 + sha256；上游仓库内的 `u2netp.onnx` 副本**不复制** |
| `version-RFB-320.onnx`（人脸检测） | 上游 assets | 未核对 | **不打包** |
| `face_detection_yunet_2026may.onnx` | `opencv/opencv_zoo` | 仓库 LICENSE = **Apache-2.0**；模型目录可能另有条款 | **不打包**（修图不需要） |
| ONNX Runtime 1.32.0 | `microsoft/onnxruntime` | **MIT** | 仅在选 ORT 路线时随 APK（+34.7 MB） |
| OpenCV 5.1.0 | `opencv/opencv` | Apache-2.0 | 不引入 |
| Noto CJK 字体 | `notofonts/noto-cjk` | **SIL Open Font License 1.1**（`Sans/LICENSE`、`Serif/LICENSE` 实测；根 `LICENSE` 返回 404） | 1.0.0 用系统字体；若需自带可打包（OFL 允许随 APK 分发，须带许可文本） |
| ImageToolbox 自带 29 个 ttf | 上游 `core/resources/.../font/` | 未逐个核对 | **不打包** |
| 4x-UltraSharp 等第三方二次训练超分模型 | 社区 | 通常为 CC BY-NC-SA 4.0（非商业） | **不打包、不提供下载** |

## 7. CI 文件头检查脚本设计（§3.1 第 11 条）

### 7.1 检查什么（6 项）

1. `docs/PROVENANCE.md` 登记的每个本项目文件存在；
2. 文件前 30 行含原文件头关键串 `Licensed under the Apache License, Version 2.0` 且含 `Copyright (c)` 原始版权人行（署名不得改写）；
3. 登记为「已修改」的文件必须在文件头之后出现 `Modified by saki-LinkDeck` 且带日期；
4. 反向检查：`feature/photo/**` 下所有 `.kt` 若含 Apache 头或 `T8RIN`，必须在 PROVENANCE 中登记（防漏登）；
5. `LICENSES/Apache-2.0.txt` 存在且 `sha256 = c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4`；
6. `ImageToolbox` 字样只允许出现在文件头、`docs/PROVENANCE.md`、`THIRD_PARTY_NOTICES.md`（不得进应用名 / 图标 / 用户可见文案）；PROVENANCE 中存在「NOTICE 检查日期」字段。

### 7.2 脚本骨架（`scripts/check-provenance.py`，M5.5 实施时落地；本次不创建文件）

```python
#!/usr/bin/env python3
import hashlib, pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
APACHE_SHA256 = "c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4"
HEADER = "Licensed under the Apache License, Version 2.0"
MOD = re.compile(r"^//\s*Modified by saki-LinkDeck,\s*\d{4}-\d{2}-\d{2}:")
errors, registered = [], {}
for line in (ROOT / "docs/PROVENANCE.md").read_text("utf-8").splitlines():
    if not line.startswith("|"):
        continue
    for cell in (c.strip() for c in line.strip("|").split("|")):
        if cell.endswith(".kt") and "/" in cell:
            registered[cell] = "是" in line

for rel, modified in registered.items():
    p = ROOT / rel
    if not p.exists():
        errors.append(f"[MISSING] {rel}"); continue
    head = "\n".join(p.read_text("utf-8").splitlines()[:30])
    if HEADER not in head or "Copyright (c)" not in head:
        errors.append(f"[NO-HEADER] {rel}")
    if modified and not any(MOD.match(l) for l in head.splitlines()):
        errors.append(f"[NO-MODIFICATION-NOTICE] {rel}")
for p in (ROOT / "feature/photo").rglob("*.kt"):
    rel, text = str(p.relative_to(ROOT)), p.read_text("utf-8")
    if (HEADER in text or "T8RIN" in text) and rel not in registered:
        errors.append(f"[UNREGISTERED] {rel}")
lic = ROOT / "LICENSES/Apache-2.0.txt"
if not lic.exists() or hashlib.sha256(lic.read_bytes()).hexdigest() != APACHE_SHA256:
    errors.append("[LICENSE] LICENSES/Apache-2.0.txt 缺失或 sha256 不匹配")
print("\n".join(errors))
sys.exit(1 if errors else 0)
```

### 7.3 在 GitHub Actions 里跑

```yaml
- name: Check provenance & file headers
  run: python3 scripts/check-provenance.py
```

放在现有 lint / test job 之前，PR 必跑、fail-fast（退出码 1 即失败）。因为本仓库不允许本地构建，所有编译期验证都在 Actions 完成。

### 7.4 附加：16 KB 对齐检查（交给 Actions）

```yaml
- name: Verify 16 KB alignment (arm64-v8a)
  run: |
    unzip -o app-release.apk 'lib/arm64-v8a/*.so' -d /tmp/apk
    for so in /tmp/apk/lib/arm64-v8a/*.so; do
      llvm-readelf -l "$so" | awk '/LOAD/{print $NF}' | sort -u | grep -qv '^0x4000$' \
        && { echo "[NOT-16KB] $so"; exit 1; }
    done
```

### 7.5 失败示例

```text
[MISSING] feature/photo/src/main/java/com/saki/linkdeck/photo/crop/ImageCropper.kt
[NO-HEADER] feature/photo/src/main/java/com/saki/linkdeck/photo/crop/state/CropStateImpl.kt
[NO-MODIFICATION-NOTICE] feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/AspectRatios.kt
[UNREGISTERED] feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/ZoomUtil.kt
[LICENSE] LICENSES/Apache-2.0.txt 缺失或 sha256 不匹配
Error: Process completed with exit code 1.
```

## 8. 待用户拍板的问题（编号 + 推荐默认值）

| # | 问题 | 推荐默认值 |
| --- | --- | --- |
| 1 | Must / Should 范围 | 1.0.0 = Must 12 项 + 超分 + 取色（26 人日）；标记层先做涂鸦 / 文字 / 马赛克，形状后置 |
| 2 | AI 模型下载源与许可 | GitHub Releases 直链（xinntao/Real-ESRGAN 官方权重，BSD-3）+ 国内镜像兜底；下载前展示来源 / 许可 / sha256；不随 APK；不使用 4x-UltraSharp 等非商业模型 |
| 3 | 背景移除是否进 1.0.0 | 不进（ORT +34.7 MB；ncnn 转换需验证算子）；1.1.0 再评估 |
| 4 | 裁剪路线 | 复制 `lib/cropper`（3.5 人日含合规）；备选依赖 `advanced-crop`（须接受 material3 升 1.5.0 + View 桥接） |
| 5 | EXIF 库 | `ImageToolboxLibs:exif:8.4.4`（JitPack，140 KB，支持 EXIF 3.1）；备选 `androidx.exifinterface` |
| 6 | 是否接受 JitPack 依赖 | 接受，但 pin 版本 + 记录 sha256 + 备份 AAR 到 `third_party/` |
| 7 | Kotlin / material3 是否随上游升级 | 保持 Kotlin 2.4.20 + material3 1.5.0-alpha28（复制路线无冲突）；若选 `advanced-crop` 则必须升 material3 |
| 8 | 超分产品形态 | 修图 Tab 内「AI 增强」按钮；4× 上限；输入 > 12 MP 先降采样并提示；分块处理可取消 |
| 9 | 撤销 / 重做内存策略 | 操作日志 + 重放；快照只存 ≤ 2 MP 预览 |
| 10 | AVIF / JXL | 1.0.0 不做 |
| 11 | 大图上限 | 预览 ≤ 2 MP、导出 ≤ 48 MP，超出降采样并提示 |

## 9. 风险与回退

- JitPack 不可用或产物变化 → 切 `androidx.exifinterface`，或使用 `third_party/` 备份 AAR。
- 复制裁剪与我们的编辑栈 / 主题不合 → 回退自研裁剪（+2 人日）或 `advanced-crop`（升 material3）。
- ncnn / ORT 未通过 16 KB 检查 → 关闭对应功能开关（超分 / 背景移除入口隐藏）。
- 上游升级引入新 NOTICE 或许可变更 → 按 §4.7 复查；拿不准写 `docs/OPEN_QUESTIONS.md`，不复制。

## 附录 A：证据与复现命令（只读）

`git ls-remote https://github.com/T8RIN/ImageToolbox refs/heads/master`；`curl -sS https://raw.githubusercontent.com/T8RIN/ImageToolbox/master/LICENSE | sha256sum`；`curl -sS -o exif.aar https://jitpack.io/com/github/T8RIN/ImageToolboxLibs/exif/8.4.4/exif-8.4.4.aar`；`curl -sS "https://search.maven.org/solrsearch/select?q=g:%22com.t8rin%22&rows=1&wt=json"`。

本次实测缓存（未纳入仓库）：`/tmp/aar/`（8 个 AAR + pom、`ort.aar`、`opencv.aar`）、`/tmp/it_tree.json`（上游 git tree，7,797 条目）、`/tmp/it_versions.toml`、`/tmp/it_LICENSE`、`/tmp/resr_lic.txt`、`/tmp/resr_ncnn_lic.txt`。
