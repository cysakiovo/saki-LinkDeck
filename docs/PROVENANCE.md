# 源码来源登记（PROVENANCE）

本项目 M0 骨架的 UI 与工程文件取自 **KernelSU-Style-UI-Kit**（上游仓库：<https://github.com/chenaizhang/KernelSU-Style-UI-Kit>）。

| 项目 | 内容 |
| --- | --- |
| 上游仓库 | <https://github.com/chenaizhang/KernelSU-Style-UI-Kit> |
| 取用快照 commit | `6fbf3d6b68440aa3881d59f1da617ff237f51042`（本仓库 `probe/kit-toolchain` 分支；提交信息：probe: 放入 KernelSU-Style-UI-Kit 原样工程验证 GitHub Actions 工具链） |
| 取用日期 | 2026-12-08 |
| 取用方式 | `git checkout probe/kit-toolchain -- app/ build.gradle.kts gradle.properties gradle/ settings.gradle.kts gradlew gradlew.bat sign.example.properties` |
| 取用文件数 | 146（现存 136，已删除 10） |
| 许可 | 整体 GPL-3.0；`ui/component/FloatingBottomBar.kt` 与 `ui/component/liquid/*.kt` 共 5 个文件在原文件头中另行声明 Apache-2.0 |
| 第三方许可汇总 | 见根目录 `THIRD_PARTY_NOTICES.md` 与 `docs/licenses-audit.md` |

## 修改约定

- 改包名（`com.example.kernelsustyleuikit` → `com.saki.linkdeck`）视为修改。
- 5 个 Apache-2.0 文件：在原文件头注释块末尾加一行 `// Modified by saki-LinkDeck, 2026-12-08: renamed package`。
- 其余取自 kit 的 `.kt` 文件（GPL-3.0）：在文件首行加同一行说明；`app/build.gradle.kts`、`build.gradle.kts`、`settings.gradle.kts` 与四份 `strings.xml` 也各加了说明行。
- 所有原文件头与版权声明原样保留，未删改。
- 阶段 2 模块化只移动文件所属模块，**Kotlin 包名保持不变**（`com.saki.linkdeck.ui.*`、`com.saki.linkdeck.data.repository`、`com.saki.linkdeck.permission`）；下表「本项目文件」列为模块化后的路径。
- 阶段 2 的 import 改写（`R` → `com.saki.linkdeck.core.ui.R`、`templateApp` → `com.saki.linkdeck.core.common.templateApp`、`BuildConfig` → `com.saki.linkdeck.core.common.BuildConfig`）也计为修改。

## 本项目新增文件（不来自 kit）

- `core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/MainDestinations.kt（底栏五项数据源）`
- `core/ui/src/main/java/com/saki/linkdeck/ui/screen/placeholder/PlaceholderScreen.kt（占位页）`
- `feature/me/src/main/java/com/saki/linkdeck/ui/screen/me/MeScreen.kt（我的页）`
- `core/common/src/main/java/com/saki/linkdeck/core/common/AppGlobals.kt（templateApp 全局）`
- `core/common/src/main/java/com/saki/linkdeck/core/common/BackInvokedCompat.kt（预测式返回开关）`
- `core/network/src/main/java/com/saki/linkdeck/core/network/HttpClient.kt（OkHttp 单例）`
- `core/theme/src/main/java/com/saki/linkdeck/core/theme/ThemeState.kt、GlassParams.kt、ThemeRepository.kt（ADR-004 占位）`
- `core/data/src/main/java/com/saki/linkdeck/data/theme/.gitkeep（M1 主题数据层占位包）`
- `feature/{video,files,live,tools,photo}/src/main/java/com/saki/linkdeck/feature/<x>/{<X>Screen.kt,<X>ViewModel.kt}（五个占位 Tab）`
- `11 个模块的 build.gradle.kts 与最小 AndroidManifest.xml`
- `app/src/main/res/resources.properties（内容同 kit 的 res/resources.properties，app 模块 generateLocaleConfig 需要）`
- `scripts/check-license-headers.sh、THIRD_PARTY_NOTICES.md`

## 已删除的上游文件（M0 阶段 2）

删除理由：与 KernelSU 模板强相关且不再被引用（首页模板卡片、更新检查、首页搜索）。对应测试源一并删除。

- `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/home/HomePermissionCardTest.kt`
- `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUpdateCardTest.kt`
- `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeMaterial.kt`
- `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeMiuix.kt`
- `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeScreen.kt`
- `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUiState.kt`
- `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUtils.kt`
- `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/HomeViewModel.kt`
- `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/SearchViewModelHelper.kt`
- `app/src/test/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUiStateTest.kt`

## 取用文件清单

| 上游文件 | 本项目文件 | 所在模块 | 许可 | 是否修改 | 改动说明 |
| --- | --- | --- | --- | --- | --- |
| `app/.gitignore` | `app/.gitignore` | `app` | GPL-3.0 | 否 |  |
| `app/build.gradle.kts` | `app/build.gradle.kts` | `app` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff |
| `app/proguard-rules.pro` | `app/proguard-rules.pro` | `app` | GPL-3.0 | 否 |  |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/data/repository/SettingsDefaultsTest.kt` | `core/data/src/androidTest/java/com/saki/linkdeck/data/repository/SettingsDefaultsTest.kt` | `core/data` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/permission/TemplateConfigurationTest.kt` | `feature/me/src/androidTest/java/com/saki/linkdeck/permission/TemplateConfigurationTest.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/component/markdown/GithubMarkdownTest.kt` | `core/ui/src/androidTest/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdownTest.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/home/HomePermissionCardTest.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUpdateCardTest.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/permission/PermissionHeaderTest.kt` | `feature/me/src/androidTest/java/com/saki/linkdeck/ui/screen/permission/PermissionHeaderTest.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/util/DeviceNameHelperTest.kt` | `core/common/src/test/java/com/saki/linkdeck/ui/util/DeviceNameHelperTest.kt` | `core/common` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明；同名文件多处，见路径 |
| `app/src/main/AndroidManifest.xml` | `app/src/main/AndroidManifest.xml` | `app` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/colors_dark.css` | `core/ui/src/main/assets/webview/colors_dark.css` | `core/ui` | GPL-3.0 | 否 | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/colors_dark.css`（main，目录最后修改 bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf）；与上游 main 逐字节一致（本地 sha256 3011ea086853d1f1…，5591 B；上游 git blob 35581fad1add） |
| `app/src/main/assets/webview/colors_light.css` | `core/ui/src/main/assets/webview/colors_light.css` | `core/ui` | GPL-3.0 | 否 | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/colors_light.css`（main，目录最后修改 bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf）；与上游 main 逐字节一致（本地 sha256 ee6f4ef8b277a111…，5499 B；上游 git blob 4f4998e62e24） |
| `app/src/main/assets/webview/font.css` | `core/ui/src/main/assets/webview/font.css` | `core/ui` | GPL-3.0 | 否 | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/font.css`（main，目录最后修改 bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf）；与上游 main 逐字节一致（本地 sha256 94677eb4f7a3f634…，62 B；上游 git blob 517b57aa4a16） |
| `app/src/main/assets/webview/markdown.css` | `core/ui/src/main/assets/webview/markdown.css` | `core/ui` | GPL-3.0 | 否 | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/markdown.css`（main，目录最后修改 bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf）；与上游 main 逐字节一致（本地 sha256 fdaefa13db966e4b…，16202 B；上游 git blob 82585326aef1） |
| `app/src/main/assets/webview/markdown.js` | `core/ui/src/main/assets/webview/markdown.js` | `core/ui` | GPL-3.0 | 是（相对真实上游） | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/markdown.js`（main）；kit 修改版：本地 12070 B / 上游 11936 B，kit 把硬编码 "Commit" 改为读 document.documentElement.getAttribute('data-commit-label')；上游最后修改 e50e3b06（2026-04-24）；本地 sha256 1a09148235ae90ed… |
| `app/src/main/assets/webview/suggested_changes.css` | `core/ui/src/main/assets/webview/suggested_changes.css` | `core/ui` | GPL-3.0 | 否 | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/suggested_changes.css`（main，目录最后修改 bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf）；与上游 main 逐字节一致（本地 sha256 5df54d75e8020bc0…，2598 B；上游 git blob 57c96b7fc307） |
| `app/src/main/assets/webview/syntax_dark.css` | `core/ui/src/main/assets/webview/syntax_dark.css` | `core/ui` | GPL-3.0 | 否 | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/syntax_dark.css`（main，目录最后修改 bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf）；与上游 main 逐字节一致（本地 sha256 c707896f34f8947e…，3112 B；上游 git blob 5fe195d7e96a） |
| `app/src/main/assets/webview/syntax_light.css` | `core/ui/src/main/assets/webview/syntax_light.css` | `core/ui` | GPL-3.0 | 否 | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/syntax_light.css`（main，目录最后修改 bb5f9faaa846b7beb833d3f5303cff7ac2aaedcf）；与上游 main 逐字节一致（本地 sha256 c81425ad87111071…，3115 B；上游 git blob 72776665215e） |
| `app/src/main/assets/webview/template.html` | `core/ui/src/main/assets/webview/template.html` | `core/ui` | GPL-3.0 | 是（相对真实上游） | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/template.html`（main）；kit 修改版：本地 916 B / 上游 908 B，kit 在 html 标签加 data-commit-label="@commit_label@" 并删掉内联 <style>@style@</style>；上游最后修改 16d2f389（2026-07-13 "manager: move inline styles out of markdown-body"）；本地 sha256 7d6e61250fe2cbdb… |
| `app/src/main/assets/webview/template_dark.html` | `core/ui/src/main/assets/webview/template_dark.html` | `core/ui` | GPL-3.0 | 是（相对真实上游） | 真实上游 tiann/KernelSU `manager/app/src/main/assets/webview/template_dark.html`（main）；kit 修改版：本地 913 B / 上游 905 B，kit 在 html 标签加 data-commit-label="@commit_label@" 并删掉内联 <style>@style@</style>；上游最后修改 16d2f389（2026-07-13 "manager: move inline styles out of markdown-body"）；本地 sha256 8c2749a9d711950f… |
| `app/src/main/java/com/example/kernelsustyleuikit/TemplateApplication.kt` | `app/src/main/java/com/saki/linkdeck/TemplateApplication.kt` | `app` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/data/repository/SettingsRepository.kt` | `core/data/src/main/java/com/saki/linkdeck/data/repository/SettingsRepository.kt` | `core/data` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/data/repository/SettingsRepositoryImpl.kt` | `core/data/src/main/java/com/saki/linkdeck/data/repository/SettingsRepositoryImpl.kt` | `core/data` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/permission/PermissionManager.kt` | `core/common/src/main/java/com/saki/linkdeck/permission/PermissionManager.kt` | `core/common` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/permission/PermissionState.kt` | `core/common/src/main/java/com/saki/linkdeck/permission/PermissionState.kt` | `core/common` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/MainActivity.kt` | `app/src/main/java/com/saki/linkdeck/ui/MainActivity.kt` | `app` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/UiMode.kt` | `core/common/src/main/java/com/saki/linkdeck/ui/UiMode.kt` | `core/common` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/FloatingBottomBar.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/FloatingBottomBar.kt` | `core/ui` | Apache-2.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/KeyEventBlocker.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/KeyEventBlocker.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/MenuPositionProvider.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/MenuPositionProvider.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/ObserveAsEvents.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/ObserveAsEvents.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/ScrollToTop.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/ScrollToTop.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/SearchStatus.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/SearchStatus.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/WarningLevel.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/WarningLevel.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/BottomBar.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/BottomBar.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/BottomBarMaterial.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/BottomBarMaterial.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/BottomBarMiuix.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/BottomBarMiuix.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/NavigationRailMaterial.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/NavigationRailMaterial.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/NavigationRailMiuix.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/NavigationRailMiuix.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/dialog/Dialog.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/dialog/Dialog.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/dialog/DialogMaterial.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/dialog/DialogMaterial.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/dialog/DialogMiuix.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/dialog/DialogMiuix.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/filter/BaseFieldFilter.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/filter/BaseFieldFilter.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/filter/FilterNumber.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/filter/FilterNumber.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/CombinedBackdrop.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/CombinedBackdrop.kt` | `core/ui` | Apache-2.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/InnerShadow.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/InnerShadow.kt` | `core/ui` | Apache-2.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/Lens.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/Lens.kt` | `core/ui` | Apache-2.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/Vibrancy.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/liquid/Vibrancy.kt` | `core/ui` | Apache-2.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/markdown/GithubMarkdown.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/markdown/MarkdownContent.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/MarkdownContent.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/ExpressiveScaffold.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/ExpressiveScaffold.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/ExpressiveSwitch.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/ExpressiveSwitch.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SearchBar.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/SearchBar.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SegmentedList.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/SegmentedList.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SendLogBottomSheet.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/SendLogBottomSheet.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SettingsItem.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/SettingsItem.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SnackBar.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/SnackBar.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/TonalCard.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/TonalCard.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/TopBarBackButton.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/material/TopBarBackButton.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/DropdownItem.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/DropdownItem.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/EditText.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/EditText.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/ScaleDialog.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/ScaleDialog.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/SendLogDialog.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/SendLogDialog.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/SuperEditArrow.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/SuperEditArrow.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/SuperSearchBar.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/SuperSearchBar.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/WarningCard.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/WarningCard.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/animation/DampedDragAnimation.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/animation/DampedDragAnimation.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/animation/InteractiveHighlight.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/animation/InteractiveHighlight.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectBackground.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectBackground.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectConfig.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectConfig.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectModifier.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectModifier.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectPainter.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectPainter.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/ColorBlendToken.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/ColorBlendToken.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/DeviceType.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/DeviceType.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/OS3BgFrag.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/OS3BgFrag.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/modifier/DragGestureInspector.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/component/miuix/modifier/DragGestureInspector.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/navigation3/DeepLinkResolver.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/navigation3/DeepLinkResolver.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/navigation3/Navigator.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/navigation3/Navigator.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/navigation3/Routes.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/navigation3/Routes.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutMaterial.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutMaterial.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutMiuix.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutMiuix.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutScreen.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutScreen.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutUiState.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutUiState.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutUtils.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutUtils.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteScreen.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteScreen.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteScreenMaterial.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteScreenMaterial.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteScreenMiuix.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteScreenMiuix.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteUiState.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteUiState.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeMaterial.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeMiuix.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeScreen.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUiState.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUtils.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/permission/PermissionScreen.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/permission/PermissionScreen.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsMaterial.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsMaterial.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsMiuix.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsMiuix.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsScreen.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsScreen.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsUiState.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsUiState.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/Colors.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/theme/Colors.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明；同名文件多处，见路径 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/MaterialTheme.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/theme/MaterialTheme.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/MiuixTheme.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/theme/MiuixTheme.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/Theme.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/theme/Theme.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/BlurExt.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/util/BlurExt.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/Colors.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/util/Colors.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明；同名文件多处，见路径 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/DeferredContent.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/util/DeferredContent.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/DeviceNameHelper.kt` | `core/common/src/main/java/com/saki/linkdeck/ui/util/DeviceNameHelper.kt` | `core/common` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/Downloader.kt` | `core/network/src/main/java/com/saki/linkdeck/ui/util/Downloader.kt` | `core/network` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/LatestVersionInfo.kt` | `core/network/src/main/java/com/saki/linkdeck/ui/util/LatestVersionInfo.kt` | `core/network` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/LogEvent.kt` | `core/ui/src/main/java/com/saki/linkdeck/ui/util/LogEvent.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/Network.kt` | `core/network/src/main/java/com/saki/linkdeck/ui/util/Network.kt` | `core/network` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/OemHelper.kt` | `core/common/src/main/java/com/saki/linkdeck/ui/util/OemHelper.kt` | `core/common` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/HomeViewModel.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/MainActivityUiState.kt` | `app/src/main/java/com/saki/linkdeck/ui/viewmodel/MainActivityUiState.kt` | `app` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/MainActivityViewModel.kt` | `app/src/main/java/com/saki/linkdeck/ui/viewmodel/MainActivityViewModel.kt` | `app` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/SearchViewModelHelper.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/SettingsViewModel.kt` | `feature/me/src/main/java/com/saki/linkdeck/ui/viewmodel/SettingsViewModel.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | `core/ui/src/main/res/drawable/ic_launcher_foreground.xml` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` | `core/ui/src/main/res/drawable/ic_launcher_monochrome.xml` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/res/mipmap-anydpi/ic_launcher.xml` | `core/ui/src/main/res/mipmap-anydpi/ic_launcher.xml` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/res/resources.properties` | `app/src/main/res/resources.properties` | `app` | GPL-3.0 | 否 |  |
| `app/src/main/res/values-night/themes.xml` | `core/ui/src/main/res/values-night/themes.xml` | `core/ui` | GPL-3.0 | 否 | 同名文件多处，见路径 |
| `app/src/main/res/values-zh-rCN/strings.xml` | `core/ui/src/main/res/values-zh-rCN/strings.xml` | `core/ui` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff；同名文件多处，见路径 |
| `app/src/main/res/values-zh-rHK/strings.xml` | `core/ui/src/main/res/values-zh-rHK/strings.xml` | `core/ui` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff；同名文件多处，见路径 |
| `app/src/main/res/values-zh-rTW/strings.xml` | `core/ui/src/main/res/values-zh-rTW/strings.xml` | `core/ui` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff；同名文件多处，见路径 |
| `app/src/main/res/values/colors.xml` | `core/ui/src/main/res/values/colors.xml` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/res/values/strings.xml` | `core/ui/src/main/res/values/strings.xml` | `core/ui` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff；同名文件多处，见路径 |
| `app/src/main/res/values/themes.xml` | `core/ui/src/main/res/values/themes.xml` | `core/ui` | GPL-3.0 | 否 | 同名文件多处，见路径 |
| `app/src/main/res/xml/backup_rules.xml` | `core/ui/src/main/res/xml/backup_rules.xml` | `core/ui` | GPL-3.0 | 是 | 2026-12-08 新增 `files/downloads/{tasks,parts}` 排除（M3 任务 JSON 含 Mega 分享/节点密钥；分片可重建），见 OPEN_QUESTIONS Q59 |
| `app/src/main/res/xml/data_extraction_rules.xml` | `core/ui/src/main/res/xml/data_extraction_rules.xml` | `core/ui` | GPL-3.0 | 是 | 2026-12-08 同上，`cloud-backup` 与 `device-transfer` 都加了排除 |
| `app/src/main/res/xml/filepaths.xml` | `core/ui/src/main/res/xml/filepaths.xml` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/res/xml/network_security_config.xml` | `core/ui/src/main/res/xml/network_security_config.xml` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/test/java/com/example/kernelsustyleuikit/resources/PublishedTranslationsTest.kt` | `core/ui/src/test/java/com/saki/linkdeck/resources/PublishedTranslationsTest.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/navigation3/NavigatorTest.kt` | `core/ui/src/test/java/com/saki/linkdeck/ui/navigation3/NavigatorTest.kt` | `core/ui` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUiStateTest.kt` | （已删除） | - | GPL-3.0 | - | removed |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/util/DeviceNameHelperTest.kt` | `core/common/src/test/java/com/saki/linkdeck/ui/util/DeviceNameHelperTest.kt` | `core/common` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明；同名文件多处，见路径 |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/viewmodel/SettingsViewModelTest.kt` | `feature/me/src/test/java/com/saki/linkdeck/ui/viewmodel/SettingsViewModelTest.kt` | `feature/me` | GPL-3.0 | 是 | 改包名（com.example.kernelsustyleuikit -> com.saki.linkdeck）+ 文件头修改说明 |
| `build.gradle.kts` | `build.gradle.kts` | `build.gradle.kts` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff |
| `gradle.properties` | `gradle.properties` | `gradle.properties` | GPL-3.0 | 否 |  |
| `gradle/libs.versions.toml` | `gradle/libs.versions.toml` | `gradle` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff |
| `gradle/wrapper/gradle-wrapper.jar` | `gradle/wrapper/gradle-wrapper.jar` | `gradle` | GPL-3.0 | 否 |  |
| `gradle/wrapper/gradle-wrapper.properties` | `gradle/wrapper/gradle-wrapper.properties` | `gradle` | GPL-3.0 | 否 |  |
| `gradlew` | `gradlew` | `gradlew` | GPL-3.0 | 否 |  |
| `gradlew.bat` | `gradlew.bat` | `gradlew.bat` | GPL-3.0 | 否 |  |
| `settings.gradle.kts` | `settings.gradle.kts` | `settings.gradle.kts` | GPL-3.0 | 是 | 阶段 1/2 调整，见 git diff |
| `sign.example.properties` | `sign.example.properties` | `sign.example.properties` | GPL-3.0 | 否 |  |

## M5.5 修图 Tab（feature/photo）复制文件台账

| 项目 | 内容 |
| --- | --- |
| 上游仓库 | https://github.com/T8RIN/ImageToolbox |
| 取用快照 commit | 665b25bf7801cca57291e3be2ff9dcf7d3c6ceaf |
| 取用日期 | 2026-12-08 |
| 取用范围 | lib/cropper 34 个 .kt + lib/gesture 3 个 .kt（未取用 feature/crop、res/、assets/、模型与字体） |
| 许可 | Apache-2.0，全文见 third_party/licenses/Apache-2.0.txt（sha256 c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4，11357 B） |
| NOTICE 检查日期 | 2026-12-08（上游仓库根目录无 NOTICE 文件） |
| 修改声明 | 每个文件在原 19 行 Apache 文件头之后追加一行 // Modified by saki-LinkDeck, 2026-12-08: ... |

| 上游文件 | 本项目文件 | 所在模块 | 许可 | 是否修改 | 改动说明 | 上游 sha256 | 本项目 sha256 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| lib/cropper/src/main/java/com/t8rin/cropper/CropModifier.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/CropModifier.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop；手势 import 改为 com.saki.linkdeck.photo.gesture | c242719d4f00981e7b0a66e21e4e6ed8beb44366bc58d0b901cd07f892b88a74 | 4f27408af97dd73657fe25ea3b7a48390a679bdba266fb6423d7e57a2487faf3 |
| lib/cropper/src/main/java/com/t8rin/cropper/ImageCropper.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/ImageCropper.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | f71bce11e221a251445cfb4dc8a139327520d3f74a11133db40986a6a64d0f8b | e3dd6d77e774a2a797087d6949dfe4e3c6a2f11af6a4b539a5f4adc50fe60373 |
| lib/cropper/src/main/java/com/t8rin/cropper/ImageCropperState.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/ImageCropperState.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop；新增 normalizedCropRect() 只读访问器 | ed87791cac025725e0a356ece2cc9cb8b5c006c45a1b486e563afb9b1067ac81 | da99b12dcd7bb1177043c150ee0958aad2df05ee30af69799c4cc898f1455597 |
| lib/cropper/src/main/java/com/t8rin/cropper/TouchRegion.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/TouchRegion.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 3d7d61a1dd7c6d113ed927e7e7221450791f77643442bcaf4c9ffd2ba6a80a9a | e66b5bbd1dcdfe3a3cc9081873cd23d50f6f7836dd06c123618fab2e830fe550 |
| lib/cropper/src/main/java/com/t8rin/cropper/crop/CropAgent.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/crop/CropAgent.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop；移除 coil3 依赖，loadBitmap 改用本项目 SafeBitmapDecoder；EXIF 改用 androidx.exifinterface | 34bd492c8bc4bc72139eef5b80039197f8fc13eea4438dd2f8493ca9fa206e68 | fcc11155ad1f65faba114ca0ac4067e50edd28dc4fabc5347081855b62c21375 |
| lib/cropper/src/main/java/com/t8rin/cropper/draw/ImageDrawCanvas.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/draw/ImageDrawCanvas.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | edf81279a88455a2d1d27e21b6b4011faefbd0f2b9ea112ca9fa49d42d328c3e | 9498a1ba16e763dceea4dbc4f365f1633da4e24274cb088a515c537f2c8d37d2 |
| lib/cropper/src/main/java/com/t8rin/cropper/draw/Overlay.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/draw/Overlay.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop；compositeOverSafe 改为 Compose 自带 compositeOver，移除 core:resources 依赖 | b28b420ff04ecbb3d74a4f2fcb1431d8599dc7163b2516da9fde40ff0bca64d0 | 4ecb6570ad3bd9cacf14401bbc43ab1753c5e5721789bb20af38f41a3af01184 |
| lib/cropper/src/main/java/com/t8rin/cropper/image/ImageScope.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/image/ImageScope.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 59cf326ca587dab1c2360ed6ecf73bccd312eb6acdf19b3bae6f4e7481a94435 | e1c19bd41c35def8bf68ef416333124cd11a85766d0d3ede52cbfd4ce488b37b |
| lib/cropper/src/main/java/com/t8rin/cropper/image/ImageWithConstraints.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/image/ImageWithConstraints.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 03a8aeb3bbba6b4aafba9b0f91481e7c093554c13f0fd8292827fd50c5fc7531 | 1390c16da4d6548d8236e9dd68de788c580bb0a7eeb71ec04537fc674255fcfc |
| lib/cropper/src/main/java/com/t8rin/cropper/model/AspectRatios.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/AspectRatios.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 084b2936ebef254c73d6507c08c33de6d2225f32233c6974c55b67af6f14803b | e20c55ab27439bb7e0d9c16f23ffd31750b1a70c97c48b0dff457558d4415818 |
| lib/cropper/src/main/java/com/t8rin/cropper/model/CropAspectRatio.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/CropAspectRatio.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 2b6d46170633d273e2760fd4bcf8ccd8e89abe1606fbf60e41542a67ba25daa8 | 95cad958f41455a58672cf6ffaeb987881c6deee53c8971042d86bb15b242763 |
| lib/cropper/src/main/java/com/t8rin/cropper/model/CropData.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/CropData.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 84f32748780a6e9f511e1165854b1dcc1bde021ac6bba63ba4bb7b751e612371 | e1a2cd6b326bf643d89a2dd11dd40f3422eaa1805f5f9590e35895ac4a0139ce |
| lib/cropper/src/main/java/com/t8rin/cropper/model/CropOutline.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/CropOutline.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 2da88032978489e797796cdf26fca408da052dabcfcca460440403a10740ea05 | ff9bcbf7e2bf151d789396984976b2d82027d561af17f8e94e7f7037f8a8028e |
| lib/cropper/src/main/java/com/t8rin/cropper/model/CropOutlineContainer.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/CropOutlineContainer.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 36b71f08cd36a8c11a4d90a2797f0a9e55110d4b3f9eebec322500de760a382d | cab7ca2a003972948f9edf04991872ffd1a386e744fcd838ceb04583200029be |
| lib/cropper/src/main/java/com/t8rin/cropper/model/CropOutlineProperties.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/CropOutlineProperties.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 8939cb0ad58e0ccdfd1bfd1e0764de4682cfb9bfb58888dcefd8fb6f39dea854 | 86667320b7b4ebe9512cf3607650bcb5e6453f8447c9fa9de486d7430957c42d |
| lib/cropper/src/main/java/com/t8rin/cropper/model/OutlineType.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/model/OutlineType.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 15151bf8414b0a4c5fd1c888dc829a658ceab66536f703ca56a562b268039e70 | 8a5847b11c0d724fa83825af3a1c432cbfdede2c655ee011e1dbb3862c91324e |
| lib/cropper/src/main/java/com/t8rin/cropper/settings/CropDefaults.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/settings/CropDefaults.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | e9d450e0fc7ef6ea3e0dbb7c58bf836d9de70774fb9f560be6a5683a8efd08ec | f13ab49a64c8af88576ffb9ac93b1e0e83454018923c2860d9cd5e197d7a7d4a |
| lib/cropper/src/main/java/com/t8rin/cropper/settings/CropType.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/settings/CropType.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 0fd6599b196e9b87517ae2f0b9d06b0427e0336b65da77d1b8503bedc80d399e | a443dc5dc6cd81b7d865d6605254527c1440ad6efe9f9602b8f40978bd8c1d84 |
| lib/cropper/src/main/java/com/t8rin/cropper/settings/Paths.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/settings/Paths.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | a77fe42fac0175e9f4e603839179360aeb1d87b942032050f7204d0a8fc081c9 | 3a18aa4f89c7f9a65c9ef37333ec9e810ed36a81cd9b06d804788ca04f4477df |
| lib/cropper/src/main/java/com/t8rin/cropper/state/CropState.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/state/CropState.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | e1eccbc50f9c9f302da235207f25c5cc5e500fea64f97cb42846af249d98f314 | c0d1540f5d82d3b2850683c40c0164d201849ccdddd96b2df62472c7ed7db9d2 |
| lib/cropper/src/main/java/com/t8rin/cropper/state/CropStateImpl.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/state/CropStateImpl.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | ea0f0883049eea1c396cdb7bfc07d226cee77c8c60670ccdd832a745fb479192 | ad45f48354d8e4d0e63cdc4fece82e6edf793f7d81d2a5a2ef0de15107f2f566 |
| lib/cropper/src/main/java/com/t8rin/cropper/state/DynamicCropState.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/state/DynamicCropState.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 470ead068255e4a3a328a1c177a5145e382fd2b55e341241a6fee70f56fa9eb3 | 0828f56624f20a2a4119c8d5e92e426507787f51088d0ae27bd72844b1a0b6d2 |
| lib/cropper/src/main/java/com/t8rin/cropper/state/StaticCropState.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/state/StaticCropState.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | b6e8eec67ce405c5e854926c4a2a48215fdc25878a78233d4f35954f8c9fd4bb | 11f45a22841ce739679f50fb119419d43983d9f6b75c5b155dd020243303c286 |
| lib/cropper/src/main/java/com/t8rin/cropper/state/TransformState.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/state/TransformState.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 657983c3146ce893f47b1e8a2478339dd4c2234701868c7cab5f2886751d9c32 | e2c0f72b762d62fb18857b318328320fb247195f925316eee02b0bb52710068b |
| lib/cropper/src/main/java/com/t8rin/cropper/util/DimensionUtil.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/DimensionUtil.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 56727520f947c64f9271e108d27eac5197d12ed1b7b033b0c19d4a552103db3b | 3d63588fe3372c28852250ef771abe5d1f4d4d09230f117a9df7e9f11b4eb57a |
| lib/cropper/src/main/java/com/t8rin/cropper/util/DrawScopeUtils.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/DrawScopeUtils.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | b1cf7c7aa3e210aca6c548b51d5f054e7f2881430505e292e12348896c059b50 | 5630d27d28c7c80fdc4eac6651057aab3c28d75fc10d62059a3472aea252d568 |
| lib/cropper/src/main/java/com/t8rin/cropper/util/ImageContentScaleUtil.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/ImageContentScaleUtil.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 5985a197273838b3e84eb2cc38ac86b3455e1cb8aaf86197c48de7189355baea | 17767d3e582ec1aa9b7d74abfd0498ef4c2a6fd6917cb4c88dee6a7381e5ed93 |
| lib/cropper/src/main/java/com/t8rin/cropper/util/OffsetUtil.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/OffsetUtil.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | c744e2fb4e71eabeffcf1d8e0063473e6f2175c6f9938ec786e4d53e74af5dc8 | b3cac757c97da9482be8d0e986c15ed8a843ebe3cabc1131ddf617545f636578 |
| lib/cropper/src/main/java/com/t8rin/cropper/util/ShapeUtils.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/ShapeUtils.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 53b43d9d00100985e65a7273be94acafa1c5376a80efbb39982a8449f05f00e2 | 278c1d8f954401fb78db11c1443e16b9b826005bfc3ea4498d8364de68f11a2a |
| lib/cropper/src/main/java/com/t8rin/cropper/util/ZoomLevel.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/ZoomLevel.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 7ba0a9d9ac7f1389444e397378b62cf0b415f1b5db2cbdc2a7aee2ef5501d3eb | b7afa18a2a7f1c777803e025183b9d4ebe345d927112ee40218053fe54b825e8 |
| lib/cropper/src/main/java/com/t8rin/cropper/util/ZoomUtil.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/util/ZoomUtil.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 89ffc650f94d44984ef8673f77735dd0c1ac12648c5e5ea6625060d7c4251867 | 7305b2144a7ce7ce5cae39dbfe1efcd1df8900d39b41aff47b084a8f18d1efd7 |
| lib/cropper/src/main/java/com/t8rin/cropper/widget/AspectRatioSlectionCard.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/widget/AspectRatioSlectionCard.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 9eb00ebe3dc14ab1c3f0094bd370c5140cdd74faf120ac0e65f0f53ad461090b | 091d19c0ea74457135f83a22ef57812847c052804dc1a72c355a13fb6f41146d |
| lib/cropper/src/main/java/com/t8rin/cropper/widget/CropFrameDisplayCard.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/widget/CropFrameDisplayCard.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop；图标改为 androidx.compose.material.icons，移除 core:resources 依赖 | 9b50c0ae91cbce565e37ec6db305d90b66384ac88f257843cb278309f5f2e68b | 548432c2b9a2ab0525455429626453a9071fba4c1b505dc281b3a7171d785d45 |
| lib/cropper/src/main/java/com/t8rin/cropper/widget/GridImageLayout.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/crop/widget/GridImageLayout.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.cropper -> com.saki.linkdeck.photo.crop | 92d371f5bf6d49415c5b9b4296e1580cdf10f665ec32070cb4e52ecfe5723bf2 | 7f328a7dccffdc14907c232dc5ba2ed5a4388364624a969d3699e71722d652ea |
| lib/gesture/src/main/java/com/t8rin/gesture/AwaitPointerMotionEvent.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/gesture/AwaitPointerMotionEvent.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.gesture -> com.saki.linkdeck.photo.gesture | 191254cd3601eb4bd7d78f7e3cf089a3b825d88c3741a741bdac53052320378c | c8c57a957b577c8c235c0d993c05aa33988bfb0cdcd6ab742b24a16902657287 |
| lib/gesture/src/main/java/com/t8rin/gesture/PointerMotionModifier.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/gesture/PointerMotionModifier.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.gesture -> com.saki.linkdeck.photo.gesture | 9c3833ae0251748a44d4c9a38b8ea908897b61cbf82429f86584d566a68406f3 | b0c3240175e7f53c0dc3b4e7d81c0aefafaed96f92d6ecbab46ced25b15aace4 |
| lib/gesture/src/main/java/com/t8rin/gesture/TransformGesture.kt | feature/photo/src/main/java/com/saki/linkdeck/photo/gesture/TransformGesture.kt | feature/photo | Apache-2.0 | 是 | 包名 com.t8rin.gesture -> com.saki.linkdeck.photo.gesture | de24d0d28794a1aea2beaf30c40353d4cf038697deb47ccbb4aa0931d4557e7a | 91a00bea54737a788189b3cc4af37843c9f45b939e090769ddf59bde937fd24e |


## M5 工具 Tab（feature/tools 与 native/enhance）来源登记

| 项目 | 内容 |
| --- | --- |
| 上游来源（用户自有项目） | /root/app开发/saki-videocut 的 `app/src/main/java/com/saki/videocut/enhance/` 与 `app/src/main/cpp/`（原生部分经 origin/probe/ncnn-toolchain 迁入） |
| 取用日期 | 2026-12-08 |
| 许可 | 本项目 GPL-3.0-only；引入的第三方组件见 M5.3 |
| 实现说明 | docs/ADR-tools-native-implementation.md |

### M5.1 移植自用户自有项目 saki-videocut 的 Kotlin 文件

| 本项目文件 | 上游来源 | 是否修改 | 许可 | 修改说明 |
| --- | --- | --- | --- | --- |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceTypes.kt` | `app/src/main/java/com/saki/videocut/enhance/EnhanceTypes.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；无其它改动 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceTuning.kt` | `app/src/main/java/com/saki/videocut/enhance/EnhanceTuning.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；无其它改动 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceConcurrency.kt` | `app/src/main/java/com/saki/videocut/enhance/EnhanceConcurrency.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；R 改用本模块；R.string.vm_bench_reject_enhance_running / vm_bench_reject_task_active 改为 R.string.enhance_reject_running / enhance_reject_task_active |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceWakeLock.kt` | `app/src/main/java/com/saki/videocut/enhance/EnhanceWakeLock.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；无其它改动 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceGuard.kt` | `app/src/main/java/com/saki/videocut/enhance/EnhanceGuard.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；无其它改动 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/ForegroundTypes.kt` | `app/src/main/java/com/saki/videocut/enhance/ForegroundTypes.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；无其它改动 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/PixelConvert.kt` | `app/src/main/java/com/saki/videocut/enhance/PixelConvert.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；EnhanceException 改从 :native:enhance 导入 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/SceneDetector.kt` | `app/src/main/java/com/saki/videocut/enhance/SceneDetector.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；EnhanceException 改从 :native:enhance 导入 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/VideoDecoder.kt` | `app/src/main/java/com/saki/videocut/enhance/VideoDecoder.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；EnhanceException 改从 :native:enhance 导入 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/VideoEncoder.kt` | `app/src/main/java/com/saki/videocut/enhance/VideoEncoder.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；EnhanceException 改从 :native:enhance 导入 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhancePipelineImpl.kt` | `app/src/main/java/com/saki/videocut/enhance/EnhancePipelineImpl.kt` | 是 | GPL-3.0-only | 首行加 Modified by 标记；package 改为 com.saki.linkdeck.feature.tools.enhance；LocalStore 改为 EnhanceFiles；ModelInstaller 改为 ModelStore；EnhanceNative 与 EnhanceException 改从 :native:enhance 导入；文案「请重新安装模型」改为「请先下载模型」 |

### M5.2 本项目新增文件（不来自任何上游）

- `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/ToolsScreen.kt`（重写占位）、`feature/tools/src/main/java/com/saki/linkdeck/feature/tools/ToolsViewModel.kt`（重写占位）、`feature/tools/src/main/java/com/saki/linkdeck/feature/tools/ToolsAppContext.kt`
- `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/provider/EnhanceToolProvider.kt`
- `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceFiles.kt`、`ModelStore.kt`、`ModelCatalog.kt`、`ModelDownloader.kt`、`ImageUpscaler.kt`、`EnhanceTask.kt`、`InputFiles.kt`、`EnhanceService.kt`
- `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/ui/EnhanceScreen.kt`、`ModelScreen.kt`、`EnhanceTasksScreen.kt`
- `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/save/MediaStoreSaver.kt`
- `native/enhance/src/main/java/com/saki/linkdeck/enhance/EnhanceNative.kt`、`EnhanceException.kt`
- 资源与清单：`feature/tools/src/main/assets/enhance_models.json`、`feature/tools/src/main/res/values/strings.xml`、`feature/tools/src/main/resources/META-INF/services/com.saki.linkdeck.feature.tools.registry.ToolProvider`、`feature/tools/src/main/AndroidManifest.xml`
- 原生源码（移植自旧项目 `app/src/main/cpp/`，改动：首行标记、JNI 符号 `Java_com_saki_videocut_enhance_EnhanceNative_*` 改为 `Java_com_saki_linkdeck_enhance_EnhanceNative_*`、CMake 加 16 KB 页对齐链接参数）：`native/enhance/src/main/cpp/` 下的 `CMakeLists.txt`、`gen_shader_header.cmake`、`enhance_core.h`、`enhance_core.cpp`、`enhance_jni.cpp`、`enhance_log.h`、`realesrgan.h`、`realesrgan.cpp`、`libcxx_hash_memory_shim.cpp`、`enhance_host_test.cpp`、`enhance_golden_test.cpp`
- `scripts/verify-so-alignment.sh`
- Slice 2（2026-12-08）：`feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceBudget.kt`、`EnhanceSettings.kt`、`feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/ui/EnhanceSettingsScreen.kt`

### M5.3 引入的第三方原生组件

| 上游组件 | 本项目落点 | 许可 | 是否修改 | 备注 |
| --- | --- | --- | --- | --- |
| ncnn 20261020（预编译静态库与头文件，取自 `ncnn-20261020-android-vulkan.zip`） | `native/enhance/src/main/cpp/third_party/ncnn/` | BSD-3-Clause | 否 | LICENSE.txt 随源码保留 |
| glslang（随 ncnn 发行包） | `native/enhance/src/main/cpp/third_party/glslang-LICENSE.txt` 与 `third_party/ncnn/arm64-v8a/lib/libglslang*.a`、`include/glslang` | BSD-3-Clause 主体 / BSD-2-Clause / MIT / Apache-2.0 混合 | 否 | 许可说明见 glslang-LICENSE.txt |
| SPIRV-Tools（随 ncnn 发行包） | `native/enhance/src/main/cpp/third_party/ncnn/arm64-v8a/lib/libSPIRV.a` | Apache-2.0 | 否 | 仅占位桩 |
| rife-ncnn-vulkan | `native/enhance/src/main/cpp/third_party/rife-ncnn-vulkan/` | MIT | 是 | `rife.cpp` 与 `warp.cpp` 两处改动，见 THIRD_PARTY_NOTICES.md §6 |
| Real-ESRGAN-ncnn-vulkan | 无（仅参考分块思路） | MIT | 否 | 未复制代码 |
| Practical-RIFE 权重 `rife-v4.6` | 按需下载到 `context.filesDir/models/rife-v4.6/` | MIT | 否 | 不随 APK 分发 |
| Real-ESRGAN 权重 `realesr-general-x4v3` | 按需下载到 `context.filesDir/models/realesr-general-x4v3/` | 未核对（NOASSERTION） | 否 | 不随 APK 分发；见 docs/OPEN_QUESTIONS.md Q26 |
## M5 媒体工具（feature/tools/media）来源登记

- 登记日期：2026-12-08；分支 m5-media。
- 本模块全部 Kotlin 源码为项目自研，未取自任何上游仓库，未复制旧项目 /root/app开发/saki-videocut 的代码；因此本节不产生逐文件取用登记。
- 处理逻辑参考（只参考、未复制）：旧项目 saki-videocut 的裁剪 / 调色 / 变速 / 水印 / 拼接 / 导出路径划分思路。
- 实现依据：AndroidX Media3 1.11.1 公开 API（Apache-2.0），仅通过 Maven 二进制依赖引入。

| 组件 | 版本 | 许可 | 来源 | 引入方式 |
|---|---|---|---|---|
| androidx.media3:media3-common | 1.11.1 | Apache-2.0 | Google Maven | Maven 二进制依赖 |
| androidx.media3:media3-effect | 1.11.1 | Apache-2.0 | Google Maven | Maven 二进制依赖 |
| androidx.media3:media3-transformer | 1.11.1 | Apache-2.0 | Google Maven | Maven 二进制依赖 |
| androidx.media3:media3-inspector | 1.11.1 | Apache-2.0 | Google Maven | Maven 二进制依赖 |
| androidx.media3:media3-inspector-frame | 1.11.1 | Apache-2.0 | Google Maven | Maven 二进制依赖 |
