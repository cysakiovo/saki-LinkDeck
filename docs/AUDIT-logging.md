# saki-LinkDeck v1.0.0 日志与凭证安全审计

| 项 | 值 |
|---|---|
| 审计对象 | saki-LinkDeck v1.0.0（工作树 `/root/app开发/wt-int`） |
| 分支 / HEAD | `integration/v1.0.0` / `653df86` |
| 依据 | 项目计划书 §9 DoD「无明文账号 / Cookie、日志无令牌」 |
| 扫描范围 | `app/src/main`（含 `app/src/main/python/linkdeck_video.py`）、`core/*/src/main`、`feature/*/src/main`、`feature/tools/media/src/main`、`native/enhance/src/main` |
| 方法 | 只读静态审计：关键字 / 正则清点 + 逐文件 `nl -ba` 阅读；未构建、未运行、未联网 |
| 约束 | 未修改任何源码；未执行任何 git 写操作；本文件为唯一新增文件 |
| 日期 | 2026-12-08 |

> 说明：范围共 478 个文件（327 kt、47 h、35 xml、16 comp、10 cmake、8 cpp、1 py 等）。`feature/tools/media` 是独立 Gradle 模块，路径 `feature/tools/media/src/main` 不匹配 `feature/*/src/main` 通配，已单独扫描。

## 一、结论摘要

### 1.1 DoD 判定

| DoD 条款 | 判定 | 依据 |
|---|---|---|
| 无明文账号 / Cookie | 通过 | 全仓无账号、密码、Cookie、token、API key 硬编码（第三节 1–7）；直播凭据只接受用户自供且无落盘路径（`feature/live/src/main/java/com/saki/linkdeck/feature/live/platform/LivePlatform.kt:81-91`）；唯一外发 Cookie 为 B 站匿名访客指纹 `buvid3` / `buvid4`，仅内存（`.../platform/bilibili/BilibiliDanmaku.kt:222`、`:311-316`、`:333-346`） |
| 日志无令牌 | 需修（P1×1、P2×2） | 12 处日志调用中仅 1 处打印完整 URL（`core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:304`）；其余为类名 / 布尔 / 本地异常 / 已脱敏 URL（第三节 8 与 8.1） |
| 附加：敏感密钥不落盘 | 需修（P1×1） | Mega 分享链接 fragment 密钥、提取码、节点密钥明文写入任务 JSON（`feature/files/src/main/java/com/saki/linkdeck/feature/files/data/TaskStore.kt:84-94`） |
| 附加：诊断外发脱敏 | 需修（P1×1、P2×1） | 诊断报告脱敏正则不覆盖签名类查询参数（`feature/me/src/main/java/com/saki/linkdeck/me/diagnostics/DiagnosticsCollector.kt:23-28`）；logcat 未限定本进程（`:79-95`） |

### 1.2 统计

| 指标 | 数量 |
|---|---|
| 问题总数 | 10 |
| P0 | 0 |
| P1 | 3 |
| P2 | 7 |
| 按核查项 | 通过 1 项（硬编码敏感值），需修 4 项（日志输出面、凭证持久化、网络层、崩溃上报 / 诊断收集） |
| 已核查且无问题的项 | 27 条（第三节，其中第 8 条附 12 处日志调用明细） |
| 未能核查的项 | 6 条（第四节） |

### 1.3 按核查项分布

| # | 核查项 | 结论 | 需修条数 | 问题编号 |
|---|---|---|---|---|
| 1 | 硬编码敏感值 | 通过 | 0 | — |
| 2 | 日志输出面 | 需修 | 3 | P1-2、P2-4、P2-10 |
| 3 | 凭证持久化 | 需修 | 1 | P1-1 |
| 4 | 网络层 | 需修（纵深防御） | 4 | P2-5、P2-7、P2-8、P2-9 |
| 5 | 崩溃上报 / 诊断收集 | 需修 | 2 | P1-3、P2-6 |

## 二、问题表

| 编号 | 文件路径:行号 | 风险描述 | 建议改法 | 优先级 |
|---|---|---|---|---|
| P1-1 | `feature/files/src/main/java/com/saki/linkdeck/feature/files/data/TaskStore.kt:84-94`（关联 `data/TaskModels.kt:31-37`、`data/FilesDirs.kt:11-15`、`FilesViewModel.kt:263`、`provider/mega/MegaLinkParser.kt:7,16-19,25`、`provider/mega/MegaProvider.kt:52,57-61,92`、`provider/mega/MegaNodeTree.kt:11,20,60,72`） | 任务 JSON 明文落盘三类敏感值：① `link` 为完整 Mega 分享链接，fragment 内即解密密钥（`MegaLinkParser.kt:25` 注释「fragment 必须保留（密钥在里面）」，`:16-19` 四条正则均取 `#` / `!` 之后的密钥）；② `passcode` 提取码（`TaskStore.kt:85`）；③ `nodeMeta` 全量写入（`:89-94`），文件夹场景含节点密钥 `key`（`MegaProvider.kt:92` 读 `node.providerMeta["key"]`，来源 `MegaNodeTree.kt:11`「keyBase64 是解密后的节点密钥」，`FilesViewModel.kt:263` `nodeMeta = node.providerMeta`）。目录为应用私有 `filesDir/downloads/tasks`（`FilesDirs.kt:11-15`），云备份与设备转移已排除（`core/ui/src/main/res/xml/backup_rules.xml:14-15`、`data_extraction_rules.xml:9-15`），但本机仍为明文：root 设备、调试导出、崩溃残留，后续新增备份规则即外泄 | 落盘剥离 fragment（`link` 只存 `handle`）；`key` 与 `passcode` 用 Android Keystore 派生密钥封装（`EncryptedFile` 或字段级 AES-GCM）；或仅内存保存、续传时重新粘贴链接；至少从 JSON 移除 `nodeMeta["key"]` 与 `passcode`，在 `resolveDownload` 时重新解析（片段见 2.1） | P1 |
| P1-2 | `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:304` | `Log.w("GithubMarkdown", "No activity to handle: ${request.url}")` 打印完整 URL（含查询串）。`shouldOverrideUrlLoading` 对任意 http(s) 链接生效（`:300` 直接 `Intent(Intent.ACTION_VIEW, request.url)`），页面内第三方链接若带 token / sign 查询串即进 logcat；logcat 又被诊断收集读取（`DiagnosticsCollector.kt:79-95`）并可外发（`SettingsScreen.kt:148-153`）。本次唯一「日志可能含令牌」的直接命中点 | 复用 `feature/files/src/main/java/com/saki/linkdeck/feature/files/provider/net/ProviderHttp.kt:28-37` 的 `redact()`（只保留 scheme://host/path），或本地 `url.substringBefore('?')`；`Log.w` 只打 host（片段见 2.1） | P1 |
| P1-3 | `feature/me/src/main/java/com/saki/linkdeck/me/diagnostics/DiagnosticsCollector.kt:23-28`（关联 `feature/me/src/main/java/com/saki/linkdeck/ui/screen/settings/SettingsScreen.kt:62,124-130,148-153`） | 四条脱敏正则只覆盖「键名 + 冒号或等号 + 值」形式的 authorization / token / api_key / secret / password / passwd / cookie / bearer、GitHub PAT、`Bearer <...>` 以及 40 位以上长串；不覆盖查询参数形式的签名与短令牌（sign / signature / a_bogus / x_bogus / wbi / wsSecret / wsauth / ttwid / key），例如 `wsSecret` 常为 32 位十六进制，低于 40 位阈值。报告经 SAF 保存（`:124-130`）与 `ACTION_SEND` 分享（`:148-153`，截断 60_000 字符）外发给第三方或工单系统 | 增补查询参数脱敏正则，并对整段 URL 先抹除 query；长串阈值降到 24 位并对 base64 / hex 单独匹配；外发前再跑一次 `redact`（正则见 2.1） | P1 |
| P2-4 | `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:334-339` | `IOException` 时 `Log.e("GithubMarkdown", "Resource load failed", e)`（`:335`）并把 `Log.getStackTraceString(e)` 作为 `WebResourceResponse` 正文回显给 WebView（`:336-339`）。异常消息与堆栈可能含主机名与完整 URL（OkHttp / `java.net` 异常），且页面 JS 可读取该 HTML | 正文改为固定文案（如「资源加载失败」），堆栈只进日志并先经 `redact`；或仅回显 `e.javaClass.simpleName` | P2 |
| P2-5 | `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:195-206`、`:324` | WebView 未显式关闭 Cookie（附录 A9 无命中），`mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW`，且 `shouldInterceptRequest` 把 WebView 请求头原样转发给 OkHttp（`:324` `.headers(request.requestHeaders.toHeaders())`）——若 WebView 曾持有某域 Cookie，会随请求外发。当前仅渲染公开 Release 说明，未见登录态来源，属纵深防御缺口 | `CookieManager.getInstance().setAcceptCookie(false)` 与 `setAcceptThirdPartyCookies(webView, false)`；`mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`；转发前剔除 `Cookie` / `Authorization` 头 | P2 |
| P2-6 | `feature/me/src/main/java/com/saki/linkdeck/me/diagnostics/DiagnosticsCollector.kt:79-95` | `ProcessBuilder("logcat", "-d", "-v", "time", "-t", "400")` 未加 `--pid`；Android 11+ 只能读到本应用日志，但低版本或调试构建可能读到其他进程行，且按 `contains(" E ")` / `linkdeck` / `FATAL` 过滤后 `.take(200)`，会把无关进程的错误行带入外发报告 | 加 `--pid=<Process.myPid()>`（或 `logcat --uid=<Process.myUid()>`），并在报告头注明日志来源 | P2 |
| P2-7 | `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/ModelDownloader.kt:143`、`:147` | 异常消息拼入完整下载 URL（`"下载地址不合法：" + url`、`"HTTP " + code + "（" + url + "）"`），经 UI 与通知展示。当前 `feature/tools/src/main/assets/enhance_models.json` 全为公开地址（`github.com/cysakiovo/saki-LinkDeck/releases/download/models-v1/…`、`models.linkdeck.oss-cn-hangzhou.aliyuncs.com/enhance/…`），无 token / signature / key=；若将来接入带签名镜像即泄漏 | 异常消息只保留 host + path 或文件名（`url.substringBefore('?')`） | P2 |
| P2-8 | `feature/live/src/main/java/com/saki/linkdeck/feature/live/platform/huya/HuyaParsers.kt:137-145` | `PlayUrl.url` 直接保留平台返回的完整地址（`:137` `line.str("url")`、`:138` `toHttps(raw)`、`:145` 追加 `ratio=`），`:141` `wsTimeEpochMs(raw)` 证明该地址带时效参数，同类参数可能含 `wsSecret` 类签名。当前该值仅在内存（`LiveViewModel.kt:55`），不入日志、不落盘、不进分享与通知（feature/live 无 Log / println / ACTION_SEND / NotificationCompat），但属「令牌载体」，任何未来打印都会泄漏 | 给 `PlayUrl` 增加 `redacted()`（`url.substringBefore('?')`）供日志与诊断使用；在 `LiveHttp.kt:14-19` 注释旁与 `LivePlatform.kt` 加「禁止打印 PlayUrl.url / 播放地址」守卫；若需持久化播放地址，先落脱敏形式 | P2 |
| P2-9 | `feature/live/src/main/java/com/saki/linkdeck/feature/live/platform/CustomUrlLivePlatform.kt:20-40`（关联 `feature/live/src/main/java/com/saki/linkdeck/feature/live/LiveViewModel.kt:181-185`） | 用户粘贴的自定义地址被原样用作房间 id 与标题（`LiveViewModel.kt:185` `LiveRoom(platformId = target.id, id = url, title = url, ownerName = "自定义地址")`），若地址带令牌查询串，会在房间标题与 UI 及任何未来的标题日志、分享、通知中暴露。仅内存 UI state，无落盘 | `title` 用 host 摘要（`url.substringAfter("//").substringBefore('/')`，`CustomUrlLivePlatform.kt` 已有同类写法），UI 展示截断查询串 | P2 |
| P2-10 | `core/ui/src/main/java/com/saki/linkdeck/ui/component/dialog/Dialog.kt:292` | `Log.d(TAG, "ConfirmDialog restore, visuals: $it")` 打印 `ConfirmDialogVisualsImpl` 全字段（`Dialog.kt:42-49`：title / content / isMarkdown / isHtml / confirm / dismiss）。当前调用方仅 `SettingsScreen.kt:122`、`:230`、`:251` 的固定文案且无输入框字段；但若未来确认框承载链接或提取码，将直接进日志 | 改打 `visuals.javaClass.simpleName` 或 `isMarkdown` / `isHtml` 等结构字段；或在 `toString()` 中排除 `content` | P2 |

### 2.1 建议改法片段

```text
# P1-1 TaskStore.encode() 落盘字段
link      -> 只存 handle（剥离 #fragment）
passcode  -> Keystore 封装后写入，或不落盘
nodeMeta  -> 移除 "key" 项，resolveDownload 时重新解析
```

```kotlin
// P1-2 GithubMarkdown.kt:304
Log.w("GithubMarkdown", "No activity to handle: " + request.url.toString().substringBefore('?'))
```

```text
# P1-3 DiagnosticsCollector.kt REDACTIONS 增补（命中键名 -> <redacted>）
(?i)(sign|signature|a_bogus|x_bogus|wbi|wssecret|wsauth|ttwid|sessdata|buvid3|buvid4|key|token|secret|auth)=[^&\s]+
```

## 三、已核查且无问题的项

| # | 核查范围 | 核查方法 | 结论 |
|---|---|---|---|
| 1 | 硬编码长字面量：全部扫描范围 | 附录 A2 | 命中全为 SharedPreferences / DataStore 键名、`@SuppressLint` 注解文本、B 站弹幕指令名、third_party glslang 头文件常量；无密钥 / token / 签名串 |
| 2 | 敏感关键字：全部扫描范围 | 附录 A4（cookie / token / authorization / password / secret / apikey / signature / a_bogus / ttwid / wbi） | 命中均为无关语义（`VideoDownloadManager` 取消 token 计数、`ThemeKeys` / `LinkDetector` 字符串 token 切分、`RetryController` 令牌桶）或注释；无真实值 |
| 3 | 直播凭据模型：`feature/live/src/main/java/com/saki/linkdeck/feature/live/platform/LivePlatform.kt:81-91` | 阅读 + `grep -rn 'CredentialProvider'` | `CredentialKind` / `LiveCredential` / `CredentialProvider` 齐备，唯一实现 `EmptyCredentialProvider`（`:86-91`）；注释「只接受用户自行提供的凭据；模块内不内置任何账号 / Cookie / 密钥」；无凭据落盘路径 |
| 4 | 签名算法：`feature/live/.../platform/LivePlatform.kt:170-179`、`platform/bilibili/BilibiliLivePlatform.kt:70` | 阅读 + `grep -rn 'override suspend fun sign'` | 斗鱼 `DouyuStreamSigner` 仅接口无实现（注释「属风控范畴；按红线本片不实现」）；B 站搜索降级注释「不实现 Wbi 签名」；全仓无签名串生成代码 |
| 5 | 测试 fixtures：`feature/files/src/test/resources/fixtures/mega/crypto-vector.json:42`、`feature/live/src/test/resources/fixtures/live/_meta/manifest.json:5`、`_meta/sanitize-rules.json:110-166` | `find` 定位 + 附录 A3 | 两处 fixtures 均只在 `src/test`（不进 APK）；manifest 明示「全部为合成脱敏样例」；huya `sFlvAntiCode` / `sHlsAntiCode` 为 `wsSecret=REDACTED&wsTime=6553F100&fm=REDACTED…`；真实凭证模式 0 命中 |
| 6 | 仓库配置（范围外但相关）：`sign.example.properties`、`.gitignore`、`gradle.properties`、`.github/workflows/release.yml:84` | 阅读 | 签名配置仅空值键（`KEYSTORE_FILE` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`）；`.gitignore` 忽略 `local.properties` / `sign.properties` / `*.jks` / `*.keystore` / `*.apk` / `*.aab` / `out/`；`gradle.properties` 无敏感键；CI 使用 `secrets.LINKDECK_KEYSTORE_BASE64`（不入库） |
| 7 | fixtures 自动化守卫（范围外但相关）：`scripts/live-fixtures-check.py:38`、`:42-52`、`:509`；`scripts/files-fixtures-check.py:9`、`:63-68` | 阅读 | 守卫脚本显式禁止 cookie / authorization / set-cookie / set-cookie2 / x-csrf-token 头与 signature / sign / a_bogus / x_bogus / kwscode / kwssectoken / ttwid / sessdata / buvid3 / buvid4 / passtoken / wssecret / wsauth / sflvanticoce / shlsanticoce / secret / access_token / refresh_token 等键；结论打印「无令牌/Cookie/签名/真实域名」 |
| 8 | 日志输出面：全部扫描范围 | 附录 A1 | 仅 12 处、6 个文件（明细见 8.1）；无 Timber、无 `printStackTrace`、无 `System.out` / `System.err` |
| 9 | native / python 日志：`native/enhance/src/main/cpp/enhance_log.h:10-12`、`:18-20`、`enhance_host_test.cpp`、`enhance_golden_test.cpp` | 阅读 + `grep -rn 'printf\|fprintf\|__android_log_print'` | 设备路径仅 `__android_log_print(ANDROID_LOG_*, "EnhanceNative", ...)`；`printf` / `fprintf` 全在宿主测试文件（不进设备运行路径）；无 URL / 凭证打印 |
| 10 | Python 视频链路：`app/src/main/python/linkdeck_video.py:7`、`:30-43`、`:85-86`、`:97-109`、`:299` | 阅读全文 | 注释「不读取、不写入任何账号或 Cookie；logger 静默，报错信息里的 URL 查询串会被抹掉」；`_QuietLogger` 接管 yt-dlp 日志；opts `quiet` / `no_warnings` / `logger`；登录类报错归一为 `login_required`；模块内无 `print` / `logging` 输出 |
| 11 | 通知面：`feature/files/.../work/DownloadNotificationController.kt:41-70`（`:52`、`:56-69`）；`feature/tools/.../enhance/EnhanceService.kt:291-292`、`:312-313`；`app/src/main/java/com/saki/linkdeck/video/VideoDownloadService.kt:75-81` | 阅读 | 通知内容为 `R.string` 固定文案 + 进度 / 速度 / 标题；无 URL、无凭证、无任务 JSON |
| 12 | `feature/tools/media/src/main`（20 个文件） | 逐文件执行附录 A1 / A4 / A6 | 零命中；仅 `MediaToolEngine.kt:160`（`StatFs(appContext.cacheDir.absolutePath…)`）与 `OutputPublisher.kt:24` / `:31`（`cacheDir` 临时文件 → MediaStore） |
| 13 | 持久化写入点：全部扫描范围 | 附录 A5 | 全部写入点为 UI 设置、主题、更新与公告缓存、裁剪与增强临时文件、任务 JSON（见 P1-1）；无 `EncryptedSharedPreferences`（当前无凭证需要加密） |
| 14 | 设置类偏好：`app/src/main/java/com/saki/linkdeck/TemplateApplication.kt:41`、`app/src/main/java/com/saki/linkdeck/ui/viewmodel/MainActivityViewModel.kt:21`、`core/data/.../data/repository/SettingsRepositoryImpl.kt:14`（键 `:19-59`）、`core/ui/.../ui/theme/Theme.kt:57`、`feature/live/.../settings/LiveDanmakuSettings.kt:10-14,32`、`feature/tools/.../enhance/EnhanceSettings.kt:14,20,27` | 阅读 | 键为 ui_mode / check_update / color_mode / miuix_monet / key_color / color_style / color_spec / enable_predictive_back / enable_swipe_dismiss / pager_interception_mode / enable_blur、弹幕开关 / 不透明度 / 在屏上限、增强线程数 / FP16；无账号 / Cookie / token |
| 15 | DataStore 键：`core/data/src/main/java/com/saki/linkdeck/data/settings/MePreferenceStore.kt:26`、`:27-40`、`:41-54`、`:61`；`core/data/src/main/java/com/saki/linkdeck/data/update/UpdatePrefs.kt:7-14` | 阅读 | 键为 readAnnouncementIds / announcementCacheJson / disclaimerAcceptedVersion / updateLastCheckEpochMs / updateEtag / updateIgnoredTag / updateCachedReleaseJson / notificationEnabled / languageTag / enhanceThreads / enhanceFp16 / enhanceBackend；无凭证键 |
| 16 | 任务 JSON 其余字段：`feature/files/.../data/TaskStore.kt:57-69`、`:79-108`、`:128-187` | 阅读 | 除 P1-1 的 link / passcode / nodeMeta 外，其余为 partPath / finalUri / checksumValue / errorMessage 等本地路径或固定文案；`save()` 先写 `<id>.tmp` 再 rename（`:57-69`） |
| 17 | 备份与设备转移：`app/src/main/AndroidManifest.xml:19-26`；`core/ui/src/main/res/xml/backup_rules.xml:13-15`；`core/ui/src/main/res/xml/data_extraction_rules.xml:9-10`、`:14-15` | 阅读 | `allowBackup="true"` 但任务 JSON 与分片被显式 exclude（注释「排除 M3 下载任务 JSON（含 Mega 分享/节点密钥）与分片文件」）；未排除的 `filesDir/video`、`filesDir/theme/bg`、DataStore `me.preferences_pb` 经核查无凭证 |
| 18 | 更新与公告缓存：`core/data/.../data/update/UpdateChecker.kt:24,27,36`；`UpdateRepository.kt:8-19`；`feature/me/.../me/announcement/AnnouncementRepository.kt:29-37,65-69,95-112,115`；`core/data/.../data/settings/MeCacheManager.kt:17-19,31-32` | 阅读 | 缓存内容为 GitHub 公开 release JSON（含 `browser_download_url` / `html_url`）与公告 JSON；公告双源 `raw.githubusercontent.com` 与 `cdn.jsdelivr.net`，注释「匿名请求，不带任何 token / Cookie」；缓存目录 `cacheDir/updates`、`okhttp`、`temp` |
| 19 | 视频任务：`core/common/src/main/java/com/saki/linkdeck/core/common/video/VideoDownloadManager.kt:21`、`:143`、`:160`、`:318-329`；`app/src/main/java/com/saki/linkdeck/video/ChaquopyVideoEngine.kt:53-58`、`:80`、`:95-118` | 阅读 | 注释「队列本身只在内存里；已完成列表在 install 时扫描 filesDir/video 恢复」；恢复时 `url = ""`、`thumbnailUrl = null`，视频 URL 不落盘；probe / download 结果不打印不落盘 |
| 20 | Mega 错误面：`feature/files/.../provider/mega/MegaErrorMapper.kt:9`、`:13-25`（`:19`）；`feature/files/.../download/DownloadEngine.kt:232`、`:238`、`:250-285`、`:354` | 阅读 + 对 `MegaApiClient.kt` grep 异常构造关键字（throw / Exception( / message） | 错误映射全为固定中文文案 + 数字码（如 `-14 -> "链接密钥无效"`）；落盘 errorMessage 只来自 error.code / error.message / 类名 / verified.kind.name / 固定文案，不含 URL、票据、密钥 |
| 21 | 票据与缓存不落盘：`feature/files/.../data/TaskModels.kt:23-26`；`provider/mega/MegaProvider.kt:46`；`provider/model/Models.kt:65-75` | 阅读 | 注释「票据不落盘：续传时重新 resolveDownload，已落盘分片保留」；`folderCache` 为内存 `ConcurrentHashMap`；files 模块无 SharedPreferences / DataStore、无 Mega 会话文件 |
| 22 | 拦截器：全部扫描范围 | 附录 A6 | 无 `HttpLoggingInterceptor`、无 `Level.BODY` / `HEADERS`；仅 `core/network/src/main/java/com/saki/linkdeck/core/network/HttpClient.kt:15-23`（OkHttp Cache 10MB + UA / Accept-Language）与 `feature/files/.../provider/net/ProviderHttp.kt:16-25,49-58`（UserAgent + RedactingLogInterceptor）；无拦截器记录请求头或完整 URL |
| 23 | 请求头外发面：`feature/files/.../download/SegmentFetcher.kt:35-41`；`provider/model/Models.kt:65-75`（`:67`）；`provider/mega/MegaProvider.kt:123`；`provider/direct/DirectHttpProvider.kt:91` | 阅读 + `grep -rn 'headers'` | `DownloadTicket.headers` 默认 `emptyMap()`，两个 provider 均显式传 `emptyMap()`；SegmentFetcher 仅复制 ticket 头并加 `Range`，当前下载请求不外发任何自定义头 |
| 24 | 网络错误文案：`feature/files/.../provider/net/ProviderHttp.kt:28-37,53`；`feature/live/.../net/LiveHttp.kt:28-45`；`SegmentFetcher.kt:45-51`；`core/data/.../data/update/HttpFetcher.kt:23-43`；`feature/me/.../me/update/UpdateDownloader.kt:40-95`（`:60`、`:84`） | 阅读 | 错误只带状态码（`"HTTP " + code`、`sha256 mismatch`）或 `LiveException.Http(code)` / `Network(e)`；files 日志经 `redact()` 只留 scheme://host/path；无查询串回显（例外见 P2-7） |
| 25 | B 站匿名 Cookie：`feature/live/.../platform/bilibili/BilibiliDanmaku.kt:215-217`、`:222`、`:241`、`:310-321`、`:333-346` | 阅读 | 注释「不记录任何令牌 / Cookie 到日志」；`anonymousCookie` 为 `@Volatile` 内存字段，取 `finger/spi` 的 `b_3` / `b_4` 拼 `buvid3=…; buvid4=…`（匿名访客指纹，非账号 Cookie）；`authBody` 仅发 wss 认证包；无落盘 |
| 26 | 崩溃上报：全仓（app / core / feature / native + gradle 配置） | 附录 A8 | 0 命中；无自动上报端点，诊断仅用户手动触发（`SettingsScreen.kt:124-130`、`:143-153`） |
| 27 | 诊断内容与 WebView 展示：`feature/me/.../me/diagnostics/DiagnosticsCollector.kt:16-20`、`:22`、`:30-36`、`:38-77`、`:97-103`；`core/ui/.../markdown/GithubMarkdown.kt:186-212`、`:316` | 阅读 | 诊断字段为版本 / 设备 / ABI / locale / 内存 / 存储 / 最近错误，无 ANDROID_ID / IMEI / 序列号 / 账号，末尾统一 `redact()`；WebView 仅渲染公开 Release 说明，`addJavascriptInterface`（`:211`）只暴露滚动回调，`assetLoader`（`:316`）优先本地资源，未见登录态来源 |

### 8.1 12 处日志调用明细（第三节第 8 条）

| 文件路径:行号 | 调用内容 | 判定 |
|---|---|---|
| `core/ui/src/main/java/com/saki/linkdeck/ui/component/dialog/Dialog.kt:179` | `Log.d(TAG, "handleResult: ${result.javaClass.simpleName}")` | 仅类名，无敏感值 |
| `core/ui/src/main/java/com/saki/linkdeck/ui/component/dialog/Dialog.kt:292` | `Log.d(TAG, "ConfirmDialog restore, visuals: $it")` | 见 P2-10 |
| `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:218` | `Log.w("GithubMarkdown", "Renderer terminated; crashed=${detail.didCrash()}")` | 仅布尔值 |
| `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:304` | `Log.w("GithubMarkdown", "No activity to handle: ${request.url}")` | 见 P1-2（完整 URL 含查询串） |
| `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:335` | `Log.e("GithubMarkdown", "Resource load failed", e)` | 见 P2-4（堆栈可能含主机名 / URL） |
| `core/ui/src/main/java/com/saki/linkdeck/ui/component/markdown/GithubMarkdown.kt:389` | `Log.e("GithubMarkdown", "WebView setup failed", e)` | WebView 初始化异常，不含 URL / 令牌 |
| `feature/files/src/main/java/com/saki/linkdeck/feature/files/provider/net/ProviderHttp.kt:53` | `Log.d(ProviderHttp.TAG, request.method + " " + ProviderHttp.redact(request.url.toString()))` | 已脱敏（`redact` 见 `:28-37`，丢弃 query 与 fragment） |
| `feature/photo/src/main/java/com/saki/linkdeck/photo/crop/state/DynamicCropState.kt:332` | 已注释掉的 `println` | 不执行 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceService.kt:110` | `Log.w(TAG, "前台服务到达系统时限，降级续跑：" + reason)` | 固定文案 + 系统原因，无凭证 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceService.kt:134` | `Log.w(TAG, "增强任务失败", t)` | 本地算子异常（增强链路无网络），可能含本地路径，无凭证 |
| `feature/tools/src/main/java/com/saki/linkdeck/feature/tools/enhance/EnhanceService.kt:265` | `Log.w(TAG, "startForeground 失败，降级为普通后台任务：" + (t.message ?: t.javaClass.simpleName))` | 系统异常，无凭证 |
| `native/enhance/src/main/java/com/saki/linkdeck/enhance/EnhanceNative.kt:136` | `Log.e(TAG, what, t)` | 本地算子异常，无凭证 |

## 四、未能核查的项与原因

| # | 未能核查的项 | 原因 | 建议补充手段 |
|---|---|---|---|
| 1 | 运行时日志实测（logcat 抓取、yt-dlp stderr、WebView 实际请求头） | 本次为只读静态审计：禁构建（`./gradlew`）、禁联网、无设备 | 测试机跑「下载 + 直播 + 更新 + 诊断导出」全流程，`adb logcat -v time > log.txt` 后按第二节逐条回归 |
| 2 | 第三方依赖内部日志（OkHttp 5.5.0、Chaquopy / yt-dlp、Media3 / ExoPlayer、系统 WebView） | 未审阅依赖源码与 AAR 行为；yt-dlp 虽被 quiet / no_warnings / `_QuietLogger` 约束，仍可能经 C 层 stderr 输出 | 运行时抓 logcat + 审阅 `app/build/python` 打包产物 |
| 3 | `native/enhance/src/main/cpp` 全部实现与 `third_party`（glslang） | 仅核查日志宏（`enhance_log.h:10-20`）与宿主测试文件，未逐行审阅算子实现 | 专项 native 审计（当前日志面仅 `EnhanceNative.kt:136` 与日志宏） |
| 4 | assets / res 内容逐字审阅（`app/src/main/assets/announcements.json`、`feature/tools/src/main/assets/enhance_models.json`、`res/values` 字符串） | 仅核查 URL 形态（模型清单全为公开地址、无 token / signature / key=），未逐字通读全部资源 | 补充对全部 assets / res 执行带查询串的 URL grep 并人工复核 |
| 5 | 备份规则实际生效（`adb backup` / 云备份 / 设备转移） | 禁构建、禁联网，无法实机验证；仅静态确认 `backup_rules.xml:14-15` 与 `data_extraction_rules.xml:9-15` 已 exclude 任务 JSON | 测试机执行 `adb shell bmgr backupnow` 或 `adb backup` 后检查产物是否含 `downloads/tasks` |
| 6 | `feature/files/src/main/java/com/saki/linkdeck/feature/files/provider/mega/MegaApiClient.kt` 与 `MegaCrypto.kt` 异常路径 | `MegaApiClient.kt` 对 throw / Exception( / message 的 grep 无命中，判定错误走 `ProviderResult` 码；未逐行通读全文 | 补充通读两文件，确认异常消息不含密钥 / URL（当前仅影响「异常消息是否含密钥」的完备性） |

## 附录：复核命令

```bash
# A0 范围文件清点
find app/src/main core/*/src/main feature/*/src/main feature/tools/media/src/main native/enhance/src/main -type f | wc -l

# A1 日志输出面
grep -rnE '(Log\.(d|i|w|e|v)|println|System\.out|System\.err|Timber\.|printStackTrace|logging\.|print\()' \
  app/src/main core/*/src/main feature/*/src/main feature/tools/media/src/main native/enhance/src/main \
  --include=*.kt --include=*.py

# A2 硬编码长字面量
grep -rnE '"[A-Za-z0-9_\-]{24,}"' <范围> --include=*.kt --include=*.py

# A3 fixtures 真实凭证模式（排除占位）
grep -rE '(wsSecret|ttwid|a_bogus|signature|SESSDATA|bili_jct|buvid3|buvid4)=[A-Za-z0-9_%.-]{4,}' \
  feature/files/src/test/resources/fixtures feature/live/src/test/resources/fixtures \
  | grep -viE 'REDACTED|invalid|example|placeholder'

# A4 敏感关键字
grep -rniE 'cookie|token|authorization|password|secret|apikey|api[_-]?key|signature|a_bogus|ttwid|wbi' <范围> --include=*.kt --include=*.py

# A5 持久化写入点
grep -rn 'getSharedPreferences|PreferenceDataStoreFactory|EncryptedSharedPreferences|writeText|appendText|FileOutputStream|createNewFile' <范围> --include=*.kt

# A6 网络拦截器与日志级别
grep -rn 'HttpLoggingInterceptor|Level\.(BODY|HEADERS|BASIC)|Interceptor' <范围> --include=*.kt

# A7 请求头构造
grep -rn 'headers' feature/files/src/main --include=*.kt

# A8 崩溃上报 SDK
grep -rniE 'crashlytics|sentry|bugly|acra|firebase|appcenter' app core feature native gradle

# A9 WebView Cookie 管理
grep -rn 'CookieManager' core/ui/src/main app/src/main
```

## 五、处置结果（2026-12-08）

| 编号 | 处置 | 改动 |
|---|---|---|
| P1-1 | 接受现状，记 Q88 | 未改代码；README「已知限制」写明，1.1 上 Keystore 字段级加密 |
| P1-2 | 已修 | `core/ui/.../markdown/GithubMarkdown.kt`：日志只打 `request.url.host`，不再打完整 URL |
| P1-3 | 已修 | `feature/me/.../diagnostics/DiagnosticsCollector.kt`：新增整段 URL 查询串抹除正则；键名补 `sign/signature/a_bogus/x_bogus/wbi/wssecret/wsauth/ttwid/key` 并加 `\b` 边界；长串阈值 40 → 24 |
| P2-4 | 已修 | `GithubMarkdown.kt`：异常只记类名，堆栈不入日志，回显正文改固定文案 |
| P2-5 | 已修 | `GithubMarkdown.kt`：`setAcceptCookie(false)` + `setAcceptThirdPartyCookies(false)`；`MIXED_CONTENT_NEVER_ALLOW`；转发头剔除 `Cookie` 与 `Authorization` |
| P2-6 | 已修 | `DiagnosticsCollector.kt`：logcat 加 `--pid=${Process.myPid()}`，只取本进程 |
| P2-7 | 已修 | `feature/tools/.../enhance/ModelDownloader.kt`：异常消息里的 URL 用 `substringBefore('?')` 去掉查询串 |
| P2-8 | 接受现状 | `feature/live/.../huya/HuyaParsers.kt`：PlayUrl 只在内存，已加禁止打印守卫注释 |
| P2-9 | 已修 | `feature/live/.../LiveViewModel.kt`：自定义地址标题改用 host，不再把整段粘贴地址当房间名 |
| P2-10 | 已修 | `core/ui/.../dialog/Dialog.kt`：只记 `visuals` 类名，不记确认框全文案 |

第四节「未能核查的项」（运行时 logcat、第三方依赖内部日志、native cpp 全量、assets/res 逐字、备份实机验证、MegaApiClient / MegaCrypto 异常路径）转入 M7 真机清单。
