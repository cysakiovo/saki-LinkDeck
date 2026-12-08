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
| `app/src/main/assets/webview/colors_dark.css` | `core/ui/src/main/assets/webview/colors_dark.css` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/colors_light.css` | `core/ui/src/main/assets/webview/colors_light.css` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/font.css` | `core/ui/src/main/assets/webview/font.css` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/markdown.css` | `core/ui/src/main/assets/webview/markdown.css` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/markdown.js` | `core/ui/src/main/assets/webview/markdown.js` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/suggested_changes.css` | `core/ui/src/main/assets/webview/suggested_changes.css` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/syntax_dark.css` | `core/ui/src/main/assets/webview/syntax_dark.css` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/syntax_light.css` | `core/ui/src/main/assets/webview/syntax_light.css` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/template.html` | `core/ui/src/main/assets/webview/template.html` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/assets/webview/template_dark.html` | `core/ui/src/main/assets/webview/template_dark.html` | `core/ui` | GPL-3.0 | 否 |  |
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
| `app/src/main/res/xml/backup_rules.xml` | `core/ui/src/main/res/xml/backup_rules.xml` | `core/ui` | GPL-3.0 | 否 |  |
| `app/src/main/res/xml/data_extraction_rules.xml` | `core/ui/src/main/res/xml/data_extraction_rules.xml` | `core/ui` | GPL-3.0 | 否 |  |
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
