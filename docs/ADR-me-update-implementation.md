# ADR：M6「我的 / 更新 / 发布」应用内实现

- 状态：已实施（分支 `m6-me`，基线 `origin/integration/v1.0.0`）
- 日期：2026-12-08
- 范围：公告、免责声明、应用内更新、设置页、关于页、C01 推广位骨架、单测
- 不含：CI 发布签名与 Release 工作流（由 lead 负责）；头像 / 昵称 / 账号（用户已拍板不做）；任务浮窗（已取消）

## 1. 写范围与越界处理

| 位置 | 改动 |
| --- | --- |
| `feature/me/**` | 新增 `me/{announcement,disclaimer,update,diagnostics,perf,promotion,settings,about}`、`ui/screen/{announcement,disclaimer,update,perf}`、`ui/screen/me/MePageScaffold.kt`、四语言 `res/values*/strings.xml`、`res/xml/update_file_paths.xml`、`AndroidManifest.xml`；改写设置页与关于页、`MeScreen.kt`（公告红点） |
| `core/data/src/main/java/com/saki/linkdeck/data/{update,settings}/**` | 新建（零新依赖） |
| `app/src/main/assets/announcements.json`、`app/src/main/assets/disclaimer_v2.md` | 新建（内置回退源） |
| `app/src/main/java/com/saki/linkdeck/ui/MainActivity.kt` | **lead 授权的唯一 app 源文件**：公告 / 免责声明路由换成真实页面，最外层包 `DisclaimerGate` |
| `docs/ADR-me-update-implementation.md`（本文件）、`docs/OPEN_QUESTIONS.md`、`docs/BASELINE.md`、`THIRD_PARTY_NOTICES.md` | 新建 / 追加 |

未改：`settings.gradle.kts`、根与 app 的 `build.gradle.kts`、`.github/workflows/**`、`:core:{common,ui,theme,network}/**`、其它 feature 模块、`native/**`、个性化页与 `PersonalizeViewModel.kt`。

## 2. 公告

- 数据源（双源 + 回退）：主源 `https://raw.githubusercontent.com/cysakiovo/saki-LinkDeck/main/announcements.json` → 镜像 `https://cdn.jsdelivr.net/gh/cysakiovo/saki-LinkDeck@main/announcements.json` → DataStore 缓存（`announcementCacheJson`）→ 内置 `app/src/main/assets/announcements.json`。
- 字段：`id` / `date` / `title` / `body` / `important` / `minVersion` / `maxVersion` / `url`；`schemaVersion` 必须为 1，JSON 损坏或版本不认识时整份作废（不部分解析）。
- 过滤与排序：按 `minVersion` / `maxVersion`（含边界）过滤当前版本 `BuildConfig.APP_VERSION_NAME`；列表按 `date` 倒序。
- 已读：`readAnnouncementIds`（stringSet）存 DataStore，旧公告 id 不删；`important` 且未读时「我的」页公告入口显示红点，并在免责声明确认之后弹一次（点「知道了」记已读，有 `url` 时可打开）。
- 页面：列表页 + 页内详情页（`core/ui` 的 `MarkdownContent` 渲染 `body`），`url` 用 `LocalUriHandler` 交给外部浏览器；页脚显示数据来源（主源 / 镜像 / 缓存 / 内置）。
- 实现：`me/announcement/Announcement.kt`（解析 / 过滤 / 排序）、`me/announcement/AnnouncementRepository.kt`（状态流、回退链、已读）、`ui/screen/announcement/AnnouncementScreen.kt`。

## 3. 免责声明

- 文案：`docs/DISCLAIMER.md` 正文（不含引用说明与变更记录）复制为 `app/src/main/assets/disclaimer_v2.md`（文案版本 v2）。
- 同意状态：DataStore `disclaimerAcceptedVersion`（int）；`needsConsent(accepted) = accepted < CURRENT_VERSION(1)`，文案版本递增时自动要求重新确认。
- 首次启动：`DisclaimerGate`（`ui/screen/disclaimer/DisclaimerScreen.kt`）包住 `MainActivity` 的全部内容；未同意时只显示不可取消的确认弹窗（「同意」写 DataStore，「退出」结束 Activity），同意后才渲染主界面。
- 重看：「我的 → 免责声明」与「关于 → 免责声明」。

## 4. 应用内更新

- 接口：匿名 `GET https://api.github.com/repos/cysakiovo/saki-LinkDeck/releases/latest`（**不带任何 token**），请求头 `Accept: application/vnd.github+json`、`User-Agent: saki-LinkDeck`，有缓存 ETag 时发 `If-None-Match`。
- 节流：最小检查间隔 6 小时（`UpdateChecker.MIN_INTERVAL_MS`），间隔内直接用缓存并标记 `skippedByInterval`；`force=true`（用户点「检查更新」）绕过间隔。304 复用缓存且保留旧 ETag；非 2xx / 网络异常回退缓存并带错误信息。
- 解析字段：`tag_name` / `name` / `body` / `html_url` / `published_at` / `prerelease` / `draft` / `assets[].{name, browser_download_url, size, content_type}`；取第一个 `.apk` 作为下载目标，校验文件为 `<apk>.sha256` 或同名 `.sha256`。
- 版本比较：`VersionCompare`（去 `v` 前缀与 `+构建号`，按段数值比较，同主版本时 prerelease 更小）；`tag == ignoredTag` 时视为已是最新。
- 下载：`UpdateService`（前台服务 `dataSync` + 通知栏渠道 `update_download`），落 `cacheDir/updates/`，`.part` 文件 + `Range: bytes=N-` 断点续传（206 追加、200 重下），有 `.sha256` 时校验（不符删除 `.part` 并报错），无校验值时界面提示「发布未提供校验值」。
- 安装：`ACTION_VIEW` + `application/vnd.android.package-archive` + `FLAG_GRANT_READ_URI_PERMISSION`，URI 由本模块自己的 FileProvider 子类 `UpdateFileProvider` 提供（同名 `androidx.core.content.FileProvider` 会被清单合并器按 android:name 合并，故用独立子类名）（authority 为应用包名加 `.updateprovider`，`exported=false`、`grantUriPermissions=true`，`res/xml/update_file_paths.xml` 只暴露 `cache-path updates/`）。
- targetSdk 37：实现 `Service.onTimeout(startId, fgsType)`，超时后 `stopForeground(STOP_FOREGROUND_REMOVE)` 并在界面提示已降级（见 Q59）。
- 「忽略此版本」：DataStore `updateIgnoredTag`。
- 实现：`core/data/.../update/{Json,VersionCompare,UpdateModels,HttpFetcher,UpdateChecker,UpdatePrefs,UpdateRepository,Digest}.kt`、`me/update/{UpdateDownloader,UpdateInstaller,UpdateNotifier,UpdateController,UpdateService}.kt`、`ui/screen/update/UpdateScreen.kt`。
## 5. 设置页

分组与实现（`ui/screen/settings/SettingsScreen.kt` + `SettingsViewModel.kt` + `SettingsUiState.kt`，`SettingsMiuix.kt` / `SettingsMaterial.kt` 保留为薄封装）：

1. 通用：UI 模式下拉（沿用旧键）、主题（跳 `Route.Personalize`，不重复实现）、语言（`LocaleManager.applicationLocales`，API 33+；API 31–32 置灰并写原因）、通知开关（`notificationEnabled`）。
2. 存储：缓存统计（先统计再清）——图片缓存 `cacheDir/theme_bg` + Coil 内存缓存；下载缓存 `cacheDir/updates` + `cacheDir/okhttp` + `cacheDir/temp`；视频临时分片 `filesDir/video` 下 `part` / `ytdl` / `temp`（仅当下载队列没有进行中任务时清理）；下载历史清空（`HistoryCleaner`：删除 `history-` 前缀任务并删 `filesDir/video` 下未被引用的媒体文件，否则 `restoreHistory()` 会重建）。两者都二次确认。
3. 诊断：`DiagnosticsCollector` 收集 `[app]` / `[device]` / `[recent-errors]`（`logcat -d -v time -t 400` 过滤错误行），脱敏（authorization / token / api_key / secret / password / cookie / bearer、`gh[pousr]_*`、长度 ≥ 40 的令牌串 → `<redacted>`）；分享用 `ACTION_SEND` 纯文本（截断 60000 字符），保存用 SAF `CreateDocument`。
4. 增强参数：线程数 / FP16 / 后端；`:native:enhance` 不存在时整组置灰并写明原因（反射探测 `com.saki.linkdeck.enhance.EnhanceEngine`，见 Q61）。
5. 关于与更新：应用更新（页内 `UpdatePage`）、关于（`Route.About`）。

## 6. 关于页与性能跑分

- `AboutScreen()` 改为 hub：版本卡（版本名 / versionCode）、构建信息（包名 / minSdk / targetSdk）、开源许可列表（`me/about/AboutContent.kt` 内置 24 项，取自 `THIRD_PARTY_NOTICES.md` 第 1 节，不联网）、来源台账摘要（取自 `docs/PROVENANCE.md`）、免责声明入口、检查更新入口、源码链接。
- 隐藏入口：版本卡连点 7 次或长按进入 `PerfPage`（`me/perf/PerfBenchmark.kt`：8,000,000 次整数混合 + 24 MB SHA-256，纯本地）。
- `AboutMiuix.kt` / `AboutMaterial.kt` / `AboutUiState.kt` / `AboutUtils.kt` 保持原样（PROVENANCE 登记路径），成为未引用的死代码。

## 7. C01 联盟推广位

- `me/promotion/Promotion.kt`：`PromotionItem(id, title, description, url, sourceNote)` + `PromotionRepository.items = emptyList()` + `PromotionSection`（空列表直接 return，不显示入口）。
- TODO：等用户提供三条推广文案 / 链接 / 来源说明后再填数据；**未写任何假链接或占位网址**。

## 8. DataStore 新增键（`filesDir/datastore/me.preferences_pb`）

`readAnnouncementIds`(stringSet)、`announcementCacheJson`(string)、`disclaimerAcceptedVersion`(int)、`updateLastCheckEpochMs`(long)、`updateEtag`(string)、`updateIgnoredTag`(string)、`updateCachedReleaseJson`(string)、`notificationEnabled`(boolean)、`languageTag`(string，空串=跟随系统)、`enhanceThreads`(int，1–16)、`enhanceFp16`(boolean)、`enhanceBackend`(string)。

旧 `SharedPreferences` 的 15 个键与 `LegacyThemeSync`、主题键名一律未动。

## 9. 依赖与许可

本轮**零新增第三方依赖**：HTTP 用 `java.net.HttpURLConnection`，JSON 用自写递归下降解析器，摘要用 `java.security.MessageDigest`，通知用既有传递依赖 `androidx.core`（`NotificationCompat` / `FileProvider` / `ServiceCompat`）。因此 `gradle/libs.versions.toml` 未改，`docs/licenses/` 未新增。

## 10. 验证

- 本机闸门：`python3 scripts/check-provenance.py`、`bash scripts/check-license-headers.sh` 均通过。
- 本机静态校验：内部 import 可解析性（12 模块全部 .kt 建索引）、字符串引用与占位符一致性（四语言键集合相同、默认英文无汉字）。
- 单测：`core/data/src/test/.../{update,settings}`、`feature/me/src/test/.../me/{announcement,disclaimer}`（假数据、不发真实网络请求）；CI 只跑 `:app:assembleDebug`，单测未在 CI 执行（见 Q63）。
- 真机待验证清单见交付报告。

## 11. 已知限制

见 `docs/OPEN_QUESTIONS.md` Q58–Q66（sha256 缺失、onTimeout 重载、语言 API 31–32、增强不可用、Coil 磁盘缓存清理方式、单测未入 CI、推广文案缺失、Gate 需 app 接线、匿名 API 限流）。
