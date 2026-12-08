# 源码来源登记（PROVENANCE）

本项目 M0 骨架的 UI 与工程文件取自 **KernelSU-Style-UI-Kit**（上游仓库：<https://github.com/chenaizhang/KernelSU-Style-UI-Kit>）。

| 项目 | 内容 |
| --- | --- |
| 上游仓库 | <https://github.com/chenaizhang/KernelSU-Style-UI-Kit> |
| 取用快照 commit | `6fbf3d6b68440aa3881d59f1da617ff237f51042`（本仓库 `probe/kit-toolchain` 分支；提交信息：probe: 放入 KernelSU-Style-UI-Kit 原样工程验证 GitHub Actions 工具链） |
| 取用日期 | 2026-12-08 |
| 取用方式 | `git checkout probe/kit-toolchain -- app/ build.gradle.kts gradle.properties gradle/ settings.gradle.kts gradlew gradlew.bat sign.example.properties` |
| 取用文件数 | 146（已修改 14，未修改 132） |
| 许可 | 整体 GPL-3.0；`ui/component/FloatingBottomBar.kt` 与 `ui/component/liquid/*.kt` 共 5 个文件在原文件头中另行声明 Apache-2.0 |

## 修改约定

- 改包名（`com.example.kernelsustyleuikit` → `com.saki.linkdeck`）视为修改。
- 5 个 Apache-2.0 文件：在原文件头注释块末尾加一行 `// Modified by saki-LinkDeck, 2026-12-08: renamed package`。
- 其余取自 kit 的 `.kt` 文件（GPL-3.0）：在文件首行加同一行说明；`app/build.gradle.kts`、`build.gradle.kts`、`settings.gradle.kts` 与四份 `strings.xml` 也各加了说明行。
- 所有原文件头与版权声明原样保留，未删改。

## 本项目新增文件（不来自 kit）

- `app/src/main/java/com/saki/linkdeck/ui/component/bottombar/MainDestinations.kt`（底栏五项数据源）
- `app/src/main/java/com/saki/linkdeck/ui/screen/placeholder/PlaceholderScreen.kt`（占位页）
- `app/src/main/java/com/saki/linkdeck/ui/screen/me/MeScreen.kt`（我的页）

## 文件清单

| 上游文件 | 本项目文件 | 许可 | 是否修改 | 改动说明 |
| --- | --- | --- | --- | --- |
| `app/.gitignore` | `app/.gitignore` | GPL-3.0 | 否 | 未修改 |
| `app/build.gradle.kts` | `app/build.gradle.kts` | GPL-3.0 | 是 | namespace / applicationId 改为 com.saki.linkdeck；base.archivesName 改为 saki-LinkDeck |
| `app/proguard-rules.pro` | `app/proguard-rules.pro` | GPL-3.0 | 否 | 未修改 |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/data/repository/SettingsDefaultsTest.kt` | `app/src/androidTest/java/com/saki/linkdeck/data/repository/SettingsDefaultsTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/permission/TemplateConfigurationTest.kt` | `app/src/androidTest/java/com/saki/linkdeck/permission/TemplateConfigurationTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/component/markdown/GithubMarkdownTest.kt` | `app/src/androidTest/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdownTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/home/HomePermissionCardTest.kt` | `app/src/androidTest/java/com/saki/linkdeck/ui/screen/home/HomePermissionCardTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUpdateCardTest.kt` | `app/src/androidTest/java/com/saki/linkdeck/ui/screen/home/HomeUpdateCardTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/screen/permission/PermissionHeaderTest.kt` | `app/src/androidTest/java/com/saki/linkdeck/ui/screen/permission/PermissionHeaderTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/androidTest/java/com/example/kernelsustyleuikit/ui/util/DeviceNameHelperTest.kt` | `app/src/androidTest/java/com/saki/linkdeck/ui/util/DeviceNameHelperTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/AndroidManifest.xml` | `app/src/main/AndroidManifest.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/colors_dark.css` | `app/src/main/assets/webview/colors_dark.css` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/colors_light.css` | `app/src/main/assets/webview/colors_light.css` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/font.css` | `app/src/main/assets/webview/font.css` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/markdown.css` | `app/src/main/assets/webview/markdown.css` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/markdown.js` | `app/src/main/assets/webview/markdown.js` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/suggested_changes.css` | `app/src/main/assets/webview/suggested_changes.css` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/syntax_dark.css` | `app/src/main/assets/webview/syntax_dark.css` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/syntax_light.css` | `app/src/main/assets/webview/syntax_light.css` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/template.html` | `app/src/main/assets/webview/template.html` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/assets/webview/template_dark.html` | `app/src/main/assets/webview/template_dark.html` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/java/com/example/kernelsustyleuikit/TemplateApplication.kt` | `app/src/main/java/com/saki/linkdeck/TemplateApplication.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/data/repository/SettingsRepository.kt` | `app/src/main/java/com/saki/linkdeck/data/repository/SettingsRepository.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/data/repository/SettingsRepositoryImpl.kt` | `app/src/main/java/com/saki/linkdeck/data/repository/SettingsRepositoryImpl.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/permission/PermissionManager.kt` | `app/src/main/java/com/saki/linkdeck/permission/PermissionManager.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/permission/PermissionState.kt` | `app/src/main/java/com/saki/linkdeck/permission/PermissionState.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/MainActivity.kt` | `app/src/main/java/com/saki/linkdeck/ui/MainActivity.kt` | GPL-3.0 | 是 | 改包名；NavDisplay 增加 我的 / 公告 / 免责声明 入口，设置页改为独立页；主 Pager 改为五个占位页；左上角圆形头像入口 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/UiMode.kt` | `app/src/main/java/com/saki/linkdeck/ui/UiMode.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/FloatingBottomBar.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/FloatingBottomBar.kt` | Apache-2.0（文件头声明） | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/KeyEventBlocker.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/KeyEventBlocker.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/MenuPositionProvider.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/MenuPositionProvider.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/ObserveAsEvents.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/ObserveAsEvents.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/ScrollToTop.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/ScrollToTop.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/SearchStatus.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/SearchStatus.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/WarningLevel.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/WarningLevel.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/BottomBar.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/bottombar/BottomBar.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/BottomBarMaterial.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/bottombar/BottomBarMaterial.kt` | GPL-3.0 | 是 | 改包名；底栏数据源改为 MainDestination（视频/文件/直播/工具/修图） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/BottomBarMiuix.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/bottombar/BottomBarMiuix.kt` | GPL-3.0 | 是 | 改包名；底栏数据源改为 MainDestination；删除原 BottomBarDestination 枚举 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/NavigationRailMaterial.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/bottombar/NavigationRailMaterial.kt` | GPL-3.0 | 是 | 改包名；侧栏数据源改为 MainDestination |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/bottombar/NavigationRailMiuix.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/bottombar/NavigationRailMiuix.kt` | GPL-3.0 | 是 | 改包名；侧栏数据源改为 MainDestination |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/dialog/Dialog.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/dialog/Dialog.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/dialog/DialogMaterial.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/dialog/DialogMaterial.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/dialog/DialogMiuix.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/dialog/DialogMiuix.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/filter/BaseFieldFilter.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/filter/BaseFieldFilter.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/filter/FilterNumber.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/filter/FilterNumber.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/CombinedBackdrop.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/liquid/CombinedBackdrop.kt` | Apache-2.0（文件头声明） | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/InnerShadow.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/liquid/InnerShadow.kt` | Apache-2.0（文件头声明） | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/Lens.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/liquid/Lens.kt` | Apache-2.0（文件头声明） | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/liquid/Vibrancy.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/liquid/Vibrancy.kt` | Apache-2.0（文件头声明） | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/markdown/GithubMarkdown.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/markdown/MarkdownContent.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/markdown/MarkdownContent.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/ExpressiveScaffold.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/ExpressiveScaffold.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/ExpressiveSwitch.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/ExpressiveSwitch.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SearchBar.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/SearchBar.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SegmentedList.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/SegmentedList.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SendLogBottomSheet.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/SendLogBottomSheet.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SettingsItem.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/SettingsItem.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/SnackBar.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/SnackBar.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/TonalCard.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/TonalCard.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/material/TopBarBackButton.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/material/TopBarBackButton.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/DropdownItem.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/DropdownItem.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/EditText.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/EditText.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/ScaleDialog.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/ScaleDialog.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/SendLogDialog.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/SendLogDialog.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/SuperEditArrow.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/SuperEditArrow.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/SuperSearchBar.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/SuperSearchBar.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/WarningCard.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/WarningCard.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/animation/DampedDragAnimation.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/animation/DampedDragAnimation.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/animation/InteractiveHighlight.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/animation/InteractiveHighlight.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectBackground.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectBackground.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectConfig.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectConfig.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectModifier.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectModifier.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/BgEffectPainter.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/BgEffectPainter.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/ColorBlendToken.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/ColorBlendToken.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/DeviceType.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/DeviceType.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/effect/OS3BgFrag.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/effect/OS3BgFrag.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/component/miuix/modifier/DragGestureInspector.kt` | `app/src/main/java/com/saki/linkdeck/ui/component/miuix/modifier/DragGestureInspector.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/navigation3/DeepLinkResolver.kt` | `app/src/main/java/com/saki/linkdeck/ui/navigation3/DeepLinkResolver.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/navigation3/Navigator.kt` | `app/src/main/java/com/saki/linkdeck/ui/navigation3/Navigator.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/navigation3/Routes.kt` | `app/src/main/java/com/saki/linkdeck/ui/navigation3/Routes.kt` | GPL-3.0 | 是 | 改包名；新增 Route.Me / Route.Announcement / Route.Disclaimer |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutMaterial.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/about/AboutMaterial.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutMiuix.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/about/AboutMiuix.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutScreen.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/about/AboutScreen.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutUiState.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/about/AboutUiState.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/about/AboutUtils.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/about/AboutUtils.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteScreen.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteScreen.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteScreenMaterial.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteScreenMaterial.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteScreenMiuix.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteScreenMiuix.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/colorpalette/ColorPaletteUiState.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/colorpalette/ColorPaletteUiState.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeMaterial.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/home/HomeMaterial.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeMiuix.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/home/HomeMiuix.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeScreen.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/home/HomeScreen.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUiState.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/home/HomeUiState.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUtils.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/home/HomeUtils.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/permission/PermissionScreen.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/permission/PermissionScreen.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsMaterial.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsMaterial.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsMiuix.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsMiuix.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsScreen.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsScreen.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/screen/settings/SettingsUiState.kt` | `app/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsUiState.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/Colors.kt` | `app/src/main/java/com/saki/linkdeck/ui/theme/Colors.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/MaterialTheme.kt` | `app/src/main/java/com/saki/linkdeck/ui/theme/MaterialTheme.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/MiuixTheme.kt` | `app/src/main/java/com/saki/linkdeck/ui/theme/MiuixTheme.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/theme/Theme.kt` | `app/src/main/java/com/saki/linkdeck/ui/theme/Theme.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/BlurExt.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/BlurExt.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/Colors.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/Colors.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/DeferredContent.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/DeferredContent.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/DeviceNameHelper.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/DeviceNameHelper.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/Downloader.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/Downloader.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/LatestVersionInfo.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/LatestVersionInfo.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/LogEvent.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/LogEvent.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/Network.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/Network.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/util/OemHelper.kt` | `app/src/main/java/com/saki/linkdeck/ui/util/OemHelper.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/HomeViewModel.kt` | `app/src/main/java/com/saki/linkdeck/ui/viewmodel/HomeViewModel.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/MainActivityUiState.kt` | `app/src/main/java/com/saki/linkdeck/ui/viewmodel/MainActivityUiState.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/MainActivityViewModel.kt` | `app/src/main/java/com/saki/linkdeck/ui/viewmodel/MainActivityViewModel.kt` | GPL-3.0 | 是 | 改包名；MainPagerConfig.PAGE_COUNT 由 2 改为 5 |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/SearchViewModelHelper.kt` | `app/src/main/java/com/saki/linkdeck/ui/viewmodel/SearchViewModelHelper.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/java/com/example/kernelsustyleuikit/ui/viewmodel/SettingsViewModel.kt` | `app/src/main/java/com/saki/linkdeck/ui/viewmodel/SettingsViewModel.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | `app/src/main/res/drawable/ic_launcher_foreground.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` | `app/src/main/res/drawable/ic_launcher_monochrome.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/mipmap-anydpi/ic_launcher.xml` | `app/src/main/res/mipmap-anydpi/ic_launcher.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/resources.properties` | `app/src/main/res/resources.properties` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/values-night/themes.xml` | `app/src/main/res/values-night/themes.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/values-zh-rCN/strings.xml` | `app/src/main/res/values-zh-rCN/strings.xml` | GPL-3.0 | 是 | 新增 19 个字符串键（简体中文） |
| `app/src/main/res/values-zh-rHK/strings.xml` | `app/src/main/res/values-zh-rHK/strings.xml` | GPL-3.0 | 是 | 新增 19 个字符串键（繁体） |
| `app/src/main/res/values-zh-rTW/strings.xml` | `app/src/main/res/values-zh-rTW/strings.xml` | GPL-3.0 | 是 | 新增 19 个字符串键（繁体） |
| `app/src/main/res/values/colors.xml` | `app/src/main/res/values/colors.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/values/strings.xml` | `app/src/main/res/values/strings.xml` | GPL-3.0 | 是 | app_name 改为 saki LinkDeck；新增 19 个字符串键（底栏五项、我的页、占位文案） |
| `app/src/main/res/values/themes.xml` | `app/src/main/res/values/themes.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/xml/backup_rules.xml` | `app/src/main/res/xml/backup_rules.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/xml/data_extraction_rules.xml` | `app/src/main/res/xml/data_extraction_rules.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/xml/filepaths.xml` | `app/src/main/res/xml/filepaths.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/main/res/xml/network_security_config.xml` | `app/src/main/res/xml/network_security_config.xml` | GPL-3.0 | 否 | 未修改 |
| `app/src/test/java/com/example/kernelsustyleuikit/resources/PublishedTranslationsTest.kt` | `app/src/test/java/com/saki/linkdeck/resources/PublishedTranslationsTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/navigation3/NavigatorTest.kt` | `app/src/test/java/com/saki/linkdeck/ui/navigation3/NavigatorTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/screen/home/HomeUiStateTest.kt` | `app/src/test/java/com/saki/linkdeck/ui/screen/home/HomeUiStateTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/util/DeviceNameHelperTest.kt` | `app/src/test/java/com/saki/linkdeck/ui/util/DeviceNameHelperTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `app/src/test/java/com/example/kernelsustyleuikit/ui/viewmodel/SettingsViewModelTest.kt` | `app/src/test/java/com/saki/linkdeck/ui/viewmodel/SettingsViewModelTest.kt` | GPL-3.0 | 否 | 未修改（仅随包名迁移目录） |
| `build.gradle.kts` | `build.gradle.kts` | GPL-3.0 | 是 | managerVersionCode = 1、managerVersionName = 1.0.0 |
| `gradle.properties` | `gradle.properties` | GPL-3.0 | 否 | 未修改 |
| `gradle/libs.versions.toml` | `gradle/libs.versions.toml` | GPL-3.0 | 否 | 未修改 |
| `gradle/wrapper/gradle-wrapper.jar` | `gradle/wrapper/gradle-wrapper.jar` | GPL-3.0 | 否 | 未修改 |
| `gradle/wrapper/gradle-wrapper.properties` | `gradle/wrapper/gradle-wrapper.properties` | GPL-3.0 | 否 | 未修改 |
| `gradlew` | `gradlew` | GPL-3.0 | 否 | 未修改 |
| `gradlew.bat` | `gradlew.bat` | GPL-3.0 | 否 | 未修改 |
| `settings.gradle.kts` | `settings.gradle.kts` | GPL-3.0 | 是 | rootProject.name 改为 saki-LinkDeck |
| `sign.example.properties` | `sign.example.properties` | GPL-3.0 | 否 | 未修改 |
