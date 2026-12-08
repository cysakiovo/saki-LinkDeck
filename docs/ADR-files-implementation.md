# ADR-003 实施记录：M3 文件/网盘 Slice 1（v1.0.0）

- **状态**：已实现（Slice 1）
- **日期**：2026-12-08
- **分支**：m3-files（基线 origin/m0-skeleton @ 9a735db）
- **权威设计**：[ADR-file-provider.md](ADR-file-provider.md)（ADR-003）。本文只记录实现决策、与 ADR 的偏差、推迟项、已知限制与真机待验证清单。
- **行为事实来源**：[pandl-behavior.md](pandl-behavior.md)（只取行为，不取代码）。本模块未复制或改写任何外部网盘下载项目的代码；Mega 匿名接口按公开协议自行实现。
- **许可证红线**：PanDL（无 LICENSE）与 link-downloader 不取用任何代码、注释、类结构或图标。

---

## 1. 落地结构

全部代码落在 :feature:files 内部四个包，Provider 层不依赖 UI 与 WorkManager。

| 包 | 内容 |
| --- | --- |
| provider | LinkProvider、ProviderId、ProviderCapabilities、ProviderRegistry、PlannedProvider、model/Models.kt、result/ProviderResult.kt、result/ProviderErrorMapper.kt、detect/{UrlNormalizer, PasscodeExtractor, LinkDetector}、net/ProviderHttp、direct/{DirectHttpProvider, ContentDispositionParser}、mega/{MegaProvider, MegaApiClient, MegaLinkParser, MegaNodeTree, MegaCrypto, MegaErrorMapper} |
| download | DownloadEngine、DownloadPlanner、SegmentFetcher、ProgressTracker、IntegrityVerifier、RetryController（含 StallDetector、SpeedLimiter）、DownloadControl（含 DownloadController、DownloadListener） |
| data | TaskModels、TaskStore、FilesDirs（含 FilesRepository）、fs/{FileSystemGateway, FileNameResolver} |
| work | DownloadWorker、DownloadWorkScheduler、DownloadNotificationController、DownloadActionReceiver、TaskActions、ForegroundBudget、DeleteTombstones |
| 模块根 | FilesScreen、FilesViewModel |

规模：main 41 个 .kt / 4,366 行；test 16 个 .kt / 1,171 行；res/values/strings.xml 54 个字符串键；库 AndroidManifest 声明权限、dataSync 前台服务类型与通知动作接收器（库 manifest 合并进 app，不需要改 app/**）。

---

## 2. 实现决策（相对 ADR 的落地口径）

| 编号 | 决策 | 理由 |
| --- | --- | --- |
| I1 | 任务与分片状态用私有目录 JSON（filesDir/downloads/tasks/<id>.json，kotlinx-serialization-json 的 JsonElement 树手工编解码），不引入 Room | 避免 KSP 插件改动根构建脚本；任务量极小；JSON 库已在 catalog 中 |
| I2 | 分片落盘为私有目录 <name>.part（RandomAccessFile 预分配 + 按偏移随机写，存明文），全部完成后顺序复扫校验，再转存 MediaStore Downloads（IS_PENDING 流程） | MediaStore OutputStream 不支持随机写；校验必须在改成正式名之前 |
| I3 | 打开/分享用任务 JSON 记录的 content Uri + FLAG_GRANT_READ_URI_PERMISSION，不用 FileProvider | 产物已在 MediaStore，无需再暴露私有目录 |
| I4 | 票据不落盘：续传时重新 resolveDownload（过期前 60 秒或收到 401/403/410 时刷新），已落盘分片保留 | ADR §3.3；避免把临时直链写进磁盘 |
| I5 | 通知用框架 android.app.Notification.Builder + NotificationManager，不引入 androidx.core | catalog 无 core 别名；minSdk 31 的框架 API 已足够 |
| I6 | 每任务一个唯一 Work（files-download:<id>，后台续传加 :bg 后缀；ExistingWorkPolicy.KEEP；NetworkType.CONNECTED；指数退避 10 秒） | ADR §3.7 |
| I7 | Android 15 dataSync 6 小时上限：Worker 内用 ForegroundBudget（5h45m 阈值）看门狗主动降级为普通后台 Work 续传，通知改文案，进度不丢 | ADR N1；系统的 onTimeout 是 Service 回调，Worker 侧主动降级更可控 |
| I8 | DownloadController.tryBegin 保证同一任务只有一个 Worker 真正执行；DeleteTombstones 防止运行中的 Worker 把已删除任务写回 | 避免重复下载与脏写 |
| I9 | Provider 接口增加 normalize(url): String? 与 extractKey(url): String?；DownloadTicket 增加 fileName | 检测器需要规范化结果与密钥；探测到的文件名要传给落盘 |
| I10 | 注册顺序：123 / 百度 / 夸克占位 → Mega → 直链 | 直链兜底必须最后，否则会吞掉网盘链接 |
| I11 | Provider 的 OkHttpClient 改为惰性工厂（httpFactory），单测可零网络构造 Provider | 纯 JVM 单测不能初始化 okhttp-android 的 Platform |
| I12 | 不依赖 :core:network，在 :feature:files 内自建 OkHttpClient（UA 拦截器 + 脱敏日志拦截器；connect 20s / read 60s / write 30s） | m2-video 正在改 :core:network |

---

## 3. 每个 Provider 的接口与凭据结论

| Provider | id | 能力声明 | 接口事实 | 凭据结论 |
| --- | --- | --- | --- | --- |
| Mega | mega | requiresLogin=false、anonymousListDir=true、supportsFolder=true、supportsRange=true、maxConnections=4、checksumKind=MEGA_MAC、implemented=true | POST https://g.api.mega.co.nz/cs?id={递增序号}（文件夹请求加 &n={folderHandle}），请求体为单元素 JSON 数组。文件信息 {"a":"g","p":handle,"ssm":1}；文件夹 {"a":"f","c":1,"ca":1,"r":1} → f[{h,p,t,a,k,s,ts}]；下载地址 {"a":"g","g":1,"ssl":2,"p":handle} 或 {"a":"g","g":1,"ssl":2,"n":nodeHandle} → g / s / at / e | 匿名即可，不需要账号、Cookie、token 或任何内置密钥。链接 fragment 里的 32 / 16 字节密钥只用于自研解密，不出现在日志、通知与 UI（UI 用 ProviderHttp.redact 去掉 query 与 fragment） |
| 普通直链 | direct-http | requiresLogin=false、anonymousListDir=false、supportsFolder=false、supportsRange=true、maxConnections=8、checksumKind=SHA256（仅当节点自带 64 位 hex 时校验）、implemented=true | HEAD 探测 Content-Length / Accept-Ranges / Content-Disposition；HEAD 失败或非 2xx 时退化为 Range: bytes=0-0 的 GET（206 读 Content-Range 总长）；不支持 Range 时 maxConnections=1；URL 规范化去掉片段、补协议、拒绝非 http 协议与内网/回环/链路本地地址 | 无凭据。401/403 交给引擎按票据过期处理并重新探测（未实现补 Referer 重试，见 §7） |
| 123 | pan123 | plannedLoginOnly（implemented=false、requiresLogin=true、maxConnections=1） | 仅占位：matches 覆盖 123pan.com / 123865.com / 123684.com / 123912.com；parseShare 等方法全部返回 Unsupported | 结论：匿名可列目录，取直链必须登录。v1.0.0 不实现，UI 显示「暂不支持，需要登录」 |
| 百度 | baidu | plannedLoginOnly | 仅占位：pan.baidu.com / yun.baidu.com / bpan.baidu.com | 结论：取直链必须登录且可能需要验证码。v1.0.0 不实现 |
| 夸克 | quark | plannedLoginOnly | 仅占位：pan.quark.cn / drive.quark.cn | 结论：必须登录，且分享文件需要临时转存。v1.0.0 不实现 |

错误分类（引擎与 UI 只依据分类行动，不解析 message 文本）：

- Mega（MegaErrorMapper）：-8 → Expired；-9 → Failure(MEGA_ENOENT)；-10 / -15 → NeedsLogin；-14 → MEGA_EKEY；-16 → MEGA_EBLOCKED；-17 → RateLimited；-2 / -11 → 不可重试 Failure；-1 / -3 / -4 / -6 / -18 / -24 → 可重试 Failure（指数退避 + 抖动；API 客户端最多 3 次，下载单片最多 6 次）；其余 → 不可重试 Failure。
- HTTP（ProviderErrorMapper）：401 / 403 → 不可重试 Failure(HTTP_AUTH_n)；404 → HTTP_NOT_FOUND；410 → Expired；429 / 503 / 509 → RateLimited（遵守 Retry-After）；5xx → 可重试；其它 4xx → 不可重试。

---

## 4. Mega 解密自研实现要点（ADR §5.3）

只用 javax.crypto，不引入官方 C++ SDK、BouncyCastle 或 Tink。

1. **链接解析**（MegaLinkParser）：新式 /file/<handle>#<key>、/folder/<handle>#<key> 与旧式 #!<handle>!<key>、#F!<handle>!<key>，域名 mega.nz 与 mega.co.nz；normalize 保留 fragment。
2. **密钥拆分**（MegaCrypto.FileKey.fromLinkKey，32 字节）：aesKey = k[0:16]、nonce = k[16:24]、metaMac = k[24:32]；文件夹分享密钥取 16 字节。
3. **CTR 流式解密**（CtrCipher）：计数器块 = nonce(8) ‖ 大端 8 字节块序号（块序号 = 绝对偏移 >>> 4），密钥流由 AES/ECB/NoPadding 加密计数器块得到，再按块内偏移逐字节 XOR。支持任意起始偏移，因此分片与解密正交、任意分片可独立解密；DecryptingInputStream 提供 64 KiB 缓冲的流式包装。
4. **属性解密**：AES/CBC/NoPadding 零 IV，去尾部 NUL，要求结果是 JSON 对象；parseAttributeName 取 n 字段。
5. **节点密钥解包**（decryptNodeKey）：k 字段形如 <handle>:<base64url>，用父节点密钥做 AES/ECB/NoPadding 解密。文件夹树第 1 轮用分享密钥，之后最多两轮用父节点密钥，并以「属性解密后是合法 {"n":…} JSON」作为候选密钥校验（try-and-validate）；无法验证的节点保持 name 与 keyBase64 为 null。
6. **MAC**（MacAccumulator）：对密文做零 IV 的 AES-CBC-MAC（acc ^= block → acc = AES-ECB(acc)，尾块补零，空数据返回 8 个零字节），再把 16 字节结果前后 8 字节异或折叠，与节点密钥的 metaMac 比对。
7. **校验时机**：全部分片完成后顺序复扫 .part，用 CtrCipher 把明文重新加密成密文再算 MAC（IntegrityVerifier）。失败即删除 .part、任务落 FAILED(CHECKSUM_MISMATCH)、不落正式名、不自动重试（ADR §3.4）。metaMac 全零时视为条件式校验（conditional=true）并跳过。
8. **目录节点**不可直接下载（resolveDownload 对 isDir 返回 Unsupported）。

**测试向量来源**：feature/files/src/test/tools/GenMegaVectors.java（纯 JDK + javax.crypto，固定种子 20261208L，独立实现 CTR / CBC-MAC / 属性加密 / 密钥包裹，不复用被测代码）生成 mega/crypto-vector.json 与 mega/folder-nodes.json。所有向量 dependsOnExternalResource=false，测试失败即「实现错误」，不存在「链接失效」歧义；真实 Mega 链接的行为列入 §9 真机待验证清单。

---

## 5. 下载引擎实现要点（ADR §3）

- **分片**：连接数 = min(capabilities.maxConnections, ticket.maxConnections, 用户设置, 硬上限 8)；文件 < 1 MiB、不支持 Range 或大小未知 → 单片（未知大小为 openEnded）；否则均分且每片 ≥ 1 MiB。续传时若已有布局与总大小自洽则复用，否则重排。
- **续传**：每 2 秒把分片已写入长度写回任务 JSON；被杀或断网后按已落盘长度续传；.part 被删除时丢弃旧偏移。
- **票据刷新**：过期前 60 秒或收到 401 / 403 / 410 时重新 resolveDownload；Range 被忽略（返回 200 且偏移 > 0）时重置为单片重跑一次。
- **重试与卡死**：单片独立计数，指数退避带抖动（上限 30 秒，最多 6 次）；429 / 503 / 509 遵守 Retry-After；StallDetector 30 秒无字节进展即断开重连该片；其它 4xx 永久失败；NeedsLogin → 任务落 PAUSED 并提示。
- **空间**：要求 size + max(5%, 64 MB)（未知大小按 64 MB 预留），不足立即 FAILED(NO_SPACE)。
- **落盘**：MediaStore.Downloads + RELATIVE_PATH=Download + IS_PENDING，重名依次追加 " (1)"、" (2)"；完成后删除 .part，并把 content Uri 与最终文件名写入任务 JSON。
- **调度**：CoroutineWorker + setForeground(ForegroundInfo(…, FOREGROUND_SERVICE_TYPE_DATA_SYNC))；通知显示进度、速度与暂停/取消（或继续/取消）动作；POST_NOTIFICATIONS 未授权时降级为应用内进度；不做悬浮窗。

---

## 6. 测试、fixtures 与脱敏自检

- **单元测试**：feature/files/src/test/java 下 16 个文件 / 15 个测试类，JUnit 4，不发起任何网络请求、不构造 OkHttpClient、不触碰 Android 类。覆盖 UrlNormalizer、ContentDispositionParser、LinkDetector、ProviderRegistry / PlannedProvider、MegaLinkParser、MegaCrypto、MegaNodeTree、MegaErrorMapper、ProviderErrorMapper、MegaProvider.parseShare、DownloadPlanner、ProgressTracker、RetryController / StallDetector、IntegrityVerifier、TaskStore。
- **本地验证**：kotlinc（K2JVMCompiler 2.4.20 + compose 编译器插件 + android.jar 37）编译 main + test 零错误；org.junit.runner.JUnitCore 运行结果 OK (68 tests)。CI 的 build.yml 只执行 :app:assembleDebug，不执行任何 test 任务，因此单测结论来自本机验证，未纳入 CI 门禁（见 OPEN_QUESTIONS.md Q25）。
- **fixtures**（feature/files/src/test/resources/fixtures）：
  - mega/crypto-vector.json：4 组明文（4099 / 17 / 4096 / 0 字节）+ 2 组节点密钥包裹
  - mega/folder-nodes.json：根目录、子目录、两个文件、1 个诱饵节点
  - mega/error-codes.json：16 个错误码分类用例
  - direct/probe-headers.json：Content-Disposition 7 例、sanitize 4 例、URL 取名 4 例
  - direct/url-normalize.json：13 例，含拒绝 ftp / file / 回环 / 内网 / 链路本地 / localhost / [::1] / 非法 URL
- **脱敏自检**：scripts/files-fixtures-check.py 校验 5 个文件齐全、合法 JSON、schema 与 kind 固定、dependsOnExternalResource 必须为 false、字段白名单与必需字段、键名与取值黑名单（cookie / token / secret / passw / session / signature / sign / auth / credential / account / user / email / phone / apikey / bearer 及对应值形态）、Base64 字段长度、句柄格式、URL 主机白名单（example.com / example.org / example.net / mega.nz / mega.co.nz）与向量自洽。本机 python3 运行结果：fixtures check OK: 5 个文件, 60 个用例条目（exit 0）。

---

## 7. 与 ADR 的偏差与推迟项

| 项 | ADR 期望 | 本片状态 |
| --- | --- | --- |
| 动态再切分（慢片尾部切给空闲连接） | §3.2 可选 | 未实现，只做初始均分 |
| 全局同时任务数上限（默认 2，可设 1~3） | §3.2 | 未实现，每任务一个 Work，无队列上限 |
| 全局限速 token bucket | §3.2 默认关闭 | SpeedLimiter 已写但未接线 |
| 直链 401 / 403 补 Referer 重试 | pandl-behavior §3.6 | 未实现，改为按票据过期重新探测 |
| 直链 sha256 自动获取 | §2.6 可选 | 未实现，仅在节点自带 64 位 hex 校验值时校验 |
| SAF 指定目录 | §3.6 / N5 | 推迟，只支持 MediaStore Downloads |
| Room | §3.1 | 按 lead 口径改为私有目录 JSON |
| 123 / 百度 / 夸克实现 | §2.6 T2 / T3 | v1.0.0 只占位 |
| 登录 / 扫码 / 凭证存储 / 临时转存 / 验证码 / 剪贴板监听 | D6 / D7 / §1.4 | 不做，仅保留接口占位 |
| 批量下载队列策略、后台无通知下载 | §1.4 | 不做 |

---

## 8. 已知限制

1. LinkDetector 按「域名状 token」识别链接，形如 文件.txt 的文件名也会被识别为候选链接（规范化阶段会拒绝或交给直链 Provider）。
2. 任务 JSON 持久化 nodeMeta，其中包含 Mega 分享密钥与节点密钥（文件夹内节点续传必须重建节点密钥）。文件位于应用私有目录 filesDir/downloads/tasks，不出现在日志、通知与 UI；删除任务会同时删除 JSON 与 .part。是否需要「一键清除任务记录」或备份排除，见 OPEN_QUESTIONS.md Q21。
3. MediaStore Downloads 落盘在部分 OEM 上重名探测可能与实际写入竞争，已用「查重 + IS_PENDING」降低概率，真机需验证（Q23）。
4. 未做动态再切分与全局队列上限，多任务同时下载会各自占满连接数。
5. 通知动作（暂停 / 继续 / 取消）依赖 BroadcastReceiver + goAsync，进程被杀后靠 WorkManager 恢复。
6. 未接入应用内设置：连接数、并发任务数、限速都是常量默认值。
7. 单测未覆盖依赖 Android 的路径（MediaStore、通知、WorkManager、前台服务），这些只有真机验证。

---

## 9. 真机待验证清单

1. Mega 匿名单文件链接：识别 → 解析 → 下载 → 解密 → MAC 校验 → 落盘 → 打开 / 分享。
2. Mega 匿名文件夹链接：节点树（多层子目录、无法解密的节点）、客户端分页（每页 100）、目录内文件下载（父节点密钥解包路径）。
3. Mega 错误分类：链接失效（-9）、密钥错误（-14）、限流（-17）、过期（-8）的提示是否正确。
4. 直链：HEAD / Range 探测、Content-Disposition 文件名（含 filename* 与路径穿越）、不支持 Range 时的单连接、未知大小、Range 被忽略。
5. 分片续传：下载中途杀进程、断网、暂停 / 继续、取消、票据过期刷新后保留已落盘分片。
6. Android 15（targetSdk 37）dataSync 前台服务 6 小时 / 24 小时上限：ForegroundBudget 主动降级与后台续传是否无缝、进度是否不丢（Q22）。
7. POST_NOTIFICATIONS 拒绝时降级为应用内进度；授权后通知进度与动作按钮。
8. MediaStore Downloads 落盘、重名 " (1)"、IS_PENDING 期间崩溃的清理、ACTION_VIEW / ACTION_SEND 分享。
9. 空间不足（NO_SPACE）提示、校验失败（CHECKSUM_MISMATCH）删除 .part 且不落正式名。
10. 123 / 百度 / 夸克链接显示「暂不支持，需要登录」而不是消失。

---

## 10. 需要 lead 注意

1. 未改动任何禁区文件：settings.gradle.kts、根 build.gradle.kts、app/**、.github/workflows/**、:core:*、其它 :feature:* 均未触碰；app manifest 无需改动（库 manifest 合并已覆盖权限与 dataSync 前台服务类型）。
2. 共享文件只做追加：gradle/libs.versions.toml（新增 work 版本与 androidx-work-runtime-ktx 别名，未加 plugin 别名、未改已有条目）、THIRD_PARTY_NOTICES.md、docs/OPEN_QUESTIONS.md、docs/BASELINE.md。
3. catalog 增量可能与其它分支冲突，合并时只需保留本分支新增的两行（Q24）。
