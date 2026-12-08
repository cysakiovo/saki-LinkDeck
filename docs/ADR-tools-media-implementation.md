# ADR：M5 媒体工具（视频 / 音频 A01–A11）实施记录（Slice 1）

- 状态：Slice 1 已实现（core + ui + 单测源码 + 依赖登记），编译与真机验证待 CI 与真机
- 日期：2026-12-08
- 分支：m5-media（基线 origin/m5-base @ fb20167）
- 决策来源：docs/tools-inventory.md 第 8 节迁移矩阵（A01–A11 全部「保留（工具）」）；本文件只记录「怎么实现」，不改决策
- 旧项目参考：/root/app开发/saki-videocut（仅参考处理逻辑，未复制 UI，也未复制任何第三方代码）

## 1. 目标与范围

- 模块：feature/tools/media（namespace com.saki.linkdeck.feature.tools.media），全部代码自研。
- 交付 11 个工具：media.trim、media.crop、media.color、media.speed、media.watermark、media.concat、media.export、media.frame、media.audio、media.remux、media.integrity。
- 只用 AndroidX Media3（Apache-2.0）做处理，不引入 FFmpeg、不内置任何编解码器或字体文件。
- 修掉 docs/tools-inventory.md 已知问题：#4（导出路径重复判定）、#7（完整性校验容器覆盖）、#9（水印字号固定 100px）。

## 2. 包划分

| 包 | 职责 | 关键类型 |
|---|---|---|
| core | 业务与算法，不依赖 Compose | EditSpec、TimeRangeMath、GeometryMath、ColorMatrix、WatermarkLayout、ExportPathDecider、ContainerSniffer、MediaProbe、MediaToolError、EffectFactory、OutputPublisher、MediaToolEngine、FrameGrabber |
| ui | 页面与通用控件 | MediaToolUi、EditToolPage、ConcatToolPage、FrameToolPage、IntegrityToolPage、ToolPages |
| （模块根） | 工具注册 | MediaToolProvider |

- core 不 import 任何 androidx.compose 符号，可在纯 JVM 单测里直接覆盖算法部分。
- 注册：feature/tools/media/src/main/resources/META-INF/services/com.saki.linkdeck.feature.tools.registry.ToolProvider，内容为 com.saki.linkdeck.feature.tools.media.MediaToolProvider（公开无参构造），由 ToolRegistry 的 ServiceLoader 自动发现。

## 3. 依赖与版本

- Media3 固定 1.11.1：查询 Google Maven 元数据，1.11.1 为最新稳定版，1.12.0-rc01 为 RC，不采用。
- 显式依赖（gradle/libs.versions.toml 追加 media3- 前缀键）：media3-common、media3-effect、media3-transformer、media3-inspector、media3-inspector-frame。exoplayer / muxer / extractor / datasource / container 由上述 artifact 传递引入，模块未直接 import，故不显式声明。
- 另加：androidx.activity.compose（Photo Picker / SAF 契约，core:common 以 implementation 暴露，模块必须自己声明）、androidx.compose.material.icons.extended（图标；app 已声明同一依赖，不新增 APK 体积）。
- Media3 大量 API 带 UnstableApi：模块编译参数加 -opt-in=androidx.media3.common.util.UnstableApi，并在触及 Media3 的声明上加 androidx.annotation.OptIn。
- 许可：Media3 为 Apache-2.0，已登记 THIRD_PARTY_NOTICES.md。

## 4. 统一引擎 MediaToolEngine

- 封装 Transformer，提供 suspend export(request, onProgress)。
- 进度：主线程 Handler + 200ms 轮询 Transformer.getProgress(ProgressHolder)，映射到 0..100。
- 取消：engine.cancel() 置标志并调 Transformer.cancel()；onError 时若已请求取消则归类为 Cancelled，不报错误。
- 错误分类 MediaToolError：UnsupportedCodec（解码 / 编码格式不支持、编码器初始化失败）、InputCorrupted（文件不存在、读越界、解码失败）、DiskFull（导出前 StatFs 预检 + IO 写入异常）、Cancelled、Unknown；按 ExportException.errorCode 常量映射。
- 导出前磁盘预检：剩余空间至少 8MB + 源文件大小（估算下限 4MB）。
- 临时文件只落 context.cacheDir/media-tools，导出结束（成功或失败）立即删除；再由 OutputPublisher 发布到目标位置。
- 导出后回报实际路径：用 ExportResult.videoConversionProcess / audioConversionProcess 与 optimizationResult 还原 Transformer 真正走的路径，并在 UI 与计划判定对比。

## 5. 导出路径的唯一判定（消除旧项目重复判定）

- 旧项目有两处判定：EditSpec.isPassthrough 与 AppViewModel.isDefault()。本项目只保留一处：core 的 ExportPathDecider.decide(items, outputMimeType) -> ExportDecision(path, reasons, trimLossless)。
- 引擎与 UI 都只读这个结论：UI 实时展示计划路径与原因；引擎按结论配置 Transformer，不再各自判断。
- REENCODE 触发条件（任一即重编码）：输出容器不支持；有画面效果（裁切 / 旋转 / 翻转 / 目标高度 / 水印 / 调色）；变速；音量、静音或去音轨；exactTrim 且非全长；源信息未知（保守）；编码不在 MP4 兼容白名单；多段之间编码、分辨率、采样率或声道不一致。
- REMUX 路径：不加任何 effect、不设输出 mime；单段且带时间范围时同时开启 experimentalSetMp4EditListTrimEnabled 与 experimentalSetTrimOptimizationEnabled，争取无损裁剪（是否生效以 ExportResult.optimizationResult 为准）。
- REENCODE 路径：显式 setVideoMimeType(H264) / setAudioMimeType(AAC) 并挂 Effects。
- 多段拼接：把结论写进 Composition.Builder.setTransmuxVideo / setTransmuxAudio（单段时这两个开关被 Transformer 忽略，由其自行决定）。

## 6. 共享参数模型 EditSpec

- EditSpec(timeRange, crop, rotationQuarterTurns, flipHorizontal, flipVertical, targetHeight, speed, volume, mute, watermark, color, removeVideo, removeAudio, exactTrim) 放在 core，11 个工具共用。
- 纯算法辅助：TimeRangeMath（规范化，最短 100ms）、GeometryMath（裁切 NDC、旋转、目标高度、偶数对齐）、ColorMatrix（列主序 4x4，色相 × 饱和度 × 对比度 × 亮度）、WatermarkLayout（字号按输出高度自适应）。

## 7. 各工具实现要点

| ID | 工具 | 实现 |
|---|---|---|
| A01 | media.trim | MediaItem.ClippingConfiguration 起止时间；非精确裁剪走 REMUX + edit list 无损；exactTrim 强制重编码到帧精确 |
| A02 | media.crop | Crop(NDC) + ScaleAndRotateTransformation（旋转 / 翻转）+ Presentation.createForHeight（目标高度） |
| A03 | media.color | 自研 GlMatrixTransformation，输出 4x4 矩阵（亮度 / 对比度 / 饱和度 / 色相） |
| A04 | media.speed | EditedMediaItem.setSpeed(SpeedParameters(provider, shouldMaintainPitch=true))；音量用 GainProcessor + DefaultGainProvider；静音用 removeAudio |
| A05 | media.watermark | TextOverlay.createStaticTextOverlay（系统字体，无内置字体文件）+ OverlayEffect；字号 = sizeFraction × 输出高度 / 100，并按文字宽度夹紧（修已知问题 #9） |
| A06 | media.concat | EditedMediaItemSequence + Composition，最多 8 段，支持排序 / 移除；多段一致性由 ExportPathDecider 判定 |
| A07 | media.export | 无额外参数，按第 5 节唯一判定走 remux 或重编码 |
| A08 | media.frame | media3-inspector-frame 的 FrameExtractor.getFrame(positionMs) 取 Bitmap，JPEG 95 存 Pictures/LinkDeck |
| A09 | media.audio | removeVideo=true 输出 audio/mp4（.m4a）；Media3 无 MP3 编码器，UI 明示只出 AAC/m4a |
| A10 | media.remux | 无 effect 的 Transformer 转封装；Media3 默认 muxer 只写 MP4，UI 明示输出容器固定 MP4 |
| A11 | media.integrity | MediaExtractorCompat 逐轨读 MediaFormat（编码 / 分辨率 / 帧率 / 采样率 / 声道 / 时长 / 码率），容器类型用纯 Kotlin 魔数解析；Media3 不支持的容器（AVI / ASF / RealMedia）UI 明示（修已知问题 #7） |

## 8. 输入与输出

- 输入：Photo Picker（PickVisualMedia，VideoOnly）或 SAF（OpenDocument）。
- 输出：MediaStore（Movies/LinkDeck、Pictures/LinkDeck、Music/LinkDeck，写入期间 IS_PENDING=1，完成后置 0）或 SAF（CreateDocument）。
- 不申请任何存储权限；不写外部存储公共目录的裸路径。

## 9. UI

- 每页独立：MediaToolScaffold（ExpressiveScaffold + LargeFlexibleTopAppBar + TopBarBackButton + expressiveTopAppBarColors）。
- 容器：TonalCard + Modifier.innerShadow（core:ui 液态玻璃），颜色全部取 MaterialTheme，不写死。
- 宽屏：AdaptiveToolBody 用 BoxWithConstraints，宽度 ≥ 840.dp 时左控件右状态双栏，窄屏单栏。
- 状态：空态（EmptyHint）、进度态（ProgressPanel，带取消）、错误态（ErrorPanel）、结果态（ResultPanel）齐全。

## 10. 测试

- src/test 单测覆盖：时间范围规范化、宽高比与目标高度计算、导出路径判定、完整性校验解析、容器魔数解析。
- CI 当前只跑 :app:assembleDebug，不编译 test 源码。为弥补这一点，Slice 1 在本机用独立 kotlinc 2.4.20（**未执行 ./gradlew**）对着 Media3 1.11.1 + Compose 1.12.1 / material3 1.5.0-alpha28 + android.jar（API 37）的类路径做了完整类型检查：main 20 个 .kt 与 test 5 个 .kt 均 0 error；仓库自有符号（ToolEntry / ToolProvider、TonalCard、ExpressiveScaffold、expressiveTopAppBarColors、TopBarBackButton、InnerShadow / innerShadow）在类型检查时用签名一致的 stub 顶替，真正的编译验证仍以 CI 为准。
- 单测用 JUnitCore 在本机实际跑通 48 个用例，全部通过：TimeRangeMath 8、GeometryMath 10、ExportPathDecider 13、IntegrityAnalyzer 10、ContainerSniffer 7。首轮跑出的 1 处失败（`sniff("ID3")` 只给 3 字节，被 `size < 4 → UNKNOWN` 的前置判断拦下）已改为给完整的 10 字节 ID3v2 头，并补一条 3 字节应判 UNKNOWN 的用例。

## 11. 已知限制

- A09 无 MP3 输出；A10 输出容器固定 MP4；A11 不覆盖 AVI / ASF / RealMedia。
- 无损裁剪依赖 Transformer 的实验性开关（edit list trim / trim optimization），只在单段 MP4 上可能生效；播放器不认 edit list 时会从裁剪起点前的关键帧开始播。
- 多段拼接要求各段同编码、同分辨率、同采样参数，否则按判定走重编码。
- 截帧与校验使用 UnstableApi（media3-inspector-frame / media3-inspector）。

## 12. 真机待验证清单

- A01：非精确裁剪是否真的无损（看结果页的实际路径与 optimizationResult）。
- A02：旋转 90° + 目标高度后的偶数对齐与画面方向。
- A03：亮度 / 对比度 / 饱和度 / 色相叠加后的颜色是否与预期一致。
- A04：变速后音高是否保持、响度是否符合音量设定、静音轨是否彻底。
- A05：水印字号在不同分辨率下是否自适应、文字是否清晰可读。
- A06：多段拼接的顺序与首尾衔接，跨编码时是否自动重编码。
- A08：长视频中间时间点截帧是否成功（seek 精度与 HDR 视频）。
- A09：AAC/m4a 是否能被系统播放器识别。
- A11：各容器的识别结果与不支持容器的提示文案。
- 取消：导出中途取消是否清理 cacheDir 临时文件。
- 磁盘满：剩余空间不足时的错误提示。
