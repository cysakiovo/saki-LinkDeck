# ADR：工具 Tab 原生增强实现（:native:enhance、模型按需下载、后台服务）

- 状态：已采纳（M5 Slice 1，2026-12-08）
- 关联：docs/tools-inventory.md（A12 / A13 / A14 / A17 / A20 / A21）、docs/PROVENANCE.md、THIRD_PARTY_NOTICES.md、docs/OPEN_QUESTIONS.md

## 1. 背景与范围

M5 工具 Tab 第一部分需要：工具 shell、:native:enhance（ncnn + RIFE + Real-ESRGAN，CPU only，arm64-v8a）、AI 模型按需下载，以及 A13（超分）与 A17（后台增强服务）。A12 / A14 / A20 / A21 与内存预算重写属于 Slice 2，本 ADR 只记录它们的现状与接口预留。

## 2. 决策

### 2.1 模块与 JNI 命名空间

- 原生库放在库模块 :native:enhance，namespace 为 `com.saki.linkdeck.enhance`。`native` 是 Java 关键字，不能作为包名段，因此不能写成 `com.saki.linkdeck.native.enhance`。
- JNI 导出符号统一为 `Java_com_saki_linkdeck_enhance_EnhanceNative_*`（旧项目的 `Java_com_saki_videocut_enhance_EnhanceNative_*` 已整体改名，共 15 个导出）。
- Kotlin 侧只把 JNI 包装（`EnhanceNative`、`EnhanceException`）放在 :native:enhance；视频管线、模型下载、服务与 UI 放在 :feature:tools 的 `com.saki.linkdeck.feature.tools.enhance` 包下。理由：JNI 命名空间必须与加载库的模块一致，而管线依赖 Android 媒体 API，不适合放进纯 JNI 模块。

### 2.2 只保留 arm64-v8a，Vulkan 编译期关闭

- `defaultConfig.ndk.abiFilters` 只保留 `arm64-v8a`。
- CMake 参数固定 `-DENHANCE_ENABLE_VULKAN=OFF` 与 `-DENHANCE_LINK_VULKAN=OFF`，与旧项目一致（旧版 Vulkan 本来就是编译期关闭）。glslang 静态库仍随源码保留（ncnn 的 INTERFACE_LINK_LIBRARIES 引用它），但不链接 Vulkan。
- `EnhanceNative.vulkanCompiledSafe()` 直接返回 false，Kotlin 侧不声明 `vulkanCompiled` 的 external 方法（JNI 侧本就没有该符号）。

### 2.3 16 KB 页对齐

- CMake 在 libenhance.so 的链接参数上加 `-Wl,-z,max-page-size=16384` 与 `-Wl,-z,common-page-size=16384`（`native/enhance/src/main/cpp/CMakeLists.txt` 的 `target_link_options`）。
- 验证方式：`scripts/verify-so-alignment.sh` 用 `llvm-readelf -l` 读取每个 LOAD 段的 Align，要求全部不小于 `0x4000`；任一段小于 0x4000 时以 `::error::` 退出 1，找不到 readelf 或 .so 时退出 2。脚本按 NDK_HOME → ANDROID_NDK_HOME → ANDROID_HOME / ANDROID_SDK_ROOT 下的 `ndk/*/toolchains/llvm/prebuilt/*/bin/llvm-readelf` → PATH 的顺序定位 readelf；不带参数时在当前目录递归查找 `libenhance.so`。
- 本地实测（NDK 26.1.10909125 + CMake 3.22.1，ANDROID_ABI=arm64-v8a，ANDROID_STL=c++_shared，Release）：libenhance.so 13,228,840 字节，3 个 LOAD 段 Align 均为 0x4000，脚本输出 PASS。

### 2.4 externalNativeBuild 的探测式启用

- `native/enhance/build.gradle.kts` 用 Gradle 属性 `-PenhanceNative=true|false|auto` 控制（默认 auto）：auto 时只有 SDK 目录下同时存在 `ndk/26.1.10909125` 与 `cmake/3.22.1` 才配置 `ndkVersion` 与 `externalNativeBuild`。
- 探测结果写入 `BuildConfig.ENHANCE_NATIVE_BUILT`，Kotlin 侧据此把工具置灰并给出原因「当前构建未包含原生增强库」。
- 理由：`.github/workflows/build.yml` 原本只在 `app/src/main/cpp/CMakeLists.txt` 存在或 `app/build.gradle.kts` 含 externalNativeBuild 时安装 NDK / CMake，库模块形态下两个条件都不成立；探测保证工作流未同步时 CI 不会因缺 NDK 变红。

### 2.5 CI 工作流改动（lead 授权的单行）

`build.yml` 的「按需安装 NDK 与 CMake」条件改为（仅此一行，逐字一致）：

    if [ -f app/src/main/cpp/CMakeLists.txt ] || grep -q externalNativeBuild app/build.gradle.kts || [ -f native/enhance/src/main/cpp/CMakeLists.txt ]; then

### 2.6 模型按需下载

- 模型权重（约 13 MB）不随 APK 分发。清单在 `feature/tools/src/main/assets/enhance_models.json`，字段：url、fallbackUrls、sha256、sizeBytes、licenseSpdx、licenseUrl、sourceUrl、licenseVerified、licenseNote、placeholder。
- 落盘位置：`context.filesDir/models/<subdir>/`（`ModelStore.root`）。未下载时工具条目 `available=false`，`unavailableReason` 为「需要先下载模型」。
- 下载流程：`ModelScreen` 先弹窗展示许可 SPDX、许可链接、来源链接、文件大小与 sha256 前缀，用户确认后才调用 `ModelDownloader.download`。下载用 OkHttp 流式写入 `.part`，支持 Range 断点续传（仅 206 才追加，否则整包重下），完成后校验 sha256 与大小，失败重试 3 次（每个 url 依次尝试），全部通过才 rename 并复查 `modelFilesReady`。
- 清单里的 URL 目前是占位（GitHub Release cysakiovo/saki-LinkDeck 的 models-v1 标签 + 阿里云 OSS 备用），`placeholder=true`，sha256 与 sizeBytes 是旧项目真实模型文件的值；上线前必须替换（见 `docs/OPEN_QUESTIONS.md`）。
- Real-ESRGAN 权重许可未核对：清单里 `licenseSpdx` 写 `NOASSERTION`、`licenseVerified=false`，界面提示「该权重许可尚未核对，仅记录事实」。

### 2.7 A13 超分：图片与视频两条输入通路

- 图片通路（新增）：Photo Picker（`PickVisualMedia`，ImageOnly）或 SAF（`OpenDocument` image/*）选图 → 预览 → 选择 1.5x / 2x → `EnhanceService` 前台服务执行 → 结果导出到 MediaStore 的 `Pictures/LinkDeck`，或用 SAF（`CreateDocument` image/jpeg）另存。
- 视频通路：选视频 → 复制到 `filesDir/temp` → `EnhancePipelineImpl.probe` 显示分辨率 / 帧率 / 时长 → 目标帧率（0 / 30 / 60）与倍率（0 / 1.5 / 2）→ 服务执行 → 输出到 `filesDir/exports`。
- 原生超分格式：输入输出都是 RGB 3 通道 packed 的 direct ByteBuffer；内部先 4x 再 area 缩放到目标尺寸；输入单边上限 2048（8192 / 4），tile 重叠 16。图片通路按 128 行 strip 读写以压峰值内存，并用 `EnhanceGuard.fitsUpscaleBudget` 做前置预算检查。

### 2.8 A17：前台服务 + 通知栏 + 唤醒锁，不做悬浮窗

- `EnhanceService` 是前台服务，`foregroundServiceType` 在 SDK >= 35 用 mediaProcessing、29..34 用 dataSync（`ForegroundTypes.foregroundServiceTypeFor`），清单声明 `dataSync|mediaProcessing`。
- 进度通过通知栏与应用内进度页（`enhance.tasks` 工具）两处呈现，状态桥是同进程的 `EnhanceTask`（StateFlow）。
- 唤醒锁：PARTIAL_WAKE_LOCK（tag `LinkDeck:Enhance`，`setReferenceCounted(false)`），首次 acquire 10 分钟，进度回调里 renew（距上次不足 1 分钟不真正续）。
- targetSdk 37 的时限：同时 override `onTimeout(int)` 与 `onTimeout(int, int)`。收到时限后降级为 detach：`stopForeground(STOP_FOREGROUND_DETACH)` 并继续跑（续跑），任务状态标记 degraded；完成时先 `stopForeground(STOP_FOREGROUND_REMOVE)` 再用普通通知收尾，避免 onDestroy 连带移除。
- 取消：`stopService` → onDestroy 里 `pipeline.cancel()`、`EnhanceTask.cancel()`、`wake.release()`。

### 2.9 工具 shell

- `ToolsScreen(bottomInnerPadding: Dp)` 签名不变（app 的 MainActivity 按此调用）。按 `ToolGroup` 分组列出 `ToolRegistry.all()`，支持按标题 / 摘要搜索（不区分大小写），点击进入 `ToolEntry.content`，onBack 返回列表。
- 不可用项置灰（图标与标题 alpha 0.4）并显示 `unavailableReason`，点击时用 Snackbar 提示原因。
- 宽屏：`LazyVerticalGrid(GridCells.Adaptive(minSize = 320.dp))`，分组表头用 `GridItemSpan(maxLineSpan)`。
- 全部用 :core:ui 的 `ExpressiveScaffold` / `LargeFlexibleTopAppBar` / `expressiveTopAppBarColors` / `TonalCard` 与 `MaterialTheme.colorScheme`，不写死颜色。
- `ToolProvider` 无参构造且 `entries()` 没有 Context，因此用启动期 ContentProvider（`ToolsContextProvider`，authorities 为 applicationId 加 `.tools.appcontext`，exported=false）把 applicationContext 存进 `ToolsAppContext`，供判断模型是否已下载；模型装 / 删后 `ToolsRefresh.bump()` 让列表重读注册表。
- 搜索栏没有用 core/ui 的 `SearchAppBar`：仓库里没有调用先例，其内容只渲染在 `ExpandedFullScreenContainedSearchBar` 内，折叠态可见性无法本地验证，风险高；改为自绘 M3 `TextField`。

### 2.10 A20 / A21 的接口预留

- A20：本地导入已按 Photo Picker / SAF 实现（图片与视频两条通路都用系统选择器，不申请存储权限）。
- A21：落盘工具在 :feature:tools 内部的 `com.saki.linkdeck.feature.tools.save` 包，接口 `GallerySaver`（saveImage / saveVideo / writeImageToUri），实现 `MediaStoreSaver` 写 `Pictures/LinkDeck` 与 `Movies/LinkDeck`；修图 Tab 后续接同一个接口即可，本次未改动 feature/photo。

## 3. 后果与已知限制

- 模型 URL 是占位，下载在真实产物上传前必然失败（预期行为，界面会显示失败原因）。
- 内存预算仍是旧项目的推算值（`EnhanceGuard.ENHANCE_DEFAULT_BUDGET_BYTES` = 384 MB），Slice 2 按实测重写；线程数与 FP16 开关尚未接入设置（A16）。
- A12 的工具条目已登记（指向视频 Tab），管线已支持 targetFps 补帧，但按任务书完整验收放在 Slice 2；A14 局部预览增强未实现。
- 本机没有跑 ./gradlew，编译验证只靠 GitHub Actions；本地只用 NDK 的 cmake / ninja 直接构建验证过 .so 与对齐。

## 4. 验证方式

本地（不经过 Gradle，NDK 26.1.10909125 + CMake 3.22.1）：

    /opt/android-sdk/cmake/3.22.1/bin/cmake -S native/enhance/src/main/cpp -B /tmp/m5n-native-build -G Ninja -DCMAKE_MAKE_PROGRAM=/opt/android-sdk/cmake/3.22.1/bin/ninja -DCMAKE_TOOLCHAIN_FILE=/opt/android-sdk/ndk/26.1.10909125/build/cmake/android.toolchain.cmake -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-24 -DANDROID_STL=c++_shared -DCMAKE_BUILD_TYPE=Release
    /opt/android-sdk/cmake/3.22.1/bin/cmake --build /tmp/m5n-native-build -j 8
    NDK_HOME=/opt/android-sdk/ndk/26.1.10909125 bash scripts/verify-so-alignment.sh /tmp/m5n-native-build/libenhance.so

说明：本地用 ANDROID_PLATFORM=android-24 只为快速验证链接与对齐，模块 minSdk 仍由根工程统一为 31。

CI：解包 APK 后对 `lib/arm64-v8a/libenhance.so` 运行 `scripts/verify-so-alignment.sh`。

## 5. 真机待验证清单

1. libenhance.so 在 16 KB 页设备上加载与推理（超分、补帧）。
2. 图片超分：Photo Picker 与 SAF 两条选图路径、1.5x / 2x、导出到相册与 SAF 另存。
3. 视频增强：probe 信息、目标帧率与倍率、输出可播放。
4. 模型下载：真实 URL、许可弹窗、断点续传、sha256 校验失败与重试。
5. 前台服务：通知栏进度、取消、onTimeout 降级后的续跑与收尾通知、唤醒锁释放。
6. 工具 shell：分组、搜索、进入与返回、不可用项置灰与原因、宽屏布局。

## 6. Slice 2 补充（2026-12-08）

### 6.1 内存预算：运行时推导

- 新增 `EnhanceBudget`：`availMem * 0.35`，夹在 96 MB–384 MB；无 `ActivityManager` 或读取异常时取 384 MB。
- `EnhancePipelineImpl`（`fitsUpscaleBudget` / `fitsInterpolateBudget` / `suggestTileSize`）与 `ImageUpscaler` 均改用 `EnhanceBudget.current(context)`；`EnhanceGuard.ENHANCE_DEFAULT_BUDGET_BYTES` 保留定义但不再被引用。
- 每像素字节系数仍是旧项目的推算值，未做真机实测（见 docs/OPEN_QUESTIONS.md Q32）。

### 6.2 线程数与 FP16 走设置（A16）

- `EnhanceSettings` 用 SharedPreferences `enhance_settings` 保存 `threads`（0 = 自动）与 `fp16`；`applyTuning(context)` 在原生库可用时调用 `EnhanceNative.setThreadsSafe(EnhanceTuning.normalizeThreadChoice(...))` 与 `EnhanceNative.setFp16Safe(requested && fp16SupportedSafe())`。
- 管线与单图通路在 `EnhanceNative.init()` 前后各调用一次 `applyTuning()`。
- 工具条目 `enhance.settings`（系统组）指向 `EnhanceSettingsScreen`，显示当前预算与「每像素系数仍为推算值」。

### 6.3 A12 / A14 / A21

- A12：视频 Tab 目标帧率预设改为 0 / 60 / 90 / 120（管线约束 ≤120）。
- A14：视频 Tab 新增「局部预览（只处理前 5 秒）」开关，开启时 `EnhanceService.Request.previewSeconds = 5`，由 `runVideo` 透传给 `EnhanceJob`。
- A21：视频结果新增「保存到相册」（`MediaStoreSaver.saveVideo` → `Movies/LinkDeck`）与 SAF 另存为（`CreateDocument("video/mp4")`）；图片结果保持自动写入 `Pictures/LinkDeck` 与 SAF 另存为。
- 修图 Tab 尚未接入 `GallerySaver`（`feature/photo` 为禁区），见 docs/OPEN_QUESTIONS.md Q33。
