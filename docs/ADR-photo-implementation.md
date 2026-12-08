# ADR：M5.5 修图 Tab 实施记录（Slice 1）

- 状态：Slice 1 已实现（大图安全基建 + 几何 / 格式 / EXIF / 输出）
- 日期：2026-12-08
- 分支：`m5-photo`（基线 `origin/m0-skeleton` @ `9a735db`）
- 决策来源：`docs/ADR-photo-toolbox.md`（本文件只记录「怎么实现」，不改决策）

## 1. 模块结构与包划分

模块：`:feature:photo`（namespace `com.saki.linkdeck.feature.photo`，只依赖 `:core:common` + `:core:ui` + Compose + activity-compose + material-icons-extended + foundation + androidx.exifinterface）。

| 包 | 职责 | 关键类型 |
|---|---|---|
| `com.saki.linkdeck.feature.photo.decode` | 尺寸探测、统一解码入口、内存预算 | `ImageSize`、`ImageSizeProbe`、`DecodeResult`、`SafeBitmapDecoder`、`MemoryBudget` |
| `...photo.session` | 纯 Kotlin 的会话模型（可 JVM 单测） | `PixelRect`、`NormalizedRect`、`PhotoOp`、`OpLog` |
| `...photo.ops` | 位图算子与编码 | `BitmapOps`、`OutputFormat`、`FormatEncoder` |
| `...photo.exif` | EXIF 读取 / 改写 / 清除策略 | `ExifEntry`、`ExifPolicy`、`ExifTools` |
| `...photo.save` | 临时文件、相册（MediaStore）、SAF、分享 | `MediaSaver` |
| `...photo.export` | 导出管线（解码 → 重放 → 编码 → EXIF → 落盘） | `ExportRequest`、`ExportResult`、`ExportPipeline` |
| `...photo.ui` | Compose UI | `PhotoEditor`、`PhotoPanels` |
| `...photo`（根） | 入口与状态 | `PhotoScreen`、`PhotoViewModel`、`PhotoUiState` |
| `com.saki.linkdeck.photo.crop` | 上游 ImageToolbox `lib/cropper` 复制改造（34 kt） | `ImageCropper`、`ImageCropperState`、`CropDefaults` 等 |
| `com.saki.linkdeck.photo.gesture` | 上游 ImageToolbox `lib/gesture` 复制改造（3 kt） | `detectTransformGestures`、`detectMotionEventsAsList` |

## 2. 数据流

1. 选图：系统 Photo Picker（`PickMultipleVisualMedia`）→ URI 队列（不复制原图）。
2. 打开某张：`ImageSizeProbe.probe` 只读尺寸 → `SafeBitmapDecoder.decodeForPreview`（≤2 MP）得到源预览位图，源位图在会话内只解码一次。
3. 编辑：每次操作追加一条 `PhotoOp` 到 `OpLog`；预览 = 源预览 + `BitmapOps.applyAll(ops)` 重放。
4. 导出：`ExportPipeline.export` 重新从源 URI 解码（≤48 MP）→ 按日志顺序重放同一批 `PhotoOp` → `FormatEncoder` 编码（必要时二分求质量）→ 按 `ExifPolicy` 写 / 不写 EXIF → 落 `cacheDir/photo_export` → MediaStore / SAF / 分享。

预览与导出走同一套 `PhotoOp` 重放，保证「所见即所得」，且不需要维护逆操作。

## 3. 操作日志与撤销 / 重做

- `PhotoOp` 是 `sealed interface`，本片 4 种：`Crop(rect: NormalizedRect)`、`Rotate(degrees: Int)`、`Flip(horizontal, vertical)`、`Resize(width, height)`。
- `OpLog(maxSize = 32)` 内部是 applied / undone 两栈：`apply(op)` 清空 redo 栈，超出 `maxSize` 丢最早一条；`undo()/redo()` 只移动栈顶，不碰位图。
- **禁止全量位图快照**：撤销 / 重做 = 改日志后从源预览重放。会话内位图只有「源预览（≤2 MP）」与「当前结果（≤2 MP）」两张，均不超过 2 MP 快照上限。
- 裁剪坐标用 `NormalizedRect`（0..1，相对「当前位图坐标系」），因此旋转 / 翻转之后再裁剪不需要任何坐标换算；导出时用 `toPixelRect(width, height)` 落到具体像素并保证至少 1 像素、不出界。
- 位图生命周期：预览位图**不主动 recycle**（Compose 可能仍在绘制上一帧，主动回收会崩），交给 GC；导出路径里 `BitmapOps` 只回收自己创建的中间位图，从不回收调用方传入的位图。

## 4. 大图安全参数

| 项 | 值 |
|---|---|
| 预览像素上限 | `PREVIEW_MAX_PIXELS = 2 * 1024 * 1024`（≈2 MP） |
| 导出像素上限 | `EXPORT_MAX_PIXELS = 48 * 1024 * 1024`（≈48 MP） |
| 每像素字节 | `BYTES_PER_PIXEL = 4`（固定 `ARGB_8888`） |
| 导出内存预算 | `exportBudgetBytes() = max(64 MB, heap * 0.25)` |
| 实际导出像素上限 | `min(48 MP, exportBudgetBytes() / 4)`（低内存设备自动降级） |
| 降采样 | `inSampleSize` 取 2 的幂；单边上限 16384；`MAX_SAMPLE = 64` |
| 尺寸探测 | 先 `inJustDecodeBounds = true` 只读宽高，绝不整图进内存 |
| 位图配置 | 固定 `ARGB_8888`、`inMutable = false`（避免可变位图的额外拷贝） |
| 临时文件 | `context.cacheDir/photo_export`（应用私有目录，不写外部存储根） |
| 取消与进度 | 导出在 `viewModelScope` 的 job 里跑，`cancel()` 取消；用 `generation` token 防止旧任务覆盖新状态；`CancellationException` 原样抛出且清理临时文件 |

## 5. 各能力实现要点

1. 选图：`ActivityResultContracts.PickMultipleVisualMedia()`（不传 maxItems，避免超过系统上限抛异常），`PickVisualMediaRequest(ImageOnly)`；队列 + 上一张 / 下一张切换。
2. 裁剪：vendored `ImageCropper`（Compose 原生、无 native、无 Hilt/Decompose），传 `imageBitmap = 当前预览位图`、`sourceImageUri = null`、`crop = false`；确认时读 `ImageCropperState.normalizedCropRect()`（本次新增的公开方法）转 `NormalizedRect` 追加 `PhotoOp.Crop`。比例：自由（`AspectRatio.Original` + `fixedAspectRatio = false`）/ 1:1 / 16:9 / 3:2。
3. 旋转 / 翻转：`Matrix` 自研（90° / 180° / 270° / 水平 / 垂直），不做 EXIF 方向合并（源图方向由解码器按 EXIF 处理，导出时不写 ORIENTATION）。
4. 调整尺寸：先按 2 的幂折半（`inSampleSize` 语义），再 512px 分块绘制，每块 `yield()` 让出主线程；宽高 clamp 到 1..8192。
5. 格式转换与压缩：`Bitmap.compress`；目标大小用二分求质量（`findQualityForTarget`，区间 5..100，最多 7 步，`CountingOutputStream` 试编码不落盘）；PNG 无质量参数。
6. EXIF：查看（23 条常用展示项）/ 编辑（覆盖写）/ 一键清除（含位置）。清除策略：`StripAll` = 导出文件完全不写 EXIF 段（不依赖 null 删除）；`StripGps` / 标签改写 = `setAttribute(tag, null)` + `saveAttributes()`（要求 `ExifInterface` 由 File 构造，故导出先落临时文件）。永不复制：IFD / OFFSET / THUMBNAIL / MAKERNOTE / STRIP / TILE / 尺寸类 / ORIENTATION 等结构标签。
7. 保存：MediaStore（`IS_PENDING` + `RELATIVE_PATH = Pictures/LinkDeck`）与 SAF（`CreateDocument("image/*")`）。
8. 分享：复用 `app` manifest 已声明的 `androidx.core.content.FileProvider`（authority = `packageName + ".fileprovider"`，`@xml/filepaths` 已含 `cache-path` / `files-path`），**未在 feature/photo 新增 provider**。

## 6. EXIF 依赖选择

- 最终选用 `androidx.exifinterface:exifinterface:1.4.2`（Apache-2.0，Google Maven，AAR 75,550 B，纯 JVM 无 native，无 ABI 增量）。
- 回退原因（任务书第 3 点第 8 条）：首选 `com.github.T8RIN.ImageToolboxLibs:exif:8.4.4` 在首次 CI（run 47997169772）失败于 `:app:checkDebugAarMetadata`：`Dependency 'com.github.T8RIN.ImageToolboxLibs:exif:8.4.4' requires core library desugaring to be enabled`。该 AAR 的 `aar-metadata.properties` 声明 `coreLibraryDesugaringEnabled=true`，而启用 desugaring 必须改 `app/build.gradle.kts`（本片禁区），因此不改禁区文件、按任务书回退到 androidx 版本。
- androidx 1.4.2 的 `aar-metadata.properties`：`minCompileSdk=34`（≤ 本项目 compileSdk 37）、`coreLibraryDesugaringEnabled=false`；传递依赖 `androidx.annotation:annotation:1.8.1`（runtime）、`org.jspecify:jspecify:1.0.0`（compile）。
- API 兼容：`ExifTools` 只用构造器 `(File)` / `(InputStream)`、`getAttribute` / `getAttributeInt` / `setAttribute` / `saveAttributes` / `getLatLong`，androidx 全部具备；上游 fork 独有的 14 个标签（`TAG_IMAGE_TITLE` / `TAG_PHOTOGRAPHER` / `TAG_CAMERA_FIRMWARE` / `TAG_NOISE_REDUCTION` 等）已从 `COPY_TAGS` 移除。vendored `CropAgent.hasNormalExifOrientation` 的 import 同步改为 `androidx.exifinterface.media.ExifInterface`（该文件本项目 sha256 已更新到 `docs/PROVENANCE.md`）。
- 若 lead 决定在 `app/build.gradle.kts` 启用 `coreLibraryDesugaringEnabled = true` + `coreLibraryDesugaring(...)`，可换回 JitPack exif 8.4.4（sha256：AAR `8848ea5b880c3fb91c8a58a92ffaadbf1dbcd00854c5c710bec2958a93f94bf8`、POM `598aede6e7777c4bf8da9e3a6b504a7088cb5e3c6f737bd928ddc4a5c8868820`）；本仓库不再保留该 AAR 备份（已从 `third_party/exif/` 删除）。
## 7. 复制文件与许可

- 37 个 .kt：`lib/cropper` 34 个（→ `feature/photo/src/main/java/com/saki/linkdeck/photo/crop/`）+ `lib/gesture` 3 个（→ `.../photo/gesture/`）。未复制 `feature/crop` 的 10 个 UI 文件、res/、assets/、AndroidManifest、build.gradle.kts；上游 29 个 ttf、3 个 .onnx 及任何模型权重一律未复制。
- 上游：https://github.com/T8RIN/ImageToolbox @ `665b25bf7801cca57291e3be2ff9dcf7d3c6ceaf`，许可 Apache-2.0；LICENSE 全文在 `third_party/licenses/Apache-2.0.txt`（11,357 B，sha256 `c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4`）；上游无 NOTICE 文件。
- 每个文件保留上游 19 行 Apache 文件头，其后追加 `// Modified by saki-LinkDeck, 2026-12-08: …`。逐文件台账（上游路径 / 本项目路径 / 是否修改 / 改动说明 / 上游 sha256 / 本项目 sha256）在 `docs/PROVENANCE.md` 的「M5.5 修图 Tab（feature/photo）复制文件台账」段。
- 4 处定向改造 + 1 处新增：`crop/CropAgent.kt`（去 coil3，改调 `SafeBitmapDecoder.decodeForExport`）、`draw/Overlay.kt`（`compositeOverSafe` → Compose `compositeOver`）、`CropModifier.kt`（手势 import 换包）、`widget/CropFrameDisplayCard.kt`（图标改 material-icons-extended）、`ImageCropperState.kt`（新增 `normalizedCropRect()`）。
- 本项目整体仍为 GPL-3.0；不使用 ImageToolbox 的名称与 Logo。

## 8. scripts/check-provenance.py

按 ADR `7 的 6 项检查实现，本地 `python3 scripts/check-provenance.py` 通过（`check-provenance: OK（登记 134 个 .kt，许可 third_party/licenses/Apache-2.0.txt 已校验）`）。相对 ADR 骨架有 4 处偏差（原因见脚本 docstring）：

1. 许可文件路径用 `third_party/licenses/Apache-2.0.txt`（本片写范围），同时接受 `LICENSES/Apache-2.0.txt`。
2. 登记行按表头「本项目文件」列解析（避免把「上游文件」列误当本项目文件），并同时解析「是否修改」「许可」列。
3. `feature/photo/` 下的登记 .kt 要求严格上游头（前 30 行含 `Licensed under the Apache License, Version 2.0` 与 `Copyright (c)`）；M0 遗留行只要求 Apache 标记 + 署名标记（`Adapted from` / `Mirrored from` / `Copyright (c)`），因为 M0 的 kit 文件头形如 `// Adapted from … — Apache 2.0.`，且已由 `scripts/check-license-headers.sh` 覆盖。
4. 「ImageToolbox 字样」检查跳过 `docs/**`、`third_party/**`、`THIRD_PARTY_NOTICES.md`、`gradle/libs.versions.toml`（依赖坐标可能含上游库名）与脚本自身；.kt 只查第 30 行之后（避开文件头）。

**未接入 CI**（`.github/workflows/**` 是禁区），接入由 lead 处理。

## 9. 已知限制

- 裁剪只用矩形（`RectCropShape`）；上游的圆角 / 切角 / 椭圆 / 多边形 / 图片遮罩轮廓未接入。
- 裁剪不走 `BitmapRegionDecoder` 全分辨率路径（`sourceImageUri = null`），导出时按归一化矩形在 ≤48 MP 的导出位图上裁剪；因此极端大图（>48 MP）的裁剪结果受导出降采样上限约束。
- 旋转 / 翻转不与 EXIF ORIENTATION 合并：导出文件不写 ORIENTATION 标签，画面方向已烘焙进像素。
- EXIF 写入的可靠性取决于 androidx.exifinterface 1.4.2：`saveAttributes` 对 JPEG 可靠，PNG / WebP 未在真机验证；「一键清除」用「不复制」实现，不受此限制。
- 撤销 / 重做每次都从源预览重放全部操作（最多 32 步、每步 ≤2 MP），长日志下有可感知延迟；未做中间检查点。
- 未实现：基础调色与滤镜链（Must 7）、标记层（Must 8）、一键设为 App 背景（Must 12，依赖 M1 背景层）、超分 / 取色 / 背景移除 / 水印 / 拼图 / 二维码 / AVIF / JXL。
- CI 不编译 `test` / `androidTest` 源，`NormalizedRectTest` / `OpLogTest` 未在 CI 执行。
- UI 只用 `:core:ui` kit 调性的基础组件（Text / TextButton / OutlinedTextField / MaterialTheme + 自绘进度条），未做横屏与无障碍专项适配。

## 10. 真机待验证清单

1. 12 / 48 / 108 MP 大图：预览解码耗时、导出峰值内存、导出耗时与降采样提示。
2. Photo Picker 多选（>100 张）与批量上一张 / 下一张切换。
3. 裁剪：单指缩放、框拖动、比例锁定；导出结果与预览框一致（归一化矩形换算）。
4. 连续 32 步操作后的撤销 / 重做重放耗时与内存。
5. EXIF：读取（含 GPS）、改写单个标签、仅清位置、一键清除；导出文件用系统相册 / 其它工具复核无 GPS。
6. 保存到相册（Android 11+ MediaStore `IS_PENDING` 流程）与 SAF 另存为。
7. 分享：FileProvider Uri 授权给第三方 App（微信 / 相册 / 文件管理器）。
8. 目标大小二分求质量在 JPEG / WebP 上的收敛与最终字节数。
9. 导出中途取消：进度条停止、临时文件清理、不留半成品。
10. WebP 导出与质量参数；PNG 导出忽略质量。
11. 低内存设备上 `exportBudgetBytes()` 降级是否触发。

## 11. 与后续切片的接口

- Slice 2（调色 / 滤镜 / 标记层）只需新增 `PhotoOp` 子类并在 `BitmapOps` 补算子；日志、重放、导出、撤销重做不需要改。
- Must 12（设为 App 背景）需要一个「把导出结果交给 M1 背景层」的出口，建议复用 `ExportResult.file` + `MediaSaver`。

## 12. Slice 2：调色 / 滤镜链与标记层（2026-12-08）

### 12.1 操作类型与重放
- 新增 PhotoOp.Tone(id, spec, enabled)、PhotoOp.EditTone(id, spec?, enabled?)、PhotoOp.RemoveStep(id)、PhotoOp.MoveStep(id, delta)、PhotoOp.Markup(id, layer)。编辑类操作不参与渲染，由 Pipeline 折叠成有效的 Tone / Markup 序列。
- Pipeline.steps 把几何 + 调色放进 base、标记层单独收集后拼到末尾（标记永远画在调色之后，调色不会改变标记颜色）；renderable 再滤掉被禁用的调色步。
- 连续拖动同一个调色步时 PhotoViewModel.updateTone 用 OpLog.replaceLast 合并历史，避免撤销栈被滑杆刷爆；仍走 applied / undone 双栈重放，不做全量位图快照。

### 12.2 调色与滤镜（Must 7）
- ToneSpec.Adjust 7 项：亮度 / 对比度 / 饱和度 / 色相 / 曝光 / 色温 / 色调，全部自写 4x5 ColorMatrix（ColorMatrixMath）。
- FilterPreset 18 个预设：16 个矩阵（黑白 / 复古 / 冷调 / 暖调 / 鲜艳 / 柔和 / 胶片 / 反差 / 褪色 / 负片 / 怀旧 / 日落 / 森林 / 夜拍 / 泛黄 / 青橙）+ 2 个 3D LUT（交叉冲印 / 双色调，Lut3D + LutFilters，纯 Kotlin 生成，无任何外部 LUT 资产）；每个预设带 intensity。
- ToneProgram.compile 把相邻矩阵步合并成一次遍历，LUT 步按 intensity 混入；ToneRenderer 逐行 getPixels / setPixels（ROWS_PER_CHUNK = 32），可取消、带进度。
- 预览走 PreviewEngine（分块重放，最多 2 个检查点位图，且只在可用堆 >= 2 倍位图字节时存检查点）；导出走 ExportPipeline 全分辨率重放，受 MemoryBudget 约束。
- 批量：PhotoViewModel.applyToAll 把当前日志（含调色链与标记层）套到队列里全部选中图片并逐张导出，进度前缀「第 i/n 张 」。

### 12.3 标记层（Must 8）
- MarkupLayer 几何用归一化坐标（MarkupGeometry），预览用 MarkupOverlay 叠加，导出由 MarkupRenderer 按全分辨率重绘；线宽 = stroke * min(w, h)，马赛克块 = 短边 * strength / 8。
- 工具：涂鸦（粗细 / 颜色 / 不透明度）、文字（Typeface.create(family, bold)，只用系统字体）、形状（直线 / 矩形 / 圆 / 箭头，可填充）、马赛克（像素化 / 模糊，强度可调）。
- 标记层恒排在渲染链最后，因此几何操作不会作用于已画的标记；PhotoViewModel.applyOp 在已有标记层时拒绝新的裁剪 / 旋转 / 翻转 / 调整尺寸并给出提示（见 Q26）。

### 12.4 接线
- ui/PhotoEditor.kt：新增「调色滤镜」「标记」两个 chip 与对应面板；预览区改为 BoxWithConstraints 计算图片实际显示尺寸，标记面板打开时在其上叠加手势层（detectDragGestures / detectTapGestures）与 MarkupOverlay。
- 未新增任何依赖、字体、图片或模型资产。
## 13. Slice 3：Must 12 设为 App 背景 + B04 取色器 + 单元测试（2026-12-08，m5-photo3 分支）

### 13.1 Must 12「一键设为 App 背景」
- 入口：PhotoEditor 底部「设为 App 背景」chip（无结果或忙碌时禁用）→ ui/BackgroundDialog.kt 的参数确认框（模糊半径 0–40dp、压暗 0–100%、亮度 ±50%、饱和度 ±50%，默认值与「我的 → 个性化」PersonalizeScreen.kt 的四个滑杆一致，带 140dp 实时预览）。
- 数据层 background/AppBackground.kt：OpLog 全分辨率重放导出（ExportPipeline，format = JPEG、quality = 92、targetBytes = null、exifPolicy = StripAll、exifOverrides = 空）→ cacheDir 临时文件 → FileProvider content Uri → ThemeModule.imageStore.importFromUri(uri) → ThemeModule.repository.update { copy(background = BackgroundSpec.Image(source = imported, …)) } → finally 删除临时文件。全程在 Dispatchers.IO；写主题失败时只回收自己刚导入的那一份，绝不删除旧背景文件。
- ExportRequest 新增可选参数 maxLongEdgePx（默认 null，既有行为不变）：applyAll 之后、编码之前按最长边等比 BitmapOps.resize 封顶到 4096 px。空 OpLog 也走同一条导出路径（不复用源 Uri），保证 EXIF 方向、分辨率封顶与 JPEG 质量口径统一。
- 一次性撤销：PhotoViewModel 在内存里记下上一份 BackgroundSpec，成功后 canRestoreBackground = true，「恢复之前的背景」把 repository.update 回去；进程重启后不可撤销（见 Q93）。
- 成功提示「已设为 App 背景，可在「我的 → 个性化」里继续调整」；解码、编码、导入、写入任一失败都由 launchBusy 捕获并显示「失败：…」，主题保持不变。
- 依赖：feature/photo/build.gradle.kts 只新增 :core:data 与 :core:theme 两条模块依赖（与 feature/me 相同），无第三方依赖。

### 13.2 B04 取色器
- picker/ColorPickerMath.kt（纯 Kotlin）：ARGB 互转、HEX / RGB / HSV 文本、3×3 均值（越界裁剪到边缘）、最近 8 条历史（去重置顶）。
- 取色手势在预览 Box 上单个 pointerInput 内手写（awaitEachGesture + withTimeoutOrNull(longPressTimeoutMillis)）：未超过 touchSlop 且超时 → 长按取 3×3 均值；移动 → 拖动连续取色；抬手未超时 → 点按取色。预览无缩放平移，触点 / Box 尺寸即归一化坐标（Box 宽高比 = 位图宽高比）。
- ui/ColorPickerPanel.kt 显示色块与 HEX / RGB / HSV 三行（各带「复制」→ 剪贴板并提示「已复制 …」）、最近 8 个历史色块（点击回填）、「用此颜色设为 App 背景纯色」→ AppBackground.applySolid → repository.update { copy(background = BackgroundSpec.Solid(color)) }，同样带一次性撤销。
- 取色是非破坏性操作：不写 OpLog，不影响撤销 / 重做栈，也不参与导出。

### 13.3 单元测试（交付 C）
- 把标记层的像素换算抽成 MarkupGeometry.strokePx / textSizePx 两个纯函数，MarkupRenderer 改为委托（公式不变，渲染行为不变），使线宽与字号换算可在无 Android SDK 的环境测试。
- 新增 7 个 JUnit4 测试类（src/test/java/com/saki/linkdeck/feature/photo/）：ops/ColorMatrixMathTest、ops/Lut3DTest、ops/LutFiltersTest、ops/ToneProgramTest、session/PipelineTest、session/MarkupGeometryTest、picker/ColorPickerMathTest。不 import android.*，不新增依赖。
- 本机 kotlinc + JUnitCore：连同既有 OpLogTest / NormalizedRectTest 共 93 例全部通过（OK (93 tests)）。CI 侧由 lead 在 build.yml 的 testDebugUnitTest 观察步骤验证（见 Q94）。
- 已知取舍：Q64 选 A（已有标记层时拒绝几何操作，1.1 再评估 B）；Q65 选 A（补纯 Kotlin 单元测试）。

### 13.4 未做 / 推迟
- 未按 EXIF 方向旋转（与编辑器预览保持一致，见 Q89）；旧背景文件不清理（见 Q90）；背景导出格式与参数固定（见 Q91）；取色基于预览位图（见 Q92）；撤销只存内存（见 Q93）。
- 未新增任何第三方依赖、字体、图片或模型资产。
