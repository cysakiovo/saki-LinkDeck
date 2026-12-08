# 待决问题（OPEN QUESTIONS）

记录 M0 阶段发现、但没有擅自决定的问题。每个问题给出选项与影响，供后续里程碑或主人裁决。

## 1. docs/licenses-audit.md 里仍是旧包路径

- 现象：自检 `grep -rn "kernelsustyleuikit" --include='*' . | grep -v '^./.git/'` 只命中 `docs/licenses-audit.md`（另一代理正在写的文件），`app/`、`gradle/`、构建脚本与资源里已无残留。
- 选项：A 由该文档作者把路径同步为 `com.saki.linkdeck`；B 自检时排除 `docs/`。
- 结论（lead 已确认，2026-12-08）：这是文档里引用旧包名的正常现象，**仅文档引用**，不需要改；代码、资源与构建脚本里无残留。本条保留作记录。

## 2. kit 的首页（ui/screen/home/**）保留为死代码

- 现象：`HomePager` / `HomeUiState` / `HomeUtils` / `HomeViewModel` 与 5 个相关测试源仍在仓库里，`MainActivity` 已不再引用（仅留一条未使用 import）。
- 选项：A 保留到 M1/M6 改造时一并处理（M0 采用，零编译风险）；B 现在删除，同时删除对应测试源与 viewmodel。
- 影响：B 可减少死代码，但会让 kit 现有的权限模板、更新卡片实现一并消失，若 M1 需要参考需从 `probe/kit-toolchain` 重新取。

## 3. 关于页的源代码链接仍指向上游 kit

- 现象：`about_source_link` 仍是 `https://github.com/chenaizhang/KernelSU-Style-UI-Kit`。
- 选项：A 改为本仓库地址；B 保留上游链接并追加 saki-LinkDeck 仓库链接；C 保留现状。
- 影响：品牌一致性与 GPL-3.0 出处说明的清晰度。GPL 要求保留上游出处，建议 B。

## 4. 宽屏导航栏模式下头像入口的位置

- 现象：宽窗（宽度 ≥ 840dp，或 ≥ 600dp 且高宽比 < 1.2）走 `SideRail` 导航栏，头像 overlay 仍在内容区左上角，可能与 rail 头部的展开/收起按钮视觉冲突。
- 选项：A 宽屏时把头像放进 rail 的 header；B 保持 overlay；C 宽屏时隐藏头像，改为在 rail 底部放「我的」项。
- 影响：平板/折叠屏观感，需真机确认后才能定。

## 5. 设置页改为二级页后的底部留白

- 现象：`entry<Route.Settings>` 直接渲染 `SettingPager(navigator, bottomInnerPadding = 0.dp)`；原先它在主 Pager 里时带底栏留白。
- 选项：A 保持 0.dp；B 给固定底部内边距。
- 影响：设置页列表最后一项是否被手势导航条遮挡，需真机确认。

## 6. 底栏五项的图标与文案是占位

- 现象：`MainDestination` 用 Videocam / Folder / LiveTv / Build / Photo 与「视频/文件/直播/工具/修图」。
- 选项：M1 起按各 feature 的实际语义替换图标或文案。
- 影响：仅观感，不影响架构。

## 7. 公告与免责声明 M0 只留入口

- 现象：我的页有「公告」「免责声明」两项，点击进占位页（写明开发中）；`announcements.json` 的 `announcements` 为空数组。
- 计划：M6 实现（公告 raw.githubusercontent.com + jsDelivr 双源、失败用本地缓存、已读状态存 DataStore；免责声明 assets 内置 markdown、首次启动弹确认、记录同意时间与文案版本号）。
- 影响：M6 前用户点进去只看到「开发中」。

## 8. 上游仓库自身的 commit hash 未记录

- 现象：`docs/PROVENANCE.md` 记录的是本仓库 `probe/kit-toolchain` 的快照 commit `6fbf3d6b68440aa3881d59f1da617ff237f51042`。
- 选项：A 查上游仓库历史补上对应 commit；B 以快照 commit 为准（当前采用）。
- 影响：溯源精度。

## 9. kit 的更新检查相关工具类仍在

- 现象：`ui/util/Downloader.kt`、`LatestVersionInfo.kt`、`Network.kt` 与设置页「检查更新」开关仍来自 kit（指向 KernelSU 风格的版本检查语义）。
- 选项：A 保留，M1/M6 重写；B 现在删除并移除开关。
- 影响：B 会让设置页少一项且需同步删字符串与测试；A 保持现状但存在与本项目无关的代码。

## 10. 阶段 2 模块化的前置缺口

- `gradle/libs.versions.toml` 没有 `com.android.library` 插件别名，拆模块前需新增（AGP 为 Apache-2.0，许可兼容）。
- CI 只执行 `:app:assembleDebug`，不编译 `src/test` 与 `src/androidTest`；kit 自带测试引用了已改动的 `HomeUiState` 等，阶段 2 若启用单元测试需同步迁移测试源。
- `:core:theme` 与 `:core:ui` 职责重叠：kit 的 `ui/theme/**`（TemplateTheme、Material/Miuix 主题、Colors）目前被 `ui/component/**` 与各 screen 共同依赖，拆成两个模块会形成 ui → theme 的单向依赖；建议阶段 2 只保留 `:core:ui`（含 theme），理由是 kit 的主题切换（Material/Miuix 双主题 + LocalUiMode 等 CompositionLocal）与组件强耦合，拆开收益低、风险高。
- 本机禁止执行 `./gradlew`（7.3G 内存），所有构建验证只能靠 GitHub Actions；模块拆分每轮失败都要等一次 CI。

## 11. debug APK 文件名

- 现象：`base.archivesName` 改为 `saki-LinkDeck_v${managerVersionName}_${managerVersionCode}`，实际产物名由 CI 验证；若带版本后缀，`out/` 里会同时存在阶段 1 与阶段 2 的两个文件。
- 选项：A 两个阶段都保留；B 阶段 2 覆盖阶段 1。
- 影响：仅取包管理。
