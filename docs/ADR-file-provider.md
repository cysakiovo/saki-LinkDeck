# ADR-003：M3 文件/网盘 Provider 架构（v1.0.0）

- **状态**：草案（需用户拍板的项见 §8）
- **日期**：2026-12-08
- **范围**：M3「文件 Tab」——粘贴分享链接 → 文件树 → 下载直链 → 落盘。不改动 M0 已定内容。
- **相关文档**：[pandl-behavior.md](pandl-behavior.md)（外部可观测行为事实，本文所有「参考行为」都指向它）、[licenses-audit.md](licenses-audit.md)（许可证判定口径与依赖登记要求）、[tools-inventory.md](tools-inventory.md)（现有代码位置）
- **许可证红线**：本文只写我们自己的设计。PanDL（无 LICENSE）与 link-downloader（GPL-3.0）的任何源码片段、注释、类结构、图标与各平台 logo 一律不引用；需要外部行为时只引用 pandl-behavior.md 的事实记录。

---

## 1. 决策与理由

### 1.1 决策清单

| 编号 | 决策 | 一句话理由 |
|---|---|---|
| **D1** | v1.0.0 首批 Provider = **Mega + 普通 http/https 直链** | 严格免登录，贴合用户「无需登录、无需会员」的原始诉求；调研确认只有 Mega 能匿名拿到下载直链（pandl-behavior.md §1、§2） |
| **D2** | 123 / 百度 / 夸克归入**需登录梯队**，v1.0.0 只落接口契约与 UI 占位，不实现 | 三家取直链都必须登录；夸克还必须临时转存；范围与风险远超 v1.0.0 |
| **D3** | Provider 用**能力声明**驱动 UI（是否需登录/需转存/限连接数/需验证码） | 让未实现梯队能在 UI 上显示「暂不支持」而不是消失，后续接入不改 UI 结构 |
| **D4** | 下载走 **WorkManager + 前台服务（dataSync 类型）+ 通知栏**，不做悬浮窗 | 用户已拍板取消悬浮窗；前台服务是后台长任务的唯一可靠形态 |
| **D5** | Mega 解密**自研**（AES-CTR 流式解密 + MAC 校验），不引入官方 C++ SDK | 需求面极小（仅公开链接下载），官方 SDK 需 NDK/JNI 且无 Maven 构件；详见 §5 |
| **D6** | v1.0.0 **不做扫码登录、不存储任何账号凭证**，只预留接口与「粘贴凭证」入口 | 首批免登录不需要；扫码链路长且依赖非公开接口 |
| **D7** | 临时转存若将来启用，必须「事前显式告知 + 必定清理 + 失败可兜底」 | 转存是对用户网盘的写操作；约束见 §6 |

### 1.2 D1 的理由

1. 用户原话是「无需登录，无需会员」。调研结论（pandl-behavior.md §1）：百度、夸克、123 都是**列目录可匿名、取直链必须登录**；夸克只允许下载自己网盘里的文件，别人分享必须临时转存。真正免登录的只有 Mega。
2. 直链 Provider 成本极低（HEAD/Range 探测 + 流式下载），同时是所有 Provider 的兜底：用户粘贴任意 http(s) 链接都能有结果，不会出现「粘贴了但没反应」。
3. Mega 的匿名能力覆盖两种形态（单文件链接、文件夹链接），一个 Provider 就能验证「识别 → 文件树 → 直链 → 校验」整条链路，是验证架构的最佳样本。

### 1.3 替代方案与取舍

| 方案 | 优点 | 缺点 | 取舍 |
|---|---|---|---|
| **A. Mega + 123 作为首批**（调研阶段的推荐） | 123 接口规整、能覆盖国内主流分享；列表匿名 | 需要登录（token/粘贴）、有「分享者流量不足 → 转存」回退、需要凭证存储与失效处理；与「无需登录」诉求直接冲突；v1.0.0 工期与风险显著上升 | **不采纳为 v1.0.0**，改为 v1.1 首选（接口契约先留好，见 §2.6） |
| **B. 只做 Mega** | 范围最小 | 用户粘贴非 Mega 链接时完全没有结果，体验像「不支持」；直链 Provider 增量成本极低 | 不采纳，直链一并做 |
| **C. 四家全上，照 PanDL 行为做** | 功能最全 | 触许可证红线（PanDL 无 LICENSE）；登录 + 转存 + 验证码 + 会员限速 + 风控面全部压进 v1.0.0 | **拒绝** |

### 1.4 v1.0.0 明确不做

- 任何账号登录、扫码、凭证持久化（D6）。
- 临时转存写入用户网盘（D7 只定约束，不实现）。
- 图片验证码交互。
- 按会员等级调整连接数。
- 剪贴板监听自动弹窗、托盘、单实例（桌面行为；安卓端不适用）。
- 多链接批量识别（可作为增强项，见 §8.2 N6）。

---

## 2. Provider 抽象

### 2.1 分层与职责边界

```
UI（:feature:files）
  └─ ProviderRegistry（按链接选 Provider、按能力决定 UI 形态）
       └─ LinkProvider（接口；每个网盘一个实现）
            └─ :core:network（OkHttp、Cookie、JSON、Range 客户端）
下载引擎（:core:download）
  └─ 只依赖 LinkProvider 接口与模型，不认识任何具体网盘
```

硬性边界：

- Provider **不写文件、不弹 UI、不直接操作 WorkManager**；只做「识别 / 列树 / 换直链 / 声明能力 / （将来）登录与清理」。
- Provider 内的所有网络细节（域名、路径、字段名、错误码）集中在该 Provider 的 `api` 子包，**本文不记录任何平台私有接口细节**，那些事实留在 pandl-behavior.md §3。
- Provider 方法全部 `suspend`、可重入（列目录可重复调用）、不抛未分类异常——所有失败必须映射为 `ProviderResult`。

### 2.2 核心模型（仅名称与职责）

| 类型 | 职责 |
|---|---|
| `DetectedLink` | 链接识别结果：`providerId`、`rawText`、`normalizedUrl`、`passcode?`、`decryptionKey?`、`sourceOffset`（在粘贴文本中的位置，便于 UI 高亮） |
| `ShareRef` | 解析后的分享句柄：`providerId`、`shareId`、`passcode?`、`rootNodeId`、`displayName`、`expiresAt?`、`providerMeta`（不透明键值，Provider 自用） |
| `RemoteNode` | 远端节点：`id`、`name`、`isDir`、`size`、`mtime`、`path`、`checksum?`、`providerMeta` |
| `NodePage` | 分页结果：`items`、`nextCursor?`（支持大目录懒加载，不一次性拉全树） |
| `DownloadTicket` | 下载票据：`url`、`headers`、`expiresAt?`、`size`、`supportsRange`、`maxConnections`、`checksumExpectation?`、`decryptSpec?` |
| `DecryptSpec` | 解密规格（Mega 用）：密钥/计数器/校验材料；下载管线据此在落盘前解密 |
| `ChecksumExpectation` | 校验期望：`kind`（SHA256 / MD5 / CRC64 / MEGA_MAC / NONE）、`value`、`conditional`（Mega 的校验是条件式） |
| `TempSaveHandle` | 临时转存句柄：`providerId`、`tempFileId`、`tempDirId`、`createdAt`、`state`（v1.0.0 不产生，仅预留） |
| `ProviderCapabilities` | 能力声明，见 §2.4 |
| `ProviderResult<T>` | 统一结果，见 §2.5 |

### 2.3 LinkProvider 接口契约

```kotlin
interface LinkProvider {
    val id: ProviderId
    val displayName: String
    val capabilities: ProviderCapabilities

    /** 纯本地判断，不发网络请求 */
    fun matches(url: String): Boolean

    /** 识别链接并（必要时）校验提取码/密钥；缺提取码时返回 NeedsPasscode */
    suspend fun parseShare(link: DetectedLink): ProviderResult<ShareRef>

    /** 列目录；cursor 为空表示根；大目录必须分页 */
    suspend fun listDir(share: ShareRef, parentId: String?, cursor: String?): ProviderResult<NodePage>

    /** 换取下载直链；可能在内部触发（将来的）临时转存 */
    suspend fun resolveDownload(share: ShareRef, node: RemoteNode): ProviderResult<DownloadTicket>

    /** 以下为需登录梯队预留，v1.0.0 默认实现返回 Unsupported */
    suspend fun login(credential: CredentialInput): ProviderResult<AccountInfo>
    suspend fun cleanupTemp(handle: TempSaveHandle): ProviderResult<Unit>
}
```

契约要求：

1. `parseShare` 失败必须区分「链接失效」「提取码错误」「需要登录」「需要验证码」「限流」，不得合并成通用错误。
2. `listDir` 不得一次性拉取整棵树；目录展开按需分页，UI 侧做懒加载。
3. `resolveDownload` 返回的 `expiresAt` 必须可信：引擎据此在过期前主动刷新；刷新时**不重下已完成分片**。
4. 任何 Provider 都不得缓存用户凭证到内存以外的明文位置；日志、崩溃报告、通知内容里禁止出现 URL 中的密钥、token、cookie。
5. Provider 不得自行决定并发连接数上限以外的调度策略；连接数由 `capabilities.maxConnections` 与用户设置共同决定（§3.2）。

### 2.4 ProviderCapabilities 能力声明

| 字段 | 含义 | UI/引擎用途 |
|---|---|---|
| `requiresLogin` | 取直链是否必须登录 | 未登录时 UI 直接提示「该网盘需要登录，暂不支持」，不发起请求 |
| `anonymousListDir` | 列目录是否可匿名 | 决定「只读浏览」是否可用 |
| `requiresTempSave` | 是否必然写入用户网盘 | 触发 §6 的告知与清理流程 |
| `mayRequireTempSave` | 特定条件下才转存 | 同上，但按需触发 |
| `maxConnections` | 平台允许/建议的最大连接数 | 引擎取 min(平台, 用户设置, 全局上限) |
| `requiresCaptcha` | 可能弹图片验证码 | UI 预留验证码输入位 |
| `supportsFolder` | 是否支持文件夹链接 | 决定是否显示文件树 |
| `supportsRange` | 直链是否支持断点续传（未知时由探测决定） | 决定分片策略 |
| `checksumKind` | 自带校验类型 | 决定校验实现 |
| `implemented` | 是否已实现 | `false` 时 UI 显示「暂不支持」占位 |

### 2.5 ProviderResult 错误分类

`Success<T>` / `NeedsPasscode` / `NeedsLogin` / `NeedsCaptcha(image)` / `RateLimited(retryAfter)` / `Expired` / `Unsupported(reason)` / `Failure(code, message, retryable)`。

- `retryable=true` 仅用于网络抖动与限流；鉴权失效、链接失效、提取码错误一律 `retryable=false`。
- 引擎与 UI 只依据这些分类行动，不解析 `message` 文本（避免把平台文案当协议）。

### 2.6 四个梯队实现要点（只到契约层）

| 梯队 | Provider | 契约层要点 |
|---|---|---|
| **T0 直链** | `DirectHttpProvider` | `matches` = 任意 http/https；`parseShare` = 规范化 URL（去片段、补协议、拒绝非 http 协议与内网地址）；`listDir` 不支持（`supportsFolder=false`）；`resolveDownload` = 探测 `Content-Length` / `Accept-Ranges` / `Content-Disposition` 文件名后返回原 URL；`requiresLogin=false`；不支持 Range 时 `maxConnections=1`；`checksumKind=NONE`（可选 sha256） |
| **T1 Mega** | `MegaProvider` | `matches` = mega.nz / mega.co.nz 的文件与文件夹链接（含旧式 `#F!` 形态）；`parseShare` = 解析节点 ID 与 `#` 之后的密钥；`listDir` = 匿名拉取节点树（大目录分页 + 并发受限，可中途停止）；`resolveDownload` = 返回临时直链 + `DecryptSpec` + 过期时间；`requiresLogin=false`；`maxConnections` 建议 4~8（可配）；`checksumKind=MEGA_MAC`（条件式）；`supportsFolder=true` |
| **T2 123** | `Pan123Provider`（v1.1 首选） | `anonymousListDir=true`、`requiresLogin=true`（仅取直链需要）；`mayRequireTempSave=true`；`checksumKind=MD5`（平台自带 etag）；凭证为 bearer token，需 `CredentialPolicy`（§4.2）。接口细节见 pandl-behavior.md §3 |
| **T3 百度 / 夸克** | `BaiduProvider` / `QuarkProvider` | 百度：`requiresLogin=true`、`requiresCaptcha=true`、`maxConnections` 随账号权益变化（平台侧限制，非我们策略）；夸克：`requiresLogin=true`、`requiresTempSave=true`（必然转存）、`checksumKind=CRC64`。接口细节见 pandl-behavior.md §3 |

### 2.7 ProviderRegistry 与占位

- `ProviderRegistry` 持有全部 Provider（含未实现者），按 `matches` 顺序选择；冲突时按注册优先级。
- 未实现梯队用 `PlannedProvider` 占位：只提供 `id` / `displayName` / `capabilities(implemented=false)`，其余方法返回 `Unsupported`。好处是 UI 与设置页现在就能显示「百度网盘：需要登录，暂不支持」，将来接入时无需改 UI 结构。
- 注册方式跟随 M0 的依赖注入约定（若 M0 未定，先用构造注入 + 手工注册，避免为 v1.0.0 引入新 DI 框架）。

---

## 3. 下载引擎

### 3.1 组件（名称 + 职责）

| 组件 | 职责 |
|---|---|
| `DownloadPlanner` | 由 `RemoteNode` + `DownloadTicket` + 能力声明生成分片计划（片数、每片区间） |
| `SegmentFetcher` | 单片下载：OkHttp Range 请求 → 写入目标文件指定偏移；支持 `DecryptSpec` 流式解密 |
| `SegmentScheduler` | 并发控制、动态再切分、收尾接管慢连接、卡死判定 |
| `IntegrityVerifier` | 按 `ChecksumExpectation` 校验（sha256 / MD5 / CRC64 / Mega MAC） |
| `DownloadStateStore` | Room 持久化任务与分片进度，支撑进程被杀后续传 |
| `DownloadWorker` | WorkManager `CoroutineWorker`：取任务 → 调 Provider → 驱动引擎 → 更新进度 |
| `DownloadNotificationController` | 前台服务通知（进度、速度、暂停、取消、完成） |
| `FileSystemGateway` | 落盘目录访问（MediaStore / SAF）、预分配、重命名、空间检查 |

### 3.2 分片与并发策略

1. **任务级并发**：全局同时下载任务数默认 **2**（设置可选 1~3）；排队任务进入等待队列，不占连接。
2. **任务内连接数**：`min(capabilities.maxConnections, 用户设置, 全局硬上限 8)`；直链不支持 Range → **1**；文件 < 1 MB → 1。
3. **初始切分**：按 `size / 连接数` 均分，每片不小于 1 MB；避免大量小片造成的请求开销。
4. **动态再切分**：某片速度显著低于其它片且剩余量大时，把该片尾部切给空闲连接（收尾接管）。阈值（最低速度、最小可切字节数）做成配置，便于按实测调参。
5. **全局限速**：可选 token bucket 限速（默认关闭），按字节计费、burst 有上限，避免瞬时打满导致被限流。
6. 所有连接数与限速参数对 UI 暴露为「下载设置」，默认值保守。

### 3.3 续传与地址刷新

- 落盘使用 `<name>.part` 临时文件；每片已写入长度持久化到 Room（`DownloadSegment` 表）。
- 进程被杀 / 网络中断后重建任务：按已落盘长度续传，不重下已完成部分。
- 直链过期（`expiresAt` 到期，或服务端返回鉴权类错误）：调 `resolveDownload` 刷新票据后继续，**已落盘分片保留**。
- 刷新失败超过上限 → 任务转「失败-可重试」，UI 提供手动重试。

### 3.4 校验

- 优先使用平台自带校验（MD5 / CRC64 / Mega 条件式 MAC）；无自带校验时用 sha256（用户可在设置里要求强制校验）。
- 校验在所有分片完成后、rename 之前进行；失败则删除 `.part` 并按上限重下，同时提示具体原因（不静默失败）。
- Mega 的 MAC 校验失败必须视为**数据错误**（不是网络错误），不得自动重试掩盖。

### 3.5 重试与卡死判定

| 情况 | 处理 |
|---|---|
| 网络超时 / 连接重置 / 5xx | 指数退避重试（带抖动），单片上限与整任务上限分别计数 |
| 429 / 503 / 509（限流） | 退避重试，优先遵守 `Retry-After` |
| 401 / 403 | 先尝试刷新票据；仍失败则按 Provider 结果分类（`NeedsLogin` → 暂停任务并提示） |
| 其它 4xx | 永久失败，不重试 |
| 长时间无进展（stall） | 超过阈值（建议 30 秒无字节进展）判定卡死 → 断开重连该片 |

### 3.6 磁盘预分配与落盘

1. 拿到 `size` 后先检查可用空间 ≥ `size` + 余量（建议 5% 或 64 MB 取大者）；不足立即失败并提示，不开始下载。
2. 预分配文件长度（避免运行期碎片与中途空间不足），分片按偏移随机写。
3. 落盘位置遵循 Android 分区存储：默认写入用户可见的下载目录（MediaStore `Downloads`），或由用户通过 SAF 指定目录；写入完成后 `.part` → 正式文件名。
4. 重名策略：追加 ` (1)`、` (2)`…，不覆盖用户已有文件。
5. 完成后可选「打开/分享」入口；失败任务保留 `.part` 以便续传，用户手动删除任务时清理。

### 3.7 调度：WorkManager + 前台服务

- 每个任务一个唯一 Work（`ExistingWorkPolicy.KEEP`），`CoroutineWorker` 内 `setForeground(ForegroundInfo(type = FOREGROUND_SERVICE_TYPE_DATA_SYNC))`，通知栏显示进度/速度与暂停、取消动作。
- **Android 15+ 的硬约束**：target SDK ≥ 35 时，`dataSync` 前台服务在 24 小时内累计只能运行 **6 小时**，到时系统回调 `Service.onTimeout(int, int)`（[官方文档](https://developer.android.google.cn/develop/background-work/services/fgs/timeout)、[Android 15 行为变更](https://developer.android.google.cn/about/versions/15/behavior-changes-15)）。本项目 `targetSdk = 37`（`build.gradle.kts` 中 `androidTargetSdkVersion`），**该上限适用**。
- 应对策略（必须在实现时落地）：
  1. `onTimeout` 时不终止任务：把当前任务降级为普通 WorkManager 后台任务继续下载（分片进度已持久化，可续传），并更新通知为「后台受限，速度可能下降」。
  2. 超大文件（预计时长 > 6 小时）在开始前提示用户「建议保持应用在前台或分批下载」。
  3. 任何情况下都不丢进度：分片状态在 Room，进程被杀后由 WorkManager 重新调度续传。
- 权限：`FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC`；`POST_NOTIFICATIONS`（Android 13+）用于通知栏展示，未授权时降级为仅应用内进度显示。
- **不做悬浮窗**（用户已拍板）。

### 3.8 解密管线（Mega）

- `SegmentFetcher` 在写入前把响应字节流接到 `DecryptingStream`（AES-CTR，计数器随偏移推进），因此**分片与解密正交**：任意分片可独立解密，多连接下载不受影响。
- 文件属性（文件名、大小）由 Provider 在 `parseShare/listDir` 阶段解密后填入 `RemoteNode`；引擎不解密属性。
- 校验材料随 `DecryptSpec` 传入，`IntegrityVerifier` 在流式解密过程中同步累计，结束时比对。

---

## 4. 凭证存储（为需登录梯队预留）

### 4.1 选型

**结论：DataStore + Tink AEAD（Android Keystore 主密钥）。不采用 `EncryptedSharedPreferences`。**

- `androidx.security:security-crypto`（含 `EncryptedSharedPreferences`、`MasterKey`）已被官方弃用且无 drop-in 替代（[社区 fork 的背景说明](https://github.com/ed-george/encrypted-shared-preferences)、[DroidKaigi 2025 相关议题](http://2025.droidkaigi.jp/en/timetable/939336/)）。官方 release notes 页本次未抓取成功，引入前需自行复核：<https://developer.android.com/jetpack/androidx/releases/security>
- 目标形态：用 Tink 的 AEAD（Android Keystore 保护的 master key）加密凭证，密文写入 DataStore；或使用 DataStore 的 `AeadSerializer`（[DataStore release notes](https://developer.android.com/jetpack/androidx/releases/datastore)、[OWASP MASTG-BEST-0050](https://mas.owasp.org/MASTG/best-practices/MASTG-BEST-0050/)）。
- Tink 仓库：<https://github.com/tink-crypto/tink>，SPDX = Apache-2.0，可并入 GPL-3.0（本项目根 LICENSE 为 GPL-3.0，见 licenses-audit.md §0/§2）。
- **未核实项**：`androidx.datastore:datastore-tink` 构件本次在 Maven Central 检索返回 0 结果（可能是索引或网络问题），Tink 当前版本与维护节奏也未逐版本核对（GitHub API 显示默认分支最后推送为 2024-04-17，与预期不符）。**引入前必须复核**（见 §8.2 N3/N4）。
- v1.0.0 只需要「接口 + 空实现」：`CredentialStore` 定义 `get/put/clear`，默认实现返回「无凭证」，不落任何数据。

### 4.2 token 刷新与失效

- `CredentialPolicy`（每个 Provider 声明）：`refreshable`、`ttl`、`expiredCodes`（判定失效的错误码/状态集合）、`singleFlight`（并发刷新互斥）。
- `CredentialStore` 按 `providerId + accountId` 存取；只存密文；提供 `clearAll()`（设置页「退出全部账号」）。
- 失效处理：Provider 返回 `NeedsLogin` → 引擎暂停相关任务（不删除已下载分片）→ UI 提示重新提供凭证 → 恢复后从断点继续。
- 登录类请求**最多自动重试一次**，避免账号被风控。

### 4.3 粘贴凭证入口（备用）

- 设置页「账号 → 粘贴凭证」：多行文本框 + 「验证并保存」。
- 流程：本地格式校验 → 用该 Provider 的只读校验接口验证一次 → 通过才加密入库；失败不入库并给出原因。
- 粘贴内容禁止出现在日志、崩溃报告、通知与任何导出文件中；剪贴板读取只在用户点击「粘贴」时进行。

### 4.4 不做扫码登录的取舍

- 安卓端扫码需要「截屏 → 相册识别二维码 → 用网盘 App 扫码 → 轮询结果」，链路长；各平台二维码接口非公开、随时可能变更（pandl-behavior.md §3 记录了它们的形态，仅作行为参考）。
- 首批（免登录梯队）不需要任何凭证；扫码的价值只在需登录梯队。
- 结论：v1.0.0 不做；需登录梯队接入时再评估「粘贴 token」是否够用，扫码作为可选项（对应 pandl-behavior.md §7 Q4）。

---

## 5. Mega 解密：自研 vs 引入公开 SDK

### 5.1 需求边界

只需要「**匿名公开链接**（单文件 + 文件夹）下载」：拉节点树、换临时直链、解密节点属性名、AES-CTR 流式解密、MAC 校验。
**不需要**：登录、上传、同步、配额、回收站、分享创建、协作。

### 5.2 候选清单

| 候选 | 平台/语言 | SPDX | 与 GPL-3.0 兼容 | 维护活跃度（证据） | 满足「公开链接下载」 | 结论 |
|---|---|---|---|---|---|---|
| [meganz/sdk](https://github.com/meganz/sdk)（官方） | C++，含 java（SWIG/JNI）、ios、qt 绑定，examples 含 android | **BSD-2-Clause**（[LICENSE](https://raw.githubusercontent.com/meganz/sdk/master/LICENSE)，版权方 Mega Limited） | 兼容（宽松许可，保留版权声明即可） | 活跃：GitHub API 显示 1482 stars、最后推送 2026-12-03 | 能（功能完整） | **不推荐**：Maven Central 检索 `mega sdk` 返回 0 结果（[检索链接](https://search.maven.org/solrsearch/select?q=mega+sdk&rows=8&wt=json)），需自行 CMake/NDK 编译；体积与构建复杂度高；API 面远超需求 |
| [acarlsen/kmp-mega](https://github.com/acarlsen/kmp-mega) | Kotlin Multiplatform（Android/JVM/iOS/macOS），Maven Central `dev.carlsen.mega:mega` | **MIT**（[LICENSE](https://raw.githubusercontent.com/acarlsen/kmp-mega/main/LICENSE)） | 兼容 | 早期：7 stars、2025-03 创建、最后推送 2026-10-29 | **不能**：README 明确「Shared folder/file support not working (decryption fails)」且「Link support」缺失（[README](https://raw.githubusercontent.com/acarlsen/kmp-mega/main/README.md)） | **排除**：公开链接下载是其明确未完成项 |
| [gpailler/MegaApiClient](https://github.com/gpailler/MegaApiClient) | C# / .NET | **MIT**（[LICENSE](https://raw.githubusercontent.com/gpailler/MegaApiClient/master/LICENSE)） | 兼容 | 活跃：237 stars、最后推送 2026-12-06 | 能 | **排除**：平台不匹配（Android Kotlin 无法直接使用） |
| megatools | C 命令行 | Debian copyright 标注 `GPL-2+with_exception`（[来源](https://metadata.ftp-master.debian.org/changelogs//main/m/megatools/megatools_1.10.3-1_copyright)；仓库原文本次未核到） | 需人工复核（GPL-2+ 与 GPL-3 的兼容路径需确认） | 未核实 | 能（CLI） | **排除**：C CLI，不适合嵌入；仅可作行为参考 |

### 5.3 推荐：自研（`MegaCrypto` 模块）

**推荐自研**，理由：

1. 需求面极小：一个「拉节点 + 换直链 + CTR 解密 + MAC 校验」的子集，官方 SDK 提供的登录/同步/上传等能力我们一个都不用。
2. 避免 NDK/JNI 与大体积 native 库：无 Maven 构件意味着自建交叉编译链，升级与打包成本长期存在。
3. 流式解密可控：自研可保证「边下边解、内存常数、任意分片独立解密」，与 §3.8 的分片管线天然契合。
4. 供应链与许可证风险最低：不引入新的第三方许可与漏洞面。

实现要点（仅能力，不写算法细节）：

- `MegaCrypto`：AES-CTR 流式解密（AES/CTR/NoPadding）+ 条件式 MAC 校验 + 节点属性解密；优先用 JDK `javax.crypto`，仅在需要额外算法时引入 BouncyCastle（MIT）。
- `MegaApiClient`：把请求/响应字段集中在一处（域名、动作名、字段名、错误码），便于将来整体替换为官方 SDK；错误码到 `ProviderResult` 的映射单独成表。
- 协议与字段事实参考 pandl-behavior.md §3（仅行为与可观测字段，**不参考任何实现代码**）。

代价与前置条件：

- 必须自建测试向量：至少一组固定公开链接（单文件 + 文件夹）+ 期望明文/MAC，做端到端回归；链接失效会导致回归失效，需在 CI 里标注为「依赖外部资源」。
- 解密失败必须显式报错并删除产物，不允许「下完就算成功」。

### 5.4 风险与缓解

| 风险 | 缓解 |
|---|---|
| Mega 协议/字段变更 | 请求与字段集中在 `MegaApiClient`；加契约测试；解析失败返回明确错误而非静默错误数据 |
| 自研解密实现错误 | 端到端测试向量 + MAC 强制校验；未通过校验的文件不落正式名 |
| 匿名配额/限流 | 遵守 `RateLimited` 退避；不做并发探测式请求；连接数默认保守 |

---

## 6. 临时转存（夸克 / 123）行为约束

> v1.0.0 不实现转存；本节是将来接入时的**强制约束**，写进 ADR 以免实现时临时决定。

1. **事前显式告知**：首次转存前必须弹确认，说明「将在你的网盘创建专用临时文件夹、写入 N 个文件、下载完成后自动删除、期间占用空间与流量」。可提供「本次会话不再提示」，但设置里必须保留总开关。
2. **空间预检**：转存前检查剩余空间 ≥ 目标总大小 × 1.2；不足则拒绝并提示，不做部分转存。
3. **专用目录**：只写入固定命名的专用临时目录，绝不写入用户已有目录，绝不修改/删除用户其它文件。
4. **持久化句柄**：每个转存文件记录 `TempSaveHandle`（Provider、临时文件 ID、目录 ID、创建时间、状态），与下载任务绑定；任务删除/完成/失败都要触发清理。
5. **清理时机**：下载完成且校验通过后立即清理；任务取消/删除时清理；应用启动时扫描「无任务引用且超过阈值（建议 2 小时）」的残留并清理。
6. **失败兜底**：清理失败 → 记录为「待清理」，进入退避重试队列（有上限）；同时在 UI 顶部常驻提示「有 N 个临时文件未清理」，提供「重试清理」与「手动处理」入口（展示所在目录名，方便用户自己去网盘删除）。
7. **不重复转存**：直链过期时复用已转存的文件 ID，不再次转存。
8. **串行化**：同一 Provider 的转存操作串行执行，避免并发写入同一目录；清理与下载互不阻塞。
9. **未确认不写入**：未登录、未确认、空间不足、任务已取消——任一条件成立都不得发起转存。
10. **日志脱敏**：可记录临时文件 ID（用于清理），禁止记录凭证与直链。
11. 需用户拍板是否接受该行为（pandl-behavior.md §7 Q2）。

---

## 7. 模块划分建议

### 7.1 现状（已核实）

- `settings.gradle.kts` 目前只有 `include(":app")`，**尚无** `:core:data` / `:core:network` / `:feature:files` 模块。
- `app` 的 `namespace` / `applicationId` = `com.saki.linkdeck`；`minSdk = 31`、`targetSdk = 37`、`compileSdk = 37`（`build.gradle.kts` 的 `extra`）。
- 已有依赖：OkHttp（BOM）、Compose、Lifecycle、commonmark、miuix、materialKolor 等（`app/build.gradle.kts`）。WorkManager / Room / DataStore 尚未引入。

### 7.2 建议模块与依赖方向

| 模块 | 内容 | 依赖 |
|---|---|---|
| `:core:network` | OkHttp 客户端工厂、拦截器（UA/Referer/Range/重试/日志脱敏）、Cookie 抽象、JSON 编解码、`HttpRangeClient` | OkHttp、序列化库 |
| `:core:provider` | `LinkProvider` 接口与全部模型（§2.2）、`ProviderRegistry`、`DirectHttpProvider`、`MegaProvider`（+ `MegaCrypto` / `MegaApiClient`）、`PlannedProvider` 占位 | `:core:network` |
| `:core:data` | Room（任务/分片/转存记录）、DataStore（设置、凭证密文）、`CredentialStore`、`FileSystemGateway` | AndroidX |
| `:core:download` | §3.1 的全部引擎组件 + `DownloadWorker` + 通知控制器 | `:core:provider`、`:core:data`、WorkManager |
| `:feature:files` | 文件 Tab UI（粘贴框、文件树、任务列表、设置入口）、ViewModel | 以上全部 |

依赖方向（单向，禁止反向）：`:feature:files` → `:core:download` / `:core:provider` → `:core:network`；`:core:data` 被三者依赖；Provider **不得**依赖 UI 或 WorkManager。

若 M0 规划与上表不一致，以 M0 为准，只调整模块边界，不改 §2 的接口契约。

### 7.3 包与类名清单（仅名称与职责）

**`:core:provider`**

- `com.saki.linkdeck.core.provider`
  - `LinkProvider`、`ProviderId`、`ProviderCapabilities`、`ProviderRegistry`、`PlannedProvider`
  - `model/`：`DetectedLink`、`ShareRef`、`RemoteNode`、`NodePage`、`DownloadTicket`、`DecryptSpec`、`ChecksumExpectation`、`TempSaveHandle`、`AccountInfo`、`CredentialInput`
  - `result/`：`ProviderResult` 及其子类、`ProviderErrorMapper`（错误码 → 结果分类）
  - `detect/`：`LinkDetector`（从粘贴文本识别多链接与提取码/密钥）、`PasscodeExtractor`、`UrlNormalizer`
- `com.saki.linkdeck.core.provider.direct`：`DirectHttpProvider`、`DirectProbe`（HEAD/Range 探测）、`ContentDispositionParser`
- `com.saki.linkdeck.core.provider.mega`：`MegaProvider`、`MegaApiClient`、`MegaLinkParser`、`MegaNodeTree`（分页 + 并发受限）、`MegaCrypto`、`MegaKeyDerivation`、`MegaErrorMapper`

**`:core:network`**

- `com.saki.linkdeck.core.network`：`HttpClientFactory`、`UserAgentProvider`、`RangeInterceptor`、`RetryPolicy`、`RedactingLogger`（脱敏）
- `...network.cookie`：`CookieStore`（内存/持久化抽象）、`CookieJarAdapter`
- `...network.range`：`HttpRangeClient`、`RangeResponse`、`ProbeResult`

**`:core:data`**

- `com.saki.linkdeck.core.data.db`：`AppDatabase`、`DownloadTaskDao`、`DownloadSegmentDao`、`TempSaveDao`、实体 `DownloadTaskEntity`、`DownloadSegmentEntity`、`TempSaveEntity`
- `...data.credential`：`CredentialStore`、`CredentialPolicy`、`TinkAeadFactory`、`EncryptedCredentialSerializer`
- `...data.settings`：`SettingsDataStore`（连接数、限速、同时任务数、校验开关）
- `...data.fs`：`FileSystemGateway`、`MediaStoreGateway`、`SafGateway`、`FileNameResolver`（重名策略）、`SpaceChecker`

**`:core:download`**

- `com.saki.linkdeck.core.download`：`DownloadEngine`、`DownloadPlanner`、`SegmentScheduler`、`SegmentFetcher`、`DecryptingStream`、`IntegrityVerifier`、`ChecksumCalculators`、`RetryController`、`StallDetector`、`SpeedLimiter`、`DownloadStateStore`
- `...download.work`：`DownloadWorker`、`DownloadWorkScheduler`、`ForegroundServiceController`、`DownloadNotificationController`、`TimeoutFallback`（`onTimeout` 降级）

**`:feature:files`**

- `com.saki.linkdeck.feature.files`：`FilesScreen`、`FilesViewModel`、`FilesUiState`
- `...files.paste`：`PasteBox`、`DetectedLinkList`
- `...files.tree`：`FileTreeScreen`、`FileTreeViewModel`、`NodeRow`、`TreePagingController`
- `...files.tasks`：`TaskListScreen`、`TaskViewModel`、`TaskRow`、`TaskActionSheet`
- `...files.settings`：`DownloadSettingsScreen`、`AccountPlaceholderScreen`（需登录梯队占位）

### 7.4 新增依赖与许可证登记

| 依赖 | 用途 | SPDX | 状态 |
|---|---|---|---|
| OkHttp | 全部 HTTP | Apache-2.0 | 已在用（licenses-audit.md 已核对） |
| WorkManager | 任务调度 | Apache-2.0 | 已核对（licenses-audit.md），尚未引入 |
| Room | 任务/分片持久化 | Apache-2.0 | 已核对，尚未引入 |
| DataStore | 设置与凭证密文 | Apache-2.0 | 已核对，尚未引入 |
| Tink | 凭证 AEAD | Apache-2.0 | **需复核版本与维护状态**（§8.2 N4） |
| BouncyCastle（可选） | 额外算法 | MIT | 仅在 `javax.crypto` 不足时引入，引入前登记 |
| kotlinx.serialization 或 Moshi | JSON | Apache-2.0 | 与 M0 约定对齐后择一 |

按 licenses-audit.md §4 原则「拿不准的一律不打包」：上表未核对完成的依赖在核清前不进入构建；引入后需登记到 `docs/PROVENANCE.md`（licenses-audit.md §5.2）。

---

## 8. 风险与未决问题

### 8.1 引用 pandl-behavior.md §7（不重复展开）

| 编号 | 问题 | 与本 ADR 的关系 |
|---|---|---|
| Q1 | v1.0.0 是否接受需登录网盘 | D2 已按「不接受」定；改变则需回看 §2.6 T2/T3 与 §4 |
| Q2 | 是否接受临时转存 | 决定 §6 是否在 v1.1 启用 |
| Q3 | 首批 Mega+123 还是 Mega+直链 | D1 已按「Mega+直链」定 |
| Q4 | 凭证存哪、是否做扫码 UI | §4 已定「DataStore+Tink、粘贴入口、不做扫码」 |
| Q5 | 百度验证码是否做 | T3 接入时决定 |
| Q6 | 百度是否按会员等级限连接数 | T3 接入时决定 |
| Q7 | 是否需要桌面式行为（剪贴板监听/托盘/单实例） | 安卓端不适用；多链接批量识别见 N6 |
| Q8 | Mega 自研还是引 SDK | §5 已定「自研」 |
| Q9 | 确认不引用两仓库代码与 UI 资源 | 本 ADR 已遵守 |

### 8.2 本 ADR 新增未决项

| 编号 | 问题 | 影响 | 建议 |
|---|---|---|---|
| **N1** | ~~targetSdk 是否 ≥ 35~~ | 已确认 `targetSdk = 37`，Android 15 的 `dataSync` 前台服务 6 小时/24 小时上限**适用** | 按 §3.7 实现 `onTimeout` 降级与续传 |
| **N2** | Mega 自研解密的测试向量来源 | 公开链接会失效，回归测试可能整体失效 | 用固定小文件 + 本地保存的期望明文/MAC；测试标注「依赖外部资源」，失败时区分「链接失效」与「实现错误」 |
| **N3** | `androidx.datastore:datastore-tink` 是否存在及版本 | 影响 §4.1 的实现路径（用现成构件还是手写 `AeadSerializer`） | 引入前在 Maven Central 复核；检索 0 结果可能是索引/网络问题 |
| **N4** | Tink 当前维护节奏 | 影响长期维护与漏洞修复 | GitHub API 显示默认分支最后推送 2024-04-17，与预期不符，需确认是否已迁仓库/分支；确认后再决定是否引入 |
| **N5** | 落盘目录策略（MediaStore vs SAF） | 影响 `FileSystemGateway` 与重命名/覆盖行为、用户可见性 | 建议默认 MediaStore `Downloads` + 可选 SAF 指定目录；实现前确认各版本行为 |
| **N6** | 是否支持「粘贴整段文案自动识别多个链接」 | 影响 `LinkDetector` 与 UI（单链接 vs 列表） | 建议 v1.0.0 做「识别多个、逐个展示、逐个解析」，成本低且体验好 |
| **N7** | 全局同时任务数与连接数默认值 | 影响首版体验与被限流概率 | 建议任务 2、连接数 min(平台, 4, 8) 起步，按实测调参 |
| **N8** | 校验策略默认值（是否强制 sha256） | 影响下载耗时与失败率 | 建议「平台自带校验优先，无自带则可选 sha256，默认开启」 |

### 8.3 外部事实来源

- Mega 官方 SDK：<https://github.com/meganz/sdk>（LICENSE：<https://raw.githubusercontent.com/meganz/sdk/master/LICENSE>；绑定与示例目录：<https://api.github.com/repos/meganz/sdk/contents/bindings>、<https://api.github.com/repos/meganz/sdk/contents/examples>）
- Maven Central 检索（Mega SDK 无构件）：<https://search.maven.org/solrsearch/select?q=mega+sdk&rows=8&wt=json>
- kmp-mega：<https://github.com/acarlsen/kmp-mega>（README：<https://raw.githubusercontent.com/acarlsen/kmp-mega/main/README.md>；Maven：<https://central.sonatype.com/namespace/dev.carlsen.mega>）
- MegaApiClient：<https://github.com/gpailler/MegaApiClient>（LICENSE：<https://raw.githubusercontent.com/gpailler/MegaApiClient/master/LICENSE>）
- megatools 许可证（Debian copyright）：<https://metadata.ftp-master.debian.org/changelogs//main/m/megatools/megatools_1.10.3-1_copyright>
- `security-crypto` 弃用：<https://github.com/ed-george/encrypted-shared-preferences>、<http://2025.droidkaigi.jp/en/timetable/939336/>（官方 release notes 待复核：<https://developer.android.com/jetpack/androidx/releases/security>）
- DataStore + Tink：<https://developer.android.com/jetpack/androidx/releases/datastore>、<https://mas.owasp.org/MASTG/best-practices/MASTG-BEST-0050/>
- Tink：<https://github.com/tink-crypto/tink>
- 前台服务超时（Android 15+）：<https://developer.android.google.cn/develop/background-work/services/fgs/timeout>、<https://developer.android.google.cn/about/versions/15/behavior-changes-15>
- 本项目内部事实：`build.gradle.kts`（minSdk 31 / targetSdk 37 / compileSdk 37）、`settings.gradle.kts`（仅 `:app`）、`app/build.gradle.kts`（namespace `com.saki.linkdeck`、现有依赖）
