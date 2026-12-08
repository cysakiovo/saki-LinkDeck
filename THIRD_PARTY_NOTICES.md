# 第三方许可声明（THIRD_PARTY_NOTICES）

- 项目：saki-LinkDeck v1.0.0
- 本项目自身许可：GNU General Public License v3.0（全文见根目录 `LICENSE`）
- 汇总日期：2026-12-08
- 依据：`docs/licenses-audit.md`（逐条核对记录，SPDX 口径）与 `docs/PROVENANCE.md`（取用文件逐条登记）
- 保留义务口径：Apache-2.0 第 4 条（保留版权、许可、修改声明与 NOTICE）、MIT/BSD（保留版权与许可全文）、GPL-3.0 第 5/7 条（保留版权声明、标注修改、随分发提供许可全文与对应源码）

## 1. 当前构建随 APK 分发的组件

| 组件 | 版本 | 许可 | 保留义务落点 | 来源 |
| --- | --- | --- | --- | --- |
| KernelSU-Style-UI-Kit（整体，含 UI 组件、主题、导航、WebView 资产） | 取用快照 commit `6fbf3d6b68440aa3881d59f1da617ff237f51042`（本仓库 `probe/kit-toolchain`） | GPL-3.0-only | 根 `LICENSE` 全文；逐文件登记见 `docs/PROVENANCE.md`；全部取用文件带 `Modified by saki-LinkDeck, 2026-12-08` 说明 | https://github.com/chenaizhang/KernelSU-Style-UI-Kit |
| kit 内 5 个文件：`FloatingBottomBar.kt`、`liquid/CombinedBackdrop.kt`、`liquid/InnerShadow.kt`、`liquid/Lens.kt`、`liquid/Vibrancy.kt` | 同上 | Apache-2.0（上游文件头声明，另带 kit 整体 GPL-3.0） | 必须保留文件头的上游来源注释、许可标识与本项目修改说明；CI 由 `scripts/check-license-headers.sh` 校验 | 同上；片段上游为 compose-miuix-ui 示例与 https://github.com/Kyant0/AndroidLiquidGlass |
| Gradle Wrapper（`gradlew`、`gradlew.bat`、`gradle/wrapper/*`） | Gradle 9.7.1 | Apache-2.0 | 保留文件内 SPDX-License-Identifier 行 | https://github.com/gradle/gradle |
| miuix（ui / icons / nav / preference / blur） | 0.9.4 | Apache-2.0 | 保留上游 LICENSE（随 AAR 元数据分发） | https://github.com/miuix-kotlin-multiplatform/miuix |
| miuix example 中的 7 个 effect 文件：`BgEffectBackground.kt`、`BgEffectConfig.kt`、`BgEffectModifier.kt`、`BgEffectPainter.kt`、`ColorBlendToken.kt`、`DeviceType.kt`、`OS3BgFrag.kt`（`core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/`，改名包后的镜像） | 随 kit 快照 commit `6fbf3d6b68440aa3881d59f1da617ff237f51042` | Apache-2.0（上游仓库根 LICENSE；example 目录无独立 LICENSE） | 文件头保留上游来源注释、`License: Apache-2.0` 与 `SPDX-License-Identifier: Apache-2.0` 及本项目修改说明；许可全文见 `third_party/licenses/Apache-2.0.txt` | https://github.com/miuix-kotlin-multiplatform/miuix（301 跳转到 compose-miuix-ui/miuix） |
| commonmark-java 及 4 个扩展（commonmark、ext-gfm-tables、ext-gfm-strikethrough、ext-autolink、ext-task-list-items） | 0.30.0 | BSD-2-Clause（`commonmark` POM 声明；扩展由父 POM `commonmark-parent:0.30.0` 覆盖） | 保留版权声明与许可全文，见 `docs/licenses/BSD-2-Clause-commonmark.txt` | https://github.com/commonmark/commonmark-java |
| materialKolor | 5.0.1 | MIT | 保留 MIT 版权声明与许可全文 | https://github.com/jordond/materialkolor |
| OkHttp | 5.5.0 | Apache-2.0 | 保留 LICENSE.txt | https://github.com/square/okhttp |
| HiddenApiBypass | 6.1 | Apache-2.0 | 保留 LICENSE | https://github.com/LSPosed/HiddenApiBypass |
| AndroidX（activity、compose、lifecycle、navigationevent、webkit、core） | 见 `gradle/libs.versions.toml` | Apache-2.0 | 保留 LICENSE | https://github.com/androidx/androidx |
| JetBrains Kotlin / kotlinx-coroutines / kotlinx-serialization | 2.4.20 / 1.11.0 / 1.11.0 | Apache-2.0 | 保留 LICENSE | https://github.com/JetBrains/kotlin |
| ImageToolbox lib/cropper（34 个 .kt，裁剪组件，vendored 到 feature/photo 的 com.saki.linkdeck.photo.crop） | 取用快照 commit 665b25bf7801cca57291e3be2ff9dcf7d3c6ceaf（2026-12-08） | Apache-2.0 | 原 19 行 Apache 文件头原样保留，每文件追加一行 Modified by saki-LinkDeck, 2026-12-08 修改声明；许可全文 third_party/licenses/Apache-2.0.txt（sha256 c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4）；逐文件登记见 docs/PROVENANCE.md | https://github.com/T8RIN/ImageToolbox |
| ImageToolbox lib/gesture（3 个 .kt，手势检测，vendored 到 feature/photo 的 com.saki.linkdeck.photo.gesture） | 同上 | Apache-2.0 | 同上 | 同上 |
| androidx.exifinterface（EXIF 读写） | 1.4.2 | Apache-2.0 | 仅作为 Gradle 依赖解析，不随源码分发；许可全文见 https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt | https://dl.google.com/dl/android/maven2/androidx/exifinterface/exifinterface/1.4.2/exifinterface-1.4.2.aar |
| Chaquopy（Gradle 插件 + Android 运行时） | 17.2.0 | MIT | 上游 `LICENSE.txt` 全文见 `docs/licenses/chaquopy-17.2.0-MIT.txt`；APK 内未随附许可文本 | https://github.com/chaquo/chaquopy |
| Python（CPython 解释器与标准库，由 Chaquopy 构建） | 3.13 | PSF-2.0 | 上游 `LICENSE` 全文见 `docs/licenses/python-3.13-PSF-2.0.txt`；`stdlib-*.imy` 内只有 `.pyc`，未随附许可文本 | https://www.python.org/ |
| yt-dlp | 2026.12.6 | Unlicense | 无保留义务；许可文本随 APK：`assets/chaquopy/requirements-common.imy` 内 `yt_dlp-2026.12.6.dist-info/licenses/LICENSE` | https://github.com/yt-dlp/yt-dlp |
| yt-dlp-ejs | 0.9.0 | Unlicense AND MIT AND ISC | 许可文本随 APK：`requirements-common.imy` 内 `yt_dlp_ejs-0.9.0.dist-info/licenses/LICENSE`（Unlicense 全文）与 `yt_dlp_ejs/yt/solver/lib.min.js` 文件头（MIT：Copyright (c) 2015, David Bonnet；ISC：Copyright (c) 2019 and later, KFlash and others） | https://github.com/yt-dlp/ejs |
| certifi | 2026.11.20 | MPL-2.0 | 许可文本随 APK：`requirements-common.imy` 内 `certifi-2026.11.20.dist-info/licenses/LICENSE`；未修改上游文件 | https://github.com/certifi/python-certifi |
| setuptools（Chaquopy bootstrap 内） | 68.2.2 | MIT | 许可文本随 APK：`assets/chaquopy/bootstrap.imy` 内 `setuptools-68.2.2.dist-info/LICENSE` | https://github.com/pypa/setuptools |
| pyelftools（Chaquopy bootstrap 内，`java/_vendor`） | 0.26 | Public domain | `METADATA` 声明 `License: Public domain`，无保留义务；`LICENSE.txt` 随 `bootstrap.imy` | https://github.com/eliben/pyelftools |
| Media3（transformer / exoplayer / common） | 1.11.1 | Apache-2.0 | AAR 与 APK 内均未随附许可文本，全文见 `docs/licenses/media3-1.11.1-Apache-2.0.txt` | https://github.com/androidx/media |
| Coil（coil-compose / coil / coil-core） | 3.6.3 | Apache-2.0 | 保留上游 LICENSE：https://github.com/coil-kt/coil/blob/main/LICENSE | https://github.com/coil-kt/coil |
| AndroidX DataStore（datastore-preferences / datastore-core） | 1.3.0 | Apache-2.0 | 保留上游 LICENSE：https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt | https://github.com/androidx/androidx |
| AndroidX Palette（palette-ktx / palette） | 1.1.0 | Apache-2.0 | 保留上游 LICENSE：https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt | https://github.com/androidx/androidx |
| okio（Coil 3.6.3 传递依赖 okio-jvm） | 3.18.1 | Apache-2.0 | 保留上游 LICENSE：https://github.com/square/okio/blob/master/LICENSE.md | https://github.com/square/okio |
| WorkManager（androidx.work:work-runtime-ktx，M3「文件/网盘」下载调度） | 2.12.0 | Apache-2.0 | 保留 LICENSE | https://github.com/androidx/androidx |

说明：上表各组件的许可文本随其 Maven 产物（AAR/JAR 元数据与 LICENSE 文件）分发；本文件只做汇总与登记，不替代各组件的许可全文。

## 2. 计划引入但当前未打包的组件

| 组件 | 许可 | 备注 |
| --- | --- | --- |
| ncnn | BSD-3-Clause | 推理运行时，M1 之后引入 |
| Practical-RIFE（代码与权重） | MIT | 补帧模型，M5 引入 |
| rife-ncnn-vulkan | MIT | 补帧封装，M5 引入 |
| Real-ESRGAN（代码） | BSD-3-Clause | 超分模型代码；权重许可未单独声明，暂不打包 |
| Real-ESRGAN-ncnn-vulkan | MIT | 超分封装 |
| ONNX Runtime | MIT | 须保留 LICENSE 与仓库根 `ThirdPartyNotices.txt`（>100 KB，M1 引入时逐条核对） |
| Coil | Apache-2.0 | 图片加载 |
| ZXing | Apache-2.0 | 同一 LICENSE 尾部附 jai-imageio 段，必须整份保留 |
| haze | Apache-2.0 | 模糊背景 |
| AndroidLiquidGlass | Apache-2.0 | 本项目已在 `liquid/*` 文件头标注片段来源 |
| DataStore / WorkManager / Room | Apache-2.0 | M1 起替换 SharedPreferences 与后台任务 |

M1 起已随 APK 打包：Coil 3.6.3、AndroidX DataStore（datastore-preferences）1.3.0、AndroidX Palette（palette-ktx / palette）1.1.0，见 §1；上表中的 WorkManager 已随 M3「文件/网盘」引入（2.12.0，见 §1），Room 仍未引入。

## 3. 明确不取用

- PureLive（AGPL-3.0）：不取任何代码或资源（`docs/licenses-audit.md` §2.3）。
- Real-ESRGAN 权重（`*.pth` 及 ncnn 转换权重）：许可未声明，核清前不打包（`docs/licenses-audit.md` §4.1）。

## 4. 已核清（2026-12-08，原「待核清」条目）

- kit 的 `assets/webview/` 10 个文件（现位于 `core/ui/src/main/assets/webview/`）：**上游已核定为 tiann/KernelSU**（GPL-3.0，默认分支 main，路径 `manager/app/src/main/assets/webview`，该目录最后修改 commit `bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf`，2026-10-30 "manager: add File interface to WebUI (#3732)"）。与本项目许可相同（GPL-3.0），**可随正式版分发**。逐文件 sha256 比对上游 main：7 个逐字节一致（colors_dark.css、colors_light.css、font.css、markdown.css、suggested_changes.css、syntax_dark.css、syntax_light.css）；3 个为 kit 修改版（markdown.js 把硬编码 "Commit" 改为读 `data-commit-label`；template.html、template_dark.html 的 html 标签加 `data-commit-label="@commit_label@"` 并删掉内联 `<style>@style@</style>`）。上游 main 该目录另有 download.js，本项目未取用。逐文件登记（含本地 sha256 与上游 git blob）见 `docs/PROVENANCE.md`。已排除的错误线索：JingMatrix/Vector（GPL-3.0）仓库内无任何 webview/css/html/js 资产。
- commonmark-java 0.30.0 及 4 个扩展（gfm-tables、gfm-strikethrough、autolink、task-list-items）：`org.commonmark:commonmark:0.30.0` 的 POM 声明 **BSD-2-Clause**（<https://opensource.org/licenses/BSD-2-Clause>）；4 个扩展的 POM 无 `<licenses>`，其 `<parent>` `org.commonmark:commonmark-parent:0.30.0` 声明 BSD-2-Clause。许可全文取自上游仓库 `LICENSE.txt`（Copyright (c) 2015, Robin Stocker），存于 `docs/licenses/BSD-2-Clause-commonmark.txt`（1296 B，sha256 `db0ca9fbe898f07ba8a637e6f7b53ce7f8669c67673a8edcf30562e62935e8bb`）。
- `org.lsposed.lsplugin.apksign` 1.4：**未使用**。全仓 `*.kts` / `*.toml` 已无 apksign 引用（release 签名改用 Android Gradle Plugin 自带 `signingConfigs`，见 `app/build.gradle.kts`），不随 APK 分发，无需核清许可。


## 5. 保留义务在本仓库的落点

1. 根 `LICENSE`：GPL-3.0 全文。
2. `THIRD_PARTY_NOTICES.md`（本文件）：第三方许可汇总。
3. `docs/PROVENANCE.md`：取自上游 kit 的文件逐条登记（上游 URL、commit hash、取用日期、是否修改、对应本项目路径）。
4. 文件头注释：5 个 Apache-2.0 文件保留上游来源与许可标识；全部取自 kit 的源文件带 `Modified by saki-LinkDeck, 2026-12-08: ...` 修改说明。
5. CI 校验：`scripts/check-license-headers.sh`，由 `.github/workflows/build.yml` 的「检查许可证文件头」步骤执行。
6. 应用内「关于」页：M6 计划加入开源许可列表；当前仍显示上游 kit 的仓库链接（见 `docs/OPEN_QUESTIONS.md`）。
## 6. M4 直播 Tab 新增依赖（Slice 1，分支 m4-live）

- `androidx.media3:media3-exoplayer` 1.11.1、`androidx.media3:media3-exoplayer-hls` 1.11.1（传递引入 `media3-common / -container / -datasource / -database / -decoder / -extractor`）：Apache-2.0，来源 https://github.com/androidx/media ；仅 `:feature:live` 使用，用于直播 HLS / FLV 播放。
- `com.squareup.okhttp3:okhttp` 5.5.0（经 `okhttp-bom` 锁定，传递引入 `okio`）：Apache-2.0；`:feature:live` 自建 OkHttpClient，不依赖 `:core:network`。
- 未引入任何第三方直播项目代码；各平台接口实现全部按 `docs/live-feasibility.md` 的自拟设计编写（见 `docs/ADR-live-implementation.md`）。
## 7. M3 增量（2026-12-08）
- WorkManager 2.12.0（androidx.work:work-runtime-ktx）已随 M3「文件/网盘」打包，许可 Apache-2.0，见 §1 新增行；§2 中「DataStore / WorkManager / Room」一行的 WorkManager 部分已落地，DataStore 与 Room 仍未引入。
- M3 未引入其它第三方依赖（未引入 Room、Tink、BouncyCastle 与 Mega 官方 SDK）；OkHttp 5.5.0、kotlinx-serialization-json 1.11.0、activity-compose、material-icons-extended 为仓库已有依赖，仅在 :feature:files 内新增引用。

## 8. M5 新增：随 APK 分发的原生组件（2026-12-08）

第 2 节里标注「M5 引入」的组件，其**代码部分**自本次起随 APK 分发（编译进 `lib/arm64-v8a/libenhance.so`）；**模型权重不随 APK 分发**，按需下载到应用私有目录 `context.filesDir/models/`（见 `docs/ADR-tools-native-implementation.md` §2.6）。

| 组件 | 版本 | 许可 | 保留义务落点 | 来源 |
| --- | --- | --- | --- | --- |
| ncnn | 20261020（预编译静态库 `libncnn.a` 与头文件，取自 `ncnn-20261020-android-vulkan.zip`） | BSD-3-Clause | `native/enhance/src/main/cpp/third_party/ncnn/LICENSE.txt` | https://github.com/Tencent/ncnn |
| glslang | 随 ncnn 20261020 发行包（`libglslang.a`、`libglslang-default-resource-limits.a`、`include/glslang`） | BSD-3-Clause 主体 / BSD-2-Clause / MIT / Apache-2.0 混合 | `native/enhance/src/main/cpp/third_party/glslang-LICENSE.txt` | https://github.com/KhronosGroup/glslang |
| SPIRV-Tools | 随 ncnn 发行包（仅占位桩 `libSPIRV.a`，单个 `stub.cpp.o`） | Apache-2.0 | `native/enhance/src/main/cpp/THIRD_PARTY_LICENSES.md` | https://github.com/KhronosGroup/SPIRV-Tools |
| rife-ncnn-vulkan（代码） | 取用日期 2026-12-08 | MIT，Copyright (c) 2020 nihui | `native/enhance/src/main/cpp/third_party/rife-ncnn-vulkan/LICENSE` | https://github.com/nihui/rife-ncnn-vulkan |
| Real-ESRGAN-ncnn-vulkan | 仅参考分块思路，未复制代码 | MIT | 本文件 | https://github.com/xinntao/Real-ESRGAN-ncnn-vulkan |
| Practical-RIFE 权重 `rife-v4.6`（`flownet.param` / `flownet.bin`） | 按需下载，不随 APK | MIT | 本文件；下载前弹窗展示许可与来源 | https://github.com/hzwer/Practical-RIFE |
| Real-ESRGAN 权重 `realesr-general-x4v3`（`model.param` / `model.bin`） | 按需下载，不随 APK | **未核对**（清单 `licenseSpdx=NOASSERTION`、`licenseVerified=false`） | 本文件；`docs/OPEN_QUESTIONS.md` Q26 | https://github.com/xinntao/Real-ESRGAN |

说明：

- 本工程对上游源码的改动只有两处，均在 `native/enhance/src/main/cpp/third_party/rife-ncnn-vulkan/`：`rife.cpp` 给 `RIFE::load` 的 `set_vulkan_device(vkdev)` 加 `if (vkdev)` 守卫（ncnn 20261020 不再容忍空指针）；`warp.cpp` 移除 `Option` 的 `use_shader_pack8`，改为无条件尝试 pack8、失败置空，并在 elempack==8 且 pipeline 为空时返回 -100 由自检回退 CPU。
- `native/enhance/src/main/cpp/realesrgan.cpp` / `realesrgan.h` 是本工程独立精简实现（裸 RGB888 输入输出，不用 Vulkan pipeline），参考了 Real-ESRGAN-ncnn-vulkan 的分块思路，未复制其代码。
- 事实差异（只记录，不下结论）：`native/enhance/src/main/cpp/THIRD_PARTY_LICENSES.md`（随旧项目迁入）把 Real-ESRGAN 权重记为 BSD-3-Clause；而上游 README 无 License 段、训练数据（DIV2K / Flickr2K / OST）许可未核，因此本文件与模型清单都记为「未核对」。
- 许可全文汇总另见 `native/enhance/src/main/cpp/THIRD_PARTY_LICENSES.md`。
## 9. M5 媒体工具新增依赖（2026-12-08，feature/tools/media）

|---|---|---|---|---|
| androidx.media3:media3-common | 1.11.1 | Apache-2.0 | 本文件 + docs/PROVENANCE.md | https://developer.android.com/jetpack/androidx/releases/media3 |
| androidx.media3:media3-effect | 1.11.1 | Apache-2.0 | 本文件 + docs/PROVENANCE.md | https://developer.android.com/jetpack/androidx/releases/media3 |
| androidx.media3:media3-transformer | 1.11.1 | Apache-2.0 | 本文件 + docs/PROVENANCE.md | https://developer.android.com/jetpack/androidx/releases/media3 |
| androidx.media3:media3-inspector | 1.11.1 | Apache-2.0 | 本文件 + docs/PROVENANCE.md | https://developer.android.com/jetpack/androidx/releases/media3 |
| androidx.media3:media3-inspector-frame | 1.11.1 | Apache-2.0 | 本文件 + docs/PROVENANCE.md | https://developer.android.com/jetpack/androidx/releases/media3 |

- 以上均为二进制依赖（Maven 坐标），未复制任何上游源码；传递引入的 media3-exoplayer、media3-extractor、media3-muxer、media3-datasource、media3-container、media3-decoder、media3-database 同为 1.11.1 / Apache-2.0。
- Media3 传递引入 com.google.guava:guava（Apache-2.0）与 androidx.concurrent:concurrent-futures（Apache-2.0）；guava 在本模块仅通过 ListenableFuture 类型使用，随 APK 分发。
- androidx.activity:activity-compose 与 androidx.compose.material:material-icons-extended 已在仓库既有依赖中，本模块只是显式声明，未新增版本。
## 10. M6 我的 / 更新 / 发布（分支 m6-me）
- 本轮**未新增任何第三方依赖**：`gradle/libs.versions.toml` 未改，`docs/licenses/` 未新增文件。
- 用到的平台 / 既有依赖 API（均为第 1 节已登记的组件或 Android 平台自带）：
  - `java.net.HttpURLConnection`：公告双源、更新检查、APK 下载与断点续传（JDK / Android 平台自带，无第三方许可）。
  - `java.security.MessageDigest`：SHA-256 校验（平台自带）。
  - `androidx.core`：`NotificationCompat`、`FileProvider`、`ServiceCompat`、`ContextCompat`（Apache-2.0，经既有依赖传递提供）。
  - `androidx.datastore:datastore-preferences` 1.3.0（Apache-2.0，第 1 节已登记）：新增 `filesDir/datastore/me.preferences_pb`。
  - `android.app.LocaleManager`：应用内语言切换（API 33+ 平台自带）。
  - JSON 解析为自写递归下降实现，未引入 kotlinx-serialization / Gson / Moshi。
- 未内置任何账号、Cookie、密钥或 token；更新检查匿名调用 GitHub API；诊断报告与日志对 authorization / token / cookie / secret 等键值做脱敏。
- 应用内「关于」页已加入第 1 节随 APK 分发组件的开源许可列表（数据内置于 `feature/me/src/main/java/com/saki/linkdeck/me/about/AboutContent.kt`，不联网）。
