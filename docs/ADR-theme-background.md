# ADR-004：M1 主题与背景（液态玻璃 + 自定义背景 + 主题）实施方案（v1.0.0）

- **状态**：草案（待拍板项见 §8）｜**日期**：2026-12-08｜**范围**：M1 背景层（纯色/渐变/图片）、玻璃四档（高/中/低/关）、主题（配色/明暗/字体/形状）、个性化页；不改 M0 拆分结论，只提接口要求。
- **相关文档**：项目计划书 §4/§6/§7/§9、[PROVENANCE.md](PROVENANCE.md)、[tools-inventory.md](tools-inventory.md)、[OPEN_QUESTIONS.md](OPEN_QUESTIONS.md)。
- **许可证红线**：只写我们自己的设计。liquid 5 文件（Apache-2.0，源自 Kyant0/AndroidLiquidGlass）搬模块须保留三行文件头并同步 PROVENANCE.md；ImageToolbox 只参考设计思路不复制代码；PureLive 只参考设计。

## 0. 结论摘要
1. **背景分析与图片缓存是新建，不是「下沉」**：全仓 grep 无 `BackgroundAnalyzer` / `BgPalette` / `ImageCache`，仅 docs/tools-inventory.md 第 20、36、92–109 行提到（属旧项目 saki-videocut）。M1 在 `:core:theme` 从零写 `BgPalette` / `BackgroundAnalyzer` / 图片加载封装。
2. **持久化迁到 DataStore**：现状 `SettingsRepository` 是 15 个同步 `var` + `SharedPreferences("settings")`，无 Flow。M1 在 `:core:data` 新增 `DataStoreThemeRepository`，键带 `schema_version`，并从旧 `settings` 一次性迁移。
3. **背景层只能挂在 `MainActivity.kt` 第 254/258 行那两个 `layerBackdrop` 作用域内部**（`pagerContent` 的 Box 内、`HorizontalPager` 之下），画在别处玻璃采样不到。
4. **四档只改 `effects` / `onDrawSurface` / `highlight`，不动 liquid 四文件**：`FloatingBottomBar.kt:326-333` 现写死 `vibrancy(); blur(4.dp, 4.dp); lens(24.dp, 24.dp)`，改成读 `LocalGlassParams`；关档退化为第 344 行现成的 `Modifier.background(containerColor, pillShape)`。
5. **需新增依赖**：Coil（Apache-2.0，登记 THIRD_PARTY_NOTICES.md）、`androidx.datastore:datastore-preferences`、`androidx.palette:palette-ktx`；materialKolor 5.0.1 已有。字体是全新能力（无 `res/font`、`ui/theme` 无 `FontFamily`/`Typography`），M1 只做系统字体 + 字号档位。
6. **性能先量后改**：四档预算在 §5 只给占位，等 M0 基线（`docs/perf/`）出来再填。

## 1. 现状盘点
### 1.1 相关文件清单（路径相对 `app/src/main/java/com/saki/linkdeck/`；行数为 2026-12-08 `wc -l` 实测）

| 文件 | 行数 | 作用 | M1 处置 |
|---|---:|---|---|
| `ui/component/liquid/{Vibrancy,CombinedBackdrop,Lens,InnerShadow}.kt` | 16 / 40 / 217 / 161 | `vibrancy()`（saturation 1.5）；`CombinedBackdrop` + `rememberCombinedBackdrop`；`lens(refractionHeight, refractionAmount, depthEffect, chromaticAberration)`（无 RuntimeShader 或参数 ≤0 时直接 return）；`InnerShadow` + `Modifier.innerShadow(shape) { }` | 原样搬 `:core:ui`，保留三行文件头 |
| `ui/component/FloatingBottomBar.kt` | 457 | 底栏玻璃 `drawBackdrop(backdrop, shape, effects, highlight, layerBlock, onDrawSurface)`；326–333 行写死 vibrancy+blur(4dp)+lens(24dp,24dp)；344 行为无玻璃降级 | 改：effects 读 `LocalGlassParams` |
| `ui/util/BlurExt.kt` | 50 | `rememberBlurBackdrop(enableBlur): LayerBackdrop?`（`isRenderEffectSupported()` 为假返回 null）；`BlurredBar` 用 `textureBlur(blurRadius = 25f, surface.copy(0.87f))` | 改：参数由 `GlassParams` 给，入参 Boolean 改 `GlassLevel` |
| `ui/MainActivity.kt` | 404 | 133–139 行 CompositionLocalProvider；140 行 `TemplateTheme`；230/232 行 `rememberBlurBackdrop` / `rememberLayerBackdrop`；254/258 行两处 `layerBackdrop`；295–350 行 Rail 与底栏分支 | 改：插入 `BackgroundHost`，Local 由 `ThemeState` 提供 |
| `ui/theme/{Theme,MiuixTheme,MaterialTheme,Colors}.kt` | 131 / 75 / 68 / 23 | `enum ColorMode`（7 值）、`AppSettings(colorMode, keyColor, paletteStyle, colorSpec)`、`ThemeController.getAppSettings(context)`（直读 SharedPreferences）、`TemplateTheme`；miuix 与 materialKolor 两套取色；`keyColorOptions` 15 个种子色 | 重写/改：ColorMode 拆成 `DarkMode` + `ColorSource`，ThemeController 删除，种子色来源改 ColorSource，keyColorOptions 搬 `:core:theme` 改名 `BuiltInSeeds` |
| `ui/component/miuix/effect/*` | 668（6 文件） | `BgEffectConfig` 4 组固定预设 + Painter + Modifier + Background，仅 `AboutMiuix.kt:259` 使用 | 不动（关于页特效，与全局背景无关） |
| `ui/util/{Colors,DeferredContent}.kt` | 112 / 36 | 颜色工具函数；`rememberContentReady()` 控制 `beyondViewportPageCount` | 前者逐个判断是否搬 `:core:theme`，后者不动 |
| `ui/screen/colorpalette/*` | 1420（4 文件） | 现有主题页：明暗、Monet、种子色、PaletteStyle、ColorSpec、模糊与底栏开关、pageScale | 改：并入个性化页（§6） |
| `ui/screen/settings/*` | 443（4 文件） | 设置页，`SettingsScreenActions(onOpenTheme, …)` | 改：主题入口移到「我的」页 |
| `ui/screen/me/MeScreen.kt` | 334 | 「我的」页 | 改：加「个性化」入口 |
| `data/repository/SettingsRepository{,Impl}.kt` | 20 / 76 | 15 个同步 `var`（含 `enableBlur`、`keyColor`、`colorMode`、`themeMode`）；`SharedPreferences("settings")` 键 `color_mode` / `key_color` / `color_style` / `color_spec` / `enable_blur` 等 | 重写：主题项迁到 `ThemeRepository` + DataStore 实现 |
| `ui/viewmodel/MainActivityViewModel.kt` | 98 | 直接监听同一份 SharedPreferences（11 键），组装 `MainActivityUiState` | 改：主题部分收 `ThemeRepository.state` |
| `ui/component/bottombar/*` | 497（6 文件） | 底栏/Rail 的 Material 与 Miuix 两套实现 | 改：玻璃参数读 `LocalGlassParams` |

### 1.2 必须纠正的三个前提
1. **没有 `ui.BackgroundAnalyzer` / `ui.BgPalette` / `ui.ImageCache`**：任务描述的「AppViewModel.kt:76-79 反向依赖 UI」在本仓库不成立，四个符号全仓 grep 零命中。M1 是新建，不是下沉。
2. **kit 没有图片背景能力**：无 Coil/Glide、无 `res/font`，颜色只有 BgEffect 4 组固定预设且只用于关于页——计划书 §6 的判断成立。
3. **底栏是 5 页**（`MainPagerConfig.PAGE_COUNT = 5`），计划书要 6 个 Tab；属 M0 范围，M1 入口按 6 Tab 预留。

### 1.3 依赖缺口

| 依赖 | 现状 | M1 需要 | 许可证 |
|---|---|---|---|
| `androidx.datastore:datastore-preferences` | 无 | 必须 | Apache-2.0 |
| `io.coil-kt:coil-compose`（3.x） | 无 | 必须（图片背景） | Apache-2.0 |
| `androidx.palette:palette-ktx` | 无 | 建议（取色）；可退化为自写 32×32 k-means | Apache-2.0 |
| `com.materialkolor:material-kolor` 5.0.1 | 已有 | 复用（种子色 → scheme） | Apache-2.0 |
| 系统 Photo Picker（`PickVisualMedia`） | 系统能力 | 必须 | — |

## 2. `:core:theme` 的模块边界与对外 API
### 2.1 边界
- **包名** `com.saki.linkdeck.core.theme`；**允许依赖** compose runtime/ui/foundation/material3、kotlinx-coroutines、coil-compose、androidx.palette、materialKolor；**禁止** `:core:ui`、`:core:data`、任何 `:feature:*`、miuix、Activity/Context。
- **依赖方向**：`:core:data` → `:core:theme`（实现仓库接口）；`:core:ui` → `:core:theme`（读 `GlassParams`）；`:feature:me` → `:core:theme`（个性化页）；core:theme 不反向依赖。
- **liquid 四文件归 `:core:ui`**（backdrop 渲染实现，不是主题数据），搬动保留文件头并更新 PROVENANCE.md 第 76 行起的映射表。

### 2.2 主题状态模型

```kotlin
package com.saki.linkdeck.core.theme

@Immutable
data class ThemeState(
    val schemaVersion: Int = 1,
    val background: BackgroundSpec = BackgroundSpec.Solid(BackgroundSpec.DEFAULT_SOLID),
    val glass: GlassSetting = GlassSetting(), val color: ColorSource = ColorSource.SystemMonet,
    val darkMode: DarkMode = DarkMode.FOLLOW_SYSTEM, val font: FontSpec = FontSpec.System,
    val fontScale: FontScaleStep = FontScaleStep.DEFAULT, val shape: ShapeSpec = ShapeSpec(),
)
@Immutable
sealed interface BackgroundSpec {
    @Immutable data class Solid(val color: Color) : BackgroundSpec
    @Immutable data class Gradient(val colors: List<Color>, val angleDeg: Float = 135f) : BackgroundSpec
    @Immutable data class Image(val source: ImageSource, val blurRadius: Dp = 0.dp, val dim: Float = 0f,
        val brightness: Float = 0f, val saturation: Float = 0f, val scale: Float = 1f, val focusX: Float = 0.5f, val focusY: Float = 0.5f) : BackgroundSpec
    companion object { const val SCHEMA_VERSION = 1; val DEFAULT_SOLID = Color(0xFF101418); val PRESETS: List<Gradient> = listOf(/* 6 组内置渐变 */) }
}
@Immutable
sealed interface ImageSource {
    @Immutable data class LocalFile(val relativePath: String) : ImageSource   // filesDir/theme/bg/<name>
    @Immutable data class SafUri(val uri: String) : ImageSource                // 已 takePersistableUriPermission
    @Immutable data class BuiltIn(val assetName: String) : ImageSource         // assets/wallpapers/<name>
}
enum class GlassLevel { HIGH, MEDIUM, LOW, OFF }
enum class GlassMode { AUTO, MANUAL }
@Immutable data class GlassSetting(val mode: GlassMode = GlassMode.AUTO, val manualLevel: GlassLevel = GlassLevel.MEDIUM)
@Immutable
data class GlassParams(   // GlassLevelResolver 解析后的最终参数
    val level: GlassLevel, val blurSigma: Dp, val refractionHeight: Dp, val refractionAmount: Dp,
    val chromaticAberration: Float, val depthEffect: Boolean, val vibrancy: Boolean,
    val innerShadowRadius: Dp, val surfaceTintAlpha: Float, val borderAlpha: Float,
    val downscaleFactor: Float, val blurSampleCount: Int,
)
@Immutable
sealed interface ColorSource {
    @Immutable data object SystemMonet : ColorSource
    @Immutable data object FromBackground : ColorSource
    @Immutable data class Custom(val seed: Color) : ColorSource
    @Immutable data class BuiltIn(val schemeId: String) : ColorSource
}
enum class DarkMode { FOLLOW_SYSTEM, LIGHT, DARK, AMOLED }
@Immutable
sealed interface FontSpec {
    @Immutable data object System : FontSpec
    @Immutable data class BuiltIn(val id: String) : FontSpec
    @Immutable data class Imported(val relativePath: String, val displayName: String) : FontSpec
}
enum class FontScaleStep(val scale: Float) { SMALL(0.9f), DEFAULT(1.0f), LARGE(1.15f), XLARGE(1.3f) }
@Immutable data class ShapeSpec(val cornerScale: Float = 1f, val borderEnabled: Boolean = true, val shadowEnabled: Boolean = true)
```

### 2.3 仓库、图片存储、分析与分档接口（:core:theme 定义；前两个由 :core:data 实现，后三个由 :core:theme 实现）

```kotlin
interface ThemeRepository { val state: Flow<ThemeState>; suspend fun update(transform: ThemeState.() -> ThemeState); suspend fun resetToDefault() }
interface BackgroundImageStore { suspend fun importFromUri(uri: Uri): ImageSource.LocalFile; suspend fun delete(source: ImageSource); fun resolve(source: ImageSource): Uri? }
interface BackgroundAnalyzer { suspend fun analyze(source: ImageSource): BgPalette }
@Immutable data class BgPalette(val dominant: Color, val seed: Color, val luminance: Float, val isDark: Boolean)
interface GlassLevelResolver { fun resolve(setting: GlassSetting, capability: DeviceCapability): GlassParams }
@Immutable data class DeviceCapability(val runtimeShaderSupported: Boolean, val renderEffectSupported: Boolean, val totalMemoryMb: Int, val gpuTier: GpuTier, val firstFrameMs: Int)
enum class GpuTier { HIGH, MID, LOW }
```

### 2.4 DataStore 持久化键名（`filesDir/datastore/theme.preferences_pb`；`schema_version` 低于当前版本时跑迁移）

| 键 | 类型 | 默认 |
|---|---|---|
| `schema_version` | Int | 1 |
| `bg_type` / `bg_solid_color` / `bg_gradient_colors` / `bg_gradient_angle` | String / Int / String / Float | solid / 0xFF101418 / 0xFF1B2A49,0xFF3A6073 / 135 |
| `bg_image_kind` / `bg_image_value` | String | none（local / saf / builtin）/ 空 |
| `bg_blur_radius` / `bg_dim` / `bg_brightness` / `bg_saturation` | Float | 0 / 0 / 0 / 0 |
| `bg_scale` / `bg_focus_x` / `bg_focus_y` | Float | 1 / 0.5 / 0.5 |
| `glass_mode` / `glass_level` | String | auto / medium |
| `color_source` / `color_seed` / `color_scheme_id` | String / Int / String | system_monet（from_background / custom / builtin）/ 0xFF6750A4 / tonal_spot |
| `dark_mode` | String | follow_system（light / dark / amoled） |
| `font_kind` / `font_value` / `font_scale_step` | String | system / 空 / default（small / large / xlarge） |
| `shape_corner_scale` / `shape_border` / `shape_shadow` | Float / Boolean / Boolean | 1 / true / true |
| `device_capability` | String | 空（JSON，7 天刷新） |

**旧数据迁移（v0 → v1）**：读一次 `SharedPreferences("settings")`，映射 `color_mode` → `dark_mode` + `color_source`（`MONET_*` → `system_monet`，其余 → `builtin`）、`key_color` → `color_seed`、`color_style` → `color_scheme_id`、`enable_blur == false` → `glass_level = off`；成功后写 `schema_version = 1`，之后不再读旧键（旧键保留不删，避免与 M0 未迁完代码冲突）。

### 2.5 CompositionLocal 注入

```kotlin
val LocalThemeState = staticCompositionLocalOf { ThemeState() }
val LocalBackgroundSpec = staticCompositionLocalOf<BackgroundSpec> { BackgroundSpec.Solid(BackgroundSpec.DEFAULT_SOLID) }
val LocalGlassParams = staticCompositionLocalOf { GlassParams.OFF }
val LocalBgPalette = staticCompositionLocalOf { BgPalette.Unspecified }
val LocalDeviceCapability = staticCompositionLocalOf { DeviceCapability.UNKNOWN }
@Composable
fun LinkDeckThemeProvider(state: ThemeState, palette: BgPalette, capability: DeviceCapability, content: @Composable () -> Unit) {
    val params = remember(state.glass, capability) { GlassLevelResolver.resolve(state.glass, capability) }
    CompositionLocalProvider(LocalThemeState provides state, LocalBackgroundSpec provides state.background,
        LocalGlassParams provides params, LocalBgPalette provides palette, LocalDeviceCapability provides capability, content = content)
}
```

拆成多个 Local 的原因：换背景只让读 `LocalBackgroundSpec` 的 `BackgroundHost` 与读 `LocalBgPalette` 的玻璃着色失效，不会让整棵内容树重组；`LocalGlassParams` 用 `staticCompositionLocalOf`（值变化罕见，变化时全量失效可接受）。

## 3. 背景层实现
### 3.1 挂载位置（`ui/MainActivity.kt`）
```text
Box(Modifier.layerBackdrop(blurBackdrop))               // 第 254 行
 ├─ BackgroundHost(...)                                  // ← M1 插在这里
 └─ HorizontalPager(Modifier.layerBackdrop(backdrop))    // 第 258 行
      └─ 各 Tab 内容（容器透明）
```
`blurBackdrop`（第 230 行）与 `backdrop`（第 232 行）都在 `drawRect(surfaceColor); drawContent()` 里画内容，背景层必须画在它们的 `drawContent()` 之内，玻璃与 `textureBlur` 才采样得到；M1 需把 `surfaceColor` 换成透明，否则背景被 surface 盖住。

### 3.2 三种来源的渲染（统一入口 `@Composable fun BackgroundHost(spec: BackgroundSpec = LocalBackgroundSpec.current, palette: BgPalette = LocalBgPalette.current, modifier: Modifier = Modifier)`）

| 类型 | 渲染方式 | 备注 |
|---|---|---|
| 纯色 | `Box(Modifier.fillMaxSize().drawBehind { drawRect(color) })` | 换色用 `animateColorAsState` 200ms |
| 渐变 | `drawBehind { drawRect(Brush.linearGradient(colors, start, end)) }`，`angleDeg` 换算起止点 | 预设走 `BackgroundSpec.PRESETS` |
| 图片 | `AsyncImage(model, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX/Y = 焦点偏移 })` | 见 §3.3 / §3.4 |

dim / brightness / saturation / blur 用 `Modifier.drawWithContent` 读 `mutableFloatStateOf`，滑杆拖动只触发背景层重绘、不重组。

### 3.3 图片来源与存储
- **来源**：系统 Photo Picker（`ActivityResultContracts.PickVisualMedia(ImageOnly)`）；选定后复制进私有目录 `filesDir/theme/bg/<uuid>.jpg`（相册删除或权限撤销后仍可用），`ImageSource.LocalFile` 为主路径，`SafUri` 仅作过渡兼容。
- **内置壁纸**：`assets/wallpapers/` 放 4–6 张自有或 CC0 图（来源登记进 PROVENANCE.md）。
- **解码与缓存**：按显示尺寸解码（Coil `SizeResolver` 取窗口尺寸）；内存缓存 ≤ 64MB、磁盘缓存 ≤ 100MB；背景位图用独立 `ImageLoader`，不与封面共用线程池；换图时 `BackgroundImageStore.delete` 旧文件。

### 3.4 模糊、暗化与可读性
- **模糊**：不在每帧对全屏实时模糊。解码 → 缩到屏幕 1/4 → 一次性离线模糊（`RenderEffect.createBlurEffect` 或 Coil transformation）→ 按 `source + blurRadius` 缓存；滑杆变化 debounce 120ms 再重算。
- **暗化**：`drawRect(Color.Black.copy(alpha = dim))`；**亮度/饱和度**：`ColorFilter`（`ColorMatrix`）叠在图片层 `graphicsLayer` 上，不重建位图。
- **可读性兜底**：`BgPalette.luminance` 与当前文字色算对比度，低于 4.5:1 时把 `dim` 抬到至少 0.35（仅当用户没关「自动遮罩」）。

### 3.5 取色如何驱动玻璃色
1. `BackgroundAnalyzer.analyze(source)` 在 `Dispatchers.Default` 上跑：取 64×64 缩略图 → `androidx.palette` 取 dominant/vibrant → 用 materialKolor `Hct` 量化出色相最稳的一个作 `seed`，同时算平均亮度 `luminance`；结果按 `source + 文件 mtime` 存 LruCache(8)，只有换图才重算。
2. `ColorSource.FromBackground` 时，两个 TemplateTheme 用 `palette.seed` 调 materialKolor `dynamicColorScheme(seed, isDark, style, spec)`；其他 `ColorSource` 忽略 palette。
3. 玻璃着色：`onDrawSurface` 的 `containerColor = scheme.surface.copy(alpha = surfaceTintAlpha)`；`palette.isDark` 决定高光/阴影用黑还是白（现状 `FloatingBottomBar.kt:311-315` 硬编码 `0.2f/0.1f`，改为读 palette）。

### 3.6 换背景即时生效的刷新路径
```text
个性化页 ViewModel.setBackground(spec) → ThemeRepository.update { copy(background = spec) }（DataStore 写）
  → repository.state（Flow，stateIn Eagerly）推新值 → LinkDeckThemeProvider 只更新 LocalBackgroundSpec / LocalBgPalette
  → BackgroundHost 重组（唯一读 LocalBackgroundSpec 的节点）→ 玻璃层读 LocalGlassParams / LocalBgPalette 重绘底栏与顶栏
```
要点：`ThemeState` 不层层下传；各 Tab 内容层不读 `LocalBackgroundSpec`，换背景不触发它们重组；解码与取色都在协程里，UI 先用旧 palette 再用 `animateColorAsState` 过渡；DataStore 写失败不影响当前显示。

## 4. 玻璃四档
### 4.1 参数表（dp 值传入 `effects` 前 `.toPx()`，与现状 `FloatingBottomBar.kt:328-332` 一致）

| 参数 | 高 HIGH | 中 MEDIUM | 低 LOW | 关 OFF |
|---|---:|---:|---:|---:|
| `blurSigma`（dp） | 4 | 8 | 0 | 0 |
| `refractionHeight` / `refractionAmount`（dp） | 24 / 24 | 0 / 0 | 0 / 0 | 0 / 0 |
| `chromaticAberration` / `depthEffect` | 0.5 / true（仅按压态） | 0 / false | 0 / false | 0 / false |
| `vibrancy` | 开 | 开 | 关 | 关 |
| `innerShadowRadius`（dp） | 8（按压态） | 4 | 0 | 0 |
| `surfaceTintAlpha` | 0.10 | 0.35 | 0.72 | 1.00 |
| `borderAlpha` | 0 | 0 | 0.18 | 0 |
| `downscaleFactor` | 1.0 | 1.0 | — | — |
| `blurSampleCount`（采样数） | 由 miuix blur 决定 | 由 miuix blur 决定 | 0 | 0 |
| 是否走 `layerBackdrop` | 是 | 是 | 否 | 否 |
| 降级形态 | 折射 + 模糊 | 仅模糊 | 半透明纯色 + 1dp 描边 | 不透明纯色 |

说明：HIGH 即现状参数（`vibrancy + blur(4dp) + lens(24dp, 24dp)`，按压态再加 `lens(10dp, 14dp, depthEffect, 0.5f)`，见 `FloatingBottomBar.kt:329-332、406-411`），不新增渲染成本；MEDIUM 去掉 RuntimeShader 折射只留模糊；LOW 完全不进 backdrop 管线；OFF 等价于现状第 344 行的 `Modifier.background(containerColor, pillShape)`。`blurSampleCount` 是文档/调试字段，实际采样数由 miuix blur 实现决定。

### 4.2 低端机判定与自动降档（`DeviceCapability` 一次性采集，缓存进 `device_capability` 键，7 天刷新）

| 维度 | HIGH | MID | LOW |
|---|---|---|---|
| `totalMemoryMb`（`ActivityManager.MemoryInfo.totalMem`） | ≥ 8000 | 4000–7999 | < 4000 |
| GPU 层级 | RuntimeShader + RenderEffect 均支持，且不在低端 SoC 名单 | 仅 RenderEffect | 都不支持 |
| 首次帧耗时 `firstFrameMs`（M0 基线） | ≤ 400 | 400–800 | > 800 |

**自动选档**：`AUTO` 模式取三项中的最低档；`runtimeShaderSupported == false` 时最高只能到 MEDIUM（`Lens.kt` 本身会 return，效果等价）；`renderEffectSupported == false` 时最高 LOW。
**运行时降档**：`JankStats` 监测，60 秒窗口掉帧率 > 5% 且连续两个窗口 → 弹一次 Snackbar「已自动降低玻璃档位」并降一级（写 `glass_level`，`glass_mode` 保持 AUTO）；用户手动改回后 24 小时内不再自动降。

### 4.3 各组件落点

| 组件 | 现状 | M1 改动 |
|---|---|---|
| 底栏 `FloatingBottomBar` | 写死 effects | 读 `LocalGlassParams`，四档分支 |
| 顶栏 `BlurredBar`（`BlurExt.kt:31-45`） | `blurRadius = 25f` 固定 | `blurRadius = params.blurSigma.toPx()`；LOW/OFF 走纯色 |
| 卡片 / 弹窗 | 无玻璃 | M1 只做底栏 + 顶栏，卡片玻璃列 Should |
| 视频播放页 | — | 上方**不**用实时模糊（计划书 §6 约束） |

## 5. 性能预算与度量
### 5.1 预算（占位，数值待 M0 基线确认）

| 档位 | 单帧玻璃开销目标 | 背景层常驻内存 | 备注 |
|---|---:|---:|---|
| HIGH | ≤ 2.0 ms @120Hz | ≤ 24 MB（含背景位图） | 仅底栏 + 顶栏两个小区域 |
| MEDIUM | ≤ 1.0 ms | ≤ 24 MB | 无 shader |
| LOW | ≤ 0.2 ms | ≤ 24 MB | 纯色 + 描边 |
| OFF | ≈ 0 | ≤ 8 MB（无位图） | 背景仍显示 |

DoD 口径：主要列表掉帧率 < 2%（计划书 §7），冷启动不劣于旧版且改善 ≥ 20%。M1 自身要求：开 HIGH 档时列表滚动掉帧率仍 < 2%。

### 5.2 基线怎么测
1. M0 先按计划书 §7 出基线（冷启动、各 Tab 首次进入、列表掉帧率、内存峰值、APK 体积），写进 `docs/perf/`。
2. M1 在同一台真机、同一份用例上，对「关 / 低 / 中 / 高」各跑一次 Macrobenchmark（`FrameTimingMetric` + `MemoryUsageMetric`），结果写 `docs/perf/m1-glass-tiers.md`；每档另记换背景耗时、取色耗时（目标 ≤ 50ms @64×64 缩略图）、解码峰值内存。
3. CI 不跑真机基准；数据靠真机手测填表，PR 里贴链接。

### 5.3 避免背景层在列表滚动时重复计算
- 背景层画在 `layerBackdrop` 的静态作用域里，不随 `HorizontalPager` 滚动重建，也不读列表滚动状态。
- 模糊结果缓存（§3.4），滚动时零计算；玻璃只重绘自身小区域，`drawBackdrop` 的 `layerBlock` 只在按压/拖拽动画期间变化。
- `beyondViewportPageCount` 保持由 `rememberContentReady()` 控制（`DeferredContent.kt`），不在滚动中预取相邻 Tab 的背景。
- 图片背景用 `graphicsLayer` 的 scale/translation，不改 `ContentScale`、不重解码。

## 6. 个性化页 UI（入口在「我的」页）
`MeScreen.kt` 加一行「个性化」→ `:feature:me` 的 `PersonalizeScreen`（Material 与 Miuix 两套，参照现有 `ColorPaletteScreen{Material,Miuix}.kt`）。`PersonalizeViewModel` 收 `ThemeRepository.state`，写操作全走 `update { }`；页面只依赖 `:core:theme` 的模型与接口。

| 分组 | 控件 | 交互 |
|---|---|---|
| 实时预览 | 顶部 16:9 预览卡 | 卡内直接渲染当前背景 + 一条玻璃条，参数改动即时可见 |
| 背景类型 | 分段（纯色 / 渐变 / 图片） | 切换时保留另一类型的上次设置 |
| 背景·纯色 | 色板（15 个 `BuiltInSeeds` + 取色器） | 点选即生效 |
| 背景·渐变 | 预设列表 + 起止色 + 角度滑杆（0–360°） | 选预设后仍可微调 |
| 背景·图片 | 「从相册选择」「内置壁纸」 | Photo Picker；选完复制进私有目录 |
| 背景·调节 | 模糊（0–40dp）、遮罩（0–100%）、亮度（±50%）、饱和度（±50%）、缩放（1–3×）、焦点（拖动） | 滑杆拖动只重绘背景层 |
| 玻璃 | 档位四选（高 / 中 / 低 / 关）+「自动」开关 | 选「自动」时显示当前自动档位与判定依据 |
| 配色 | 来源四选（系统动态 / 从背景取色 / 自选主色 / 内置方案）+ PaletteStyle + ColorSpec | 与现状 ColorPalette 页一致 |
| 明暗 | 跟随系统 / 浅色 / 深色 / 纯黑 | — |
| 字体 | 系统 / 内置 / 导入 + 字号档位四选 | M1 只做系统 + 字号；内置/导入列 Should |
| 形状与质感 | 圆角缩放、描边开关、阴影开关 | — |
| 其他 | 「恢复默认」「自动遮罩」开关 | 恢复默认需二次确认 |

## 7. 与 M0 模块化的衔接
**M1 需要 M0 提供的**：① `:core:theme` 已 include 且 namespace 为 `com.saki.linkdeck.core.theme`；② `:core:data` 可依赖 `:core:theme` 并新增 `androidx.datastore`；③ `:core:ui` 可依赖 `:core:theme` 并接收 liquid 四文件；④ `:app` 的 `MainActivity` 保留 `layerBackdrop` 挂载结构（§3.1），M1 只在其内部插入 `BackgroundHost`；⑤ `SettingsRepository` 的主题键（`color_mode` / `key_color` / `color_style` / `color_spec` / `enable_blur` / `miuix_monet`）在 M0 阶段 2 先不删，留给 M1 的迁移代码读。

**M0 阶段 2 建议预留**（不改拆分结论，只加三个空壳）：

| 预留项 | 内容 | 成本 |
|---|---|---|
| `:core:theme` 空模块 + `ThemeState` / `GlassParams` 数据类 | 只放模型，不含实现 | 低 |
| `ThemeRepository` 接口 + `InMemoryThemeRepository` | 让 `:app` 先能编译 | 低 |
| `:core:data` 的 `theme` 包目录 | 放 DataStore 实现 | 低 |

若 M0 阶段 2 不预留，M1 第一步就得自己建模块并改 `settings.gradle.kts`——可行，但与正在进行的 M0 改动冲突面更大。**建议预留。**

## 8. 风险与待用户拍板的问题

| # | 问题 | 推荐默认 | 影响 |
|---|---|---|---|
| Q1 | 图片背景：复制进私有目录，还是只存持久化 URI？ | 复制进私有目录（相册删除/权限撤销后仍可用；单张 ≤ 20MB） | 可靠性 vs 存储 |
| Q2 | 取色用 `androidx.palette` 还是自写 k-means？ | 用 androidx.palette（Apache-2.0，少写代码）；自写留作降级 | 依赖数量 |
| Q3 | 图片模糊：离线预模糊缓存，还是每帧 `Modifier.blur`？ | 离线预模糊（全屏实时模糊在低端机不可接受） | 性能 |
| Q4 | 自动降档是否允许写回设置？ | 允许写回，但弹提示且 24 小时内不再自动降 | 用户预期 |
| Q5 | 卡片 / 弹窗玻璃是否进 M1？ | 不进（M1 只做底栏 + 顶栏，卡片列 Should） | 工期 |
| Q6 | 内置字体与导入 TTF/OTF 是否进 M1？ | 不进（M1 只做系统字体 + 字号档位） | 工期、字体许可 |
| Q7 | 主题包导入/导出（Should）是否顺延？ | 顺延到 M2 | 工期 |
| Q8 | 每个 Tab 单独背景覆盖（Should）是否做？ | 不做（先保证全局背景稳定） | 复杂度 |
| Q9 | LOW 档描边颜色跟谁？ | 跟 `scheme.outlineVariant`，alpha 0.18 | 视觉一致性 |
| Q10 | 旧 SharedPreferences 主题键迁移后是否删除？ | 不删（只读一次，避免与 M0 未迁完代码冲突） | 兼容性 |
| Q11 | 纯黑 AMOLED 与玻璃同时开时背景层怎么处理？ | 背景层保留图片但 dim 拉满；只有 OFF 档才纯黑 | 观感 |
| Q12 | 预览卡是否复用真实玻璃组件？ | 复用（预览真实效果，但预览卡自身不参与采样） | 一致性 |

**风险**：① 与 M0 并行改动冲突（`MainActivity.kt`、`SettingsRepository*`、`ui/theme/*` 正被 M0 代理修改）——M1 先只新增 `:core:theme` 与 `:core:data` 的新文件，改现有文件前先 `git status` 确认稳定；② miuix blur API 不稳定（`textureBlur` / `LayerBackdrop` 来自 miuix 0.9.4）——玻璃调用集中到 `:core:ui` 的一个 `GlassSurface` 封装，升级只改一处；③ 无真机基准数据（本机不跑 Gradle）——§5.1 全部标占位，等 M0 基线；④ RuntimeShader 机型差异（`Lens.kt` 不支持时静默 return，HIGH 档「看起来没生效」）——自动落到 MEDIUM 并在个性化页显示「当前设备最高支持：中」；⑤ Coil 3.x 与 Kotlin 2.4.20 / compose-bom 2026.09.00 的兼容性需在 CI 验证。

## 9. 实施步骤（可直接开工）
1. 建 `:core:theme` 骨架 + §2.2 全部数据类 + §2.3 接口 + `InMemoryThemeRepository`（无外部依赖，可独立编译）。
2. `:core:data` 加 `DataStoreThemeRepository`（§2.4 键名 + v0→v1 迁移）与 `BackgroundImageStore` 实现；新增 `datastore-preferences` 依赖。
3. `:core:theme` 写 `BackgroundAnalyzer`（palette-ktx + materialKolor）与 `GlassLevelResolver`（§4.1 / §4.2）。
4. 写 `BackgroundHost`（§3.2 / §3.4）与 `LinkDeckThemeProvider`（§2.5）；在 `MainActivity` 第 254 行的 Box 内插入背景层。
5. `:core:ui` 搬 liquid 四文件（保留文件头、更新 PROVENANCE.md），把 `FloatingBottomBar` 与 `BlurredBar` 的写死参数改为读 `LocalGlassParams`。
6. `:feature:me` 建 `PersonalizeScreen`（§6）与 `PersonalizeViewModel`；`MeScreen` 加入口；旧 ColorPalette 页并入。
7. 补 Coil 依赖并登记 THIRD_PARTY_NOTICES.md；`assets/wallpapers/` 放内置壁纸（自有或 CC0，登记来源）。
8. 真机验证四档 × 三种背景 × 换背景即时生效；填 §5.1 表格，写 `docs/perf/m1-glass-tiers.md`。

## 10. 验收清单（对齐 DoD §9）
- [ ] 液态玻璃 + 自定义背景 + 主题可用，**高 / 中 / 低 / 关四档均正常**（真机逐档截图存档）。
- [ ] 纯色 / 渐变 / 图片三种背景都能设置并即时生效，切换时不整树重组（trace 或 Layout Inspector 验证）。
- [ ] 「从背景取色」能驱动主题色与玻璃着色。
- [ ] 性能不劣于旧版基线，四档数据表已填（§5.1）。
- [ ] liquid 5 文件的 Apache-2.0 文件头保留，PROVENANCE.md 映射表已更新，CI 文件头检查通过。
- [ ] 无只参考项目（PureLive / PanDL / link-downloader）代码；Coil / palette / datastore 已在 THIRD_PARTY_NOTICES.md 登记。
- [ ] DataStore 配置带 `schema_version`，旧 SharedPreferences 迁移有单测。
- [ ] 视频播放页上方无实时模糊。

*本文档为草案，§8 的 Q1–Q12 需用户拍板后定稿。*
