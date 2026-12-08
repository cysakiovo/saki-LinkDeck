# 许可证核对（licenses-audit）

- 项目：saki-LinkDeck v1.0.0（本项目根 LICENSE = GNU GPL v3.0）
- 核对日期：2026-12-08
- 核对方式：直接抓取官方仓库的 LICENSE / README / POM / GitHub API license 字段原文，不凭印象；kit 侧用 `git -C /root/app开发/saki-LinkDeck show probe/kit-toolchain:<path>` 与 `git grep` 读取，未 checkout、未改分支、未跑 ./gradlew。
- 范围：KernelSU-Style-UI-Kit（kit）、ncnn、RIFE、Real-ESRGAN、计划引入依赖、GPL-3.0 / Apache-2.0 / AGPL-3.0 兼容性。

## 0. 判定口径（保留义务）

- Apache-2.0（第 4 条）：分发时必须保留版权声明、附许可证副本、标注修改、保留 NOTICE（若上游有）。
- MIT / BSD-2 / BSD-3：必须在源码与二进制分发中保留版权声明与许可全文。
- GPL-3.0（第 5、7 条）：衍生作品整体按 GPL-3.0 分发；允许附带 Apache-2.0 / MIT / BSD 代码，但不得附加额外限制。
- 本项目当前无 NOTICE 文件；凡标注「需保留」的条目，都要落到 `docs/PROVENANCE.md` 与应用内「关于/开源许可」页。

## 1. 已核对

| 组件 | 版本/来源 | SPDX 许可 | 是否需要保留 NOTICE/版权头 | 与 GPL-3.0 兼容性 | 来源 URL | 核对日期 |
| --- | --- | --- | --- | --- | --- | --- |
| KernelSU-Style-UI-Kit（整体，根 LICENSE） | chenaizhang/KernelSU-Style-UI-Kit，main 分支，仓库共 331 文件 | GPL-3.0-only（LICENSE 为 GPLv3 全文，35149 字节，文件内无 SPDX 标识） | 需保留根 LICENSE；仓库内**无 NOTICE**（GitHub tree 递归扫描仅命中 `LICENSE`） | 同许可，可直接并入 | https://raw.githubusercontent.com/chenaizhang/KernelSU-Style-UI-Kit/main/LICENSE | 2026-12-08 |
| kit 内 liquid/ 与 FloatingBottomBar（5 个文件） | 同上，路径见第 3 节 | Apache-2.0（由文件头注释声明，见第 3 节） | **必须**保留文件头来源注释 + 在 NOTICE/致谢登记来源与上游 URL | 兼容（Apache-2.0 可并入 GPL-3.0） | https://github.com/chenaizhang/KernelSU-Style-UI-Kit/tree/main/app/src/main/java/com/example/kernelsustyleuikit/ui/component | 2026-12-08 |
| Gradle Wrapper（kit 内 gradlew / gradlew.bat） | probe/kit-toolchain | Apache-2.0（`SPDX-License-Identifier: Apache-2.0`，gradlew:18、gradlew.bat:16） | 保留 SPDX 行即可 | 兼容 | 本地 `git show probe/kit-toolchain:gradlew` | 2026-12-08 |
| ncnn（源码） | Tencent/ncnn，master | BSD-3-Clause（Tencent 版权 2017，含「Redistribution and use…」三条款） | 需保留 LICENSE.txt 全文与版权声明；仓库根仅 LICENSE.txt，无 NOTICE | 兼容（BSD-3 可并入 GPL-3.0） | https://raw.githubusercontent.com/Tencent/ncnn/master/LICENSE.txt | 2026-12-08 |
| ncnn（模型权重） | 不由 ncnn 分发 | 不适用（ncnn 是推理框架，不含权重；权重许可随上游模型，见 RIFE / Real-ESRGAN 行） | — | — | https://github.com/Tencent/ncnn | 2026-12-08 |
| Practical-RIFE（代码） | hzwer/Practical-RIFE，main | MIT（Copyright (c) 2021 hzwer） | 需保留 MIT 版权声明与许可全文 | 兼容 | https://raw.githubusercontent.com/hzwer/Practical-RIFE/main/LICENSE | 2026-12-08 |
| RIFE 模型权重（flownet.pkl 等） | 同上 README「Trained Model」段 | MIT（README 第 16 行原文：「The content of these links is under the same MIT license as this project.」） | 需在致谢/NOTICE 注明来源与 MIT | 兼容 | https://raw.githubusercontent.com/hzwer/Practical-RIFE/main/README.md | 2026-12-08 |
| rife-ncnn-vulkan（含转换后模型） | nihui/rife-ncnn-vulkan，master | MIT（GitHub API license=MIT） | 需保留 LICENSE | 兼容 | https://github.com/nihui/rife-ncnn-vulkan | 2026-12-08 |
| Real-ESRGAN（代码） | xinntao/Real-ESRGAN，master | BSD-3-Clause（Copyright (c) 2021, Xintao Wang） | 需保留 LICENSE 全文与版权声明 | 兼容 | https://raw.githubusercontent.com/xinntao/Real-ESRGAN/master/LICENSE | 2026-12-08 |
| Real-ESRGAN 模型权重（*.pth / ncnn 转换权重） | 同上 Releases 与 `realesrgan-ncnn-vulkan` 的 models/ | **未单独声明**（README 全文无 License 段，仅有指向仓库 LICENSE 的 badge） | 暂不打包，见第 4 节 | 待定 | https://raw.githubusercontent.com/xinntao/Real-ESRGAN/master/README.md | 2026-12-08 |
| Real-ESRGAN-ncnn-vulkan | xinntao/Real-ESRGAN-ncnn-vulkan，master | MIT（LICENSE 文件：The MIT License (MIT)，Copyright (c) 2021 Xintao Wang；GitHub API 识别为 NOASSERTION，以文件为准） | 需保留 LICENSE；其 models/ 内转换权重仍属第 4 节风险项 | 兼容（代码部分） | https://raw.githubusercontent.com/xinntao/Real-ESRGAN-ncnn-vulkan/master/LICENSE | 2026-12-08 |
| materialKolor | `com.materialkolor:material-kolor:5.0.1`（kit 已用；上游最新 6.1.0） | MIT（POM `<license><name>The MIT License</name>`；仓库 LICENSE：Copyright (c) 2026 Jordon de Hoog） | 需保留 MIT 版权声明 | 兼容 | https://repo1.maven.org/maven2/com/materialkolor/material-kolor/5.0.1/material-kolor-5.0.1.pom ；https://raw.githubusercontent.com/jordond/MaterialKolor/main/LICENSE | 2026-12-08 |
| Coil | coil-kt/coil，main | Apache-2.0 | 需保留 LICENSE.txt；无 NOTICE | 兼容 | https://raw.githubusercontent.com/coil-kt/coil/main/LICENSE.txt | 2026-12-08 |
| OkHttp | square/okhttp，master（kit 已用 5.5.0） | Apache-2.0 | 需保留 LICENSE.txt；无 NOTICE | 兼容 | https://raw.githubusercontent.com/square/okhttp/master/LICENSE.txt | 2026-12-08 |
| Media3 ExoPlayer | androidx/media，main | Apache-2.0 | 需保留 LICENSE；无 NOTICE | 兼容 | https://raw.githubusercontent.com/androidx/media/main/LICENSE | 2026-12-08 |
| ZXing | zxing/zxing，master | Apache-2.0（同一 LICENSE 文件尾部另附 jai-imageio 段：Copyright (c) 2005 Sun Microsystems, Inc.、Copyright © 2010-2014 University of Manchester） | **必须保留整份 LICENSE**（含 jai-imageio 段，不能只截 Apache 部分） | 兼容 | https://raw.githubusercontent.com/zxing/zxing/master/LICENSE | 2026-12-08 |
| ONNX Runtime | microsoft/onnxruntime，main | MIT（Copyright (c) Microsoft Corporation） | 需保留 LICENSE **与仓库根 `ThirdPartyNotices.txt`**（>100 KB，抓取时被截断，说明体积很大） | 兼容 | https://raw.githubusercontent.com/microsoft/onnxruntime/main/LICENSE ；https://raw.githubusercontent.com/microsoft/onnxruntime/main/ThirdPartyNotices.txt | 2026-12-08 |
| AndroidLiquidGlass（backdrop） | Kyant0/AndroidLiquidGlass，默认分支 **kmp**（不是 main） | Apache-2.0（LICENSE 10750 字节；GitHub API license=Apache-2.0） | 需保留 LICENSE 与来源注释；仓库仅 LICENSE，无 NOTICE | 兼容 | https://raw.githubusercontent.com/Kyant0/AndroidLiquidGlass/kmp/LICENSE | 2026-12-08 |
| haze | chrisbanes/haze，main | Apache-2.0 | 需保留 LICENSE；无 NOTICE | 兼容 | https://raw.githubusercontent.com/chrisbanes/haze/main/LICENSE | 2026-12-08 |
| DataStore / WorkManager / Room | androidx/androidx，androidx-main 分支 | Apache-2.0 | 需保留 LICENSE.txt；仓库根**无** NOTICE.txt（请求返回 404） | 兼容 | https://raw.githubusercontent.com/androidx/androidx/androidx-main/LICENSE.txt | 2026-12-08 |
| miuix（kit 已用 0.9.4） | miuix-kotlin-multiplatform/miuix，main | Apache-2.0 | 需保留 LICENSE；无 NOTICE | 兼容 | https://raw.githubusercontent.com/miuix-kotlin-multiplatform/miuix/main/LICENSE | 2026-12-08 |
| HiddenApiBypass（kit 已用 6.1） | `org.lsposed.hiddenapibypass:hiddenapibypass:6.1` | Apache-2.0（POM：The Apache Software License, Version 2.0；url 指向 LSPosed/AndroidHiddenApiBypass） | 需保留许可声明 | 兼容 | https://repo1.maven.org/maven2/org/lsposed/hiddenapibypass/hiddenapibypass/6.1/hiddenapibypass-6.1.pom | 2026-12-08 |
| commonmark-java（kit 已用 0.30.0） | commonmark/commonmark-java，main | BSD-2-Clause（GitHub API license=BSD-2-Clause） | 需保留版权声明 | 兼容 | https://github.com/commonmark/commonmark-java | 2026-12-08 |
| PureLive（**不取代码**） | wzgrx/PureLive，master（391 stars，最后推送 2026-12-04） | AGPL-3.0-only（LICENSE 为 GNU AFFERO GENERAL PUBLIC LICENSE v3 全文，34522 字节） | 不适用（不引入） | **不可作为本项目代码来源**，理由见第 2 节 | https://raw.githubusercontent.com/wzgrx/PureLive/master/LICENSE | 2026-12-08 |

## 2. 兼容性结论

1. **Apache-2.0 / MIT / BSD-3 代码并入 GPL-3.0 应用：可以。** Apache 官方页面原文：「Apache 2 software can therefore be included in GPLv3 projects, because the GPLv3 license accepts our software into GPLv3 works.」MIT、BSD-2/3 属宽松许可，GPL-3.0 第 7 条不禁止并入，只要保留各自版权声明即可。来源：https://www.apache.org/licenses/GPL-compatibility.html
2. **GPL-3.0 代码并入 Apache-2.0 项目：不可以。** 同一页面原文：「However, GPLv3 software cannot be included in Apache projects… incompatible in one direction only」。方向是单向的：本项目（GPL-3.0）可以吸收 Apache-2.0 代码，但本项目代码不能反向贡献给 Apache-2.0 项目，kit 里那 5 个 Apache-2.0 文件若要回灌上游也必须保持 Apache-2.0 头部。
3. **AGPL-3.0（PureLive）为什么不能取代码：**
   - 事实层面：GPL-3.0 第 13 条「Use with the GNU Affero General Public License」与 AGPL-3.0 第 13 条「Remote Network Interaction; Use with the GNU General Public License」互相授权「link or combine」，所以**合并本身不是被禁止的**；但合并后 **AGPL 部分仍受 AGPL 约束**（AGPL-3.0 第 13 条第二段只放行与 GPLv3 作品合并，不把 AGPL 作品降级为 GPL）。
   - 后果：本项目一旦并入 AGPL 代码，就不能再以「纯 GPL-3.0」分发，必须同时承担 AGPL-3.0 第 13 条第一段的义务（通过网络与用户交互时 prominent 提供对应源码），项目 LICENSE 与 README 的「GPL-3.0」声明会失真，下游想按 GPL-3.0 复用的人也会被 AGPL 条款挡住。
   - 附加理由：PureLive 是 Flutter/Dart 技术栈，本项目是 Kotlin/Compose，无可复用代码；且其上游 pure_live 系列同为 AGPL-3.0，来源链不清。
   - 结论：**不取 PureLive 任何代码**，包括 UI 布局代码与播放器封装；需要同类功能一律自行实现或改用 MIT/Apache-2.0 来源。
   - 条款原文来源（SPDX 官方文本镜像）：https://raw.githubusercontent.com/spdx/license-list-data/main/text/GPL-3.0-only.txt ；https://raw.githubusercontent.com/spdx/license-list-data/main/text/AGPL-3.0-only.txt
   - 注：gnu.org 的 license-list / gpl-faq / agpl-3.0 页面在本次核对环境中抓取失败（fetch failed），故改用 SPDX 官方 license-list-data 文本与 Apache 官方页面作为依据；如需 FSF 原文表述，建议后续人工打开 https://www.gnu.org/licenses/license-list.html 复核。

## 3. kit 内 Apache-2.0 文件清单

### 3.1 指令修正（重要）

任务给定的命令 `git grep -l "Apache License" probe/kit-toolchain -- '*.kt'` **返回空**（退出码 1）：kit 的头部注释写的是「Apache 2.0」，不含字符串「Apache License」。可用的等价命令是：

```bash
git -C /root/app开发/saki-LinkDeck grep -l -i 'apache' probe/kit-toolchain -- '*.kt'
```

该命令命中 6 个文件，其中 5 个是真许可头，第 6 个是误报（`app/src/test/java/com/example/kernelsustyleuikit/resources/PublishedTranslationsTest.kt:58` 的 `http://apache.org/xml/features/disallow-doctype-decl`，与许可无关）。

### 3.2 清单（probe/kit-toolchain 分支内完整路径）

| # | 完整路径 | 头部原文（第 1 行） | 与上游 main 是否一致 |
| --- | --- | --- | --- |
| 1 | `app/src/main/java/com/example/kernelsustyleuikit/ui/component/FloatingBottomBar.kt` | `// Adapted from compose-miuix-ui example (IosLiquidGlassNavigationBar) — Apache 2.0.` | 未修改（规范化 sha256 前 16 位 `fbc4eab5e0bc9be7`，与上游一致） |
| 2 | `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/CombinedBackdrop.kt` | `// Adapted from Kyant0/AndroidLiquidGlass — https://github.com/Kyant0/AndroidLiquidGlass (Apache 2.0).` + 第 2 行 `// Mirrored from compose-miuix-ui example.` | 未修改（`f9fa415ce6ed4429`） |
| 3 | `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/InnerShadow.kt` | 同上（Apache 2.0 + Mirrored from compose-miuix-ui example） | 未修改（`e44e53a6660cf43d`） |
| 4 | `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/Lens.kt` | 同上 | 未修改（`0786c809ed33340a`） |
| 5 | `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/Vibrancy.kt` | 同上 | 未修改（`e46651ebc0644c2c`） |

比对方法：本地 `git show probe/kit-toolchain:<path> | tr -d '\r' | sed 's/[[:space:]]*$//' | sha256sum`，上游 `https://raw.githubusercontent.com/chenaizhang/KernelSU-Style-UI-Kit/main/<path>` 同样规范化后取 sha256；5/5 完全相同，**目前本项目未修改这些文件**。上游 main 的 liquid/ 目录同样只有这 4 个文件（CombinedBackdrop / InnerShadow / Lens / Vibrancy）。

补充事实：
- kit 上游仓库（331 文件）**没有 NOTICE 文件**；probe/kit-toolchain 分支共 150 个文件，也不是上游的完整镜像（根 LICENSE/README 已被替换为本项目的 GPL-3.0 版本）。
- 另有 2 个文件带 Apache-2.0 标识但不属于 kit 源码：`gradlew`（第 18 行）、`gradlew.bat`（第 16 行）的 `SPDX-License-Identifier: Apache-2.0`。

## 4. 未核对 / 风险

原则：**拿不准的一律不打包**，先在 `docs/OPEN_QUESTIONS.md` 登记，核清后再进 `docs/PROVENANCE.md`。

1. **Real-ESRGAN 模型权重（*.pth 与 ncnn 转换后的 .param/.bin）**：仓库 LICENSE（BSD-3-Clause）只覆盖代码，README 全文无 License 段、未对权重单独授权。→ 暂不打包；若必须要用，先向作者确认或改用权重授权明确的上游（如 RIFE 权重已明确 MIT）。
2. **Real-ESRGAN 训练数据来源**（DIV2K / Flickr2K / OST 等）许可未核对，权重可再分发性因此存疑。
3. **kit 的 WebView 资产来源不明**（`app/src/main/assets/webview/` 共 10 个文件）：
   - `syntax_dark.css` 第 1 行自述 `/* From https://github.com/primer/github-syntax-dark/blob/master/lib/github-dark.css */`，`syntax_light.css` 同类；primer/github-syntax-dark 的许可未核对。
   - `markdown.js`（走 `window.github._sendMessage` 桥接）、`markdown.css`、`template.html`、`template_dark.html`、`suggested_changes.css`、`colors_*.css` 明显是 GitHub 风格 Markdown WebView 的衍生实现，来源与许可均未核对。
   - → 在核清之前，这些资产**不要**随 APK 分发；如需 Markdown 渲染，改用许可明确的依赖（kit 已用 commonmark-java，BSD-2-Clause）。
4. **字体 / LUT / 贴图等非代码资产**：已扫描 probe/kit-toolchain，未发现 `.ttf`、`.otf`、`.lut`、`.cube`、`.onnx`、`.pth`、`.pkl`、`.bin`、`.param` 等文件（`font.css` 只用系统字体 `-apple-system, sans-serif`，无内嵌字体）。后续引入任何此类资产必须逐个核对许可并登记。
5. **`org.lsposed.lsplugin.apksign`（kit 用的 Gradle 插件，版本 1.4）**：未找到官方仓库与许可声明（GitHub 搜索只命中 LSPosed/LSPosed 等 GPL-3.0 仓库，无对应插件仓库）。→ 视为未核对，构建脚本里先别依赖它做签名。
6. **kit 上游与本分支的差异**：probe/kit-toolchain 仅 150 文件、上游 331 文件，缺失部分未逐一比对；若后续要整体引入 kit 其余文件，需重新跑一次本核对。
7. **FSF 原文页面未能抓取**（gnu.org 多次 fetch failed），本文件引用的是 SPDX 官方文本与 Apache 官方页面；AGPL/GPL 条款的最终解释建议人工复核 https://www.gnu.org/licenses/license-list.html 。
8. **ONNX Runtime 的 `ThirdPartyNotices.txt`** 体积 >100 KB（抓取被截断），内容未逐条核对，但分发时必须整份保留。

## 5. 结论与下一步

### 5.1 结论

- 代码层面：kit（GPL-3.0）+ 其内 5 个 Apache-2.0 文件、ncnn（BSD-3）、RIFE（MIT，权重亦 MIT）、Real-ESRGAN 代码（BSD-3）、以及计划引入的 materialKolor / Coil / OkHttp / Media3 / ZXing / ONNX Runtime / AndroidLiquidGlass / haze / DataStore / WorkManager / Room（Apache-2.0 或 MIT）**全部可并入 GPL-3.0 应用**，只需保留各自版权声明与许可全文。
- 必须随分发保留的额外文件：ZXing 整份 LICENSE（含 jai-imageio 段）、ONNX Runtime 的 `ThirdPartyNotices.txt`、ncnn 的 `LICENSE.txt`、kit 那 5 个文件的头部来源注释。
- 不可取：PureLive（AGPL-3.0）。
- 暂不打包：Real-ESRGAN 权重、kit 的 WebView 资产（`app/src/main/assets/webview/*`）、未核对许可的 `lsplugin-apksign` 插件。

### 5.2 需要登记到 `docs/PROVENANCE.md` 的条目

1. KernelSU-Style-UI-Kit：来源 URL、commit/日期、根 LICENSE = GPL-3.0、无 NOTICE。
2. kit 内 5 个 Apache-2.0 文件（逐一列出第 3.2 节的完整路径）+ 各自上游出处（compose-miuix-ui 示例 / Kyant0/AndroidLiquidGlass）+ 当前状态「未修改」。
3. Kyant0/AndroidLiquidGlass（分支 kmp，Apache-2.0）与 miuix（Apache-2.0）作为 liquid/ 的上游依赖。
4. ncnn（BSD-3-Clause）、Practical-RIFE 代码与权重（均 MIT）、rife-ncnn-vulkan（MIT）、Real-ESRGAN 代码（BSD-3-Clause）、Real-ESRGAN-ncnn-vulkan（MIT）。
5. 计划依赖清单与许可：materialKolor（MIT）、Coil / OkHttp / Media3 / ZXing / haze / DataStore / WorkManager / Room / AndroidLiquidGlass（Apache-2.0）、ONNX Runtime（MIT + ThirdPartyNotices.txt）。
6. kit 现有依赖中已核对的：HiddenApiBypass（Apache-2.0）、commonmark-java（BSD-2-Clause）。
7. 「本项目未修改 kit 那 5 个文件」的核对方法与哈希（第 3.2 节），便于后续复核。

### 5.3 需要记录到 `docs/OPEN_QUESTIONS.md` 的条目

1. Real-ESRGAN 权重（*.pth / ncnn 转换权重）是否有独立授权？是否允许随 APK 再分发？（未回答前不打包）
2. Real-ESRGAN 训练数据（DIV2K / Flickr2K / OST）许可对权重再分发的影响。
3. kit WebView 资产（`markdown.js`、`markdown.css`、`template*.html`、`syntax_*.css`、`colors_*.css`、`suggested_changes.css`）的确切来源与许可（疑似 primer/github-syntax-dark 与 GitHub Android Markdown WebView 衍生）。
4. `org.lsposed.lsplugin.apksign` 插件的官方仓库与许可。
5. probe/kit-toolchain（150 文件）与上游 main（331 文件）的差异清单是否需要补齐并重新核对。
6. 是否需要新增项目级 `NOTICE` 文件（当前仓库无 NOTICE，Apache-2.0 组件的归属声明集中放在 `docs/PROVENANCE.md` 是否足够）。
7. FSF license-list 原文未能抓取，AGPL/GPL 兼容性表述需人工复核一次。
