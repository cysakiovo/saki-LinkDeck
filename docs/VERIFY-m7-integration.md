# M7 联调验证清单（saki-LinkDeck v1.0.0）

## 0. 基线与口径

- 仓库：`/root/app开发/wt-int`，分支 `integration/v1.0.0`。任务书基线 HEAD `653df86`；**整理期间有并发提交，HEAD 已前进到 `0450863`**（`feat(me): 推广链接复用旧版三条、免责声明重置为 v2；ci(release): 标签未配置签名时跳过创建 Release`），当前工作树干净（`git status --porcelain` 无输出）。所有行号按 `0450863` 核实。
- 计划书：`/root/.dsh/mobile-inbox/2026-12-08/saki-LinkDeck-v1.0.0-项目计划书-1.md`（§9 DoD 行 329–338；§8 里程碑行 307–326）。
- 口径：只依据仓库内文件与计划书；未在仓库出现的事实写「待核」并给核法。本轮未运行任何构建、未执行 git 写操作、未联网。
- 状态图例：已满足 / 部分满足 / 待真机 / 待用户提供。
- 版本与包名：`build.gradle.kts:11-19`（minSdk 31、targetSdk 37、compileSdk 37、versionCode 1、versionName 1.0.0）；`app/build.gradle.kts:113`（applicationId `com.saki.linkdeck`）、`:49`（namespace）、`:71`（PR 构建 `applicationIdSuffix = ".dev"`）、`:68-69`（release 开 R8 与资源压缩）、`:53`（未提供签名时不挂 signingConfig）。
- **待核（DoD 条数）**：任务书要求映射「11 条 DoD」，计划书 §9 实际只有 10 条复选框（行 329–338）。本文按 10 条映射；第 11 条指哪一条需 lead 确认（核法：读计划书行 329–338，或确认是否把 §8 行 326「M7：DoD 全部满足」算作一条）。

## 一、计划书 §9 DoD 逐条映射

| 条目（计划书行号） | 状态 | 证据（路径:行号 / CI run id / 脚本） | 缺口与下一步 |
| --- | --- | --- | --- |
| D1 行 329：CI 全绿；Release 包由 CI 签名生成；THIRD_PARTY_NOTICES.md 完整 | 部分满足 | `.github/workflows/build.yml:34-40`（许可证文件头 + 来源台账）、`:94-96`（assembleDebug）、`:98-111`（testDebugUnitTest 观察期 continue-on-error）；`.github/workflows/release.yml:27-31`、`:81-101`（密钥库准备，:100 warning）、`:103-106`（标签未配置签名时只 warning，不创建 Release）、`:108-116`（assembleRelease + apksigner verify，:112 仅 signed=true 时执行）、`:117-132`（产物 + SHA256SUMS + artifact）、`:134-139`（gh release create，:135 需 signed=true）；`docs/RELEASE.md:84-109`（§6 本地签名，v1.0.0 采用，:107 已产出 32,817,694 B 签名 APK 与 sha256）；`THIRD_PARTY_NOTICES.md:9-132`（§1–§10）；历史 run id 见 `docs/BASELINE.md:7-15`（如 M6 Slice 1 run 48012319142） | ①**偏离 DoD 措辞**：v1.0.0 改为本地签名（RELEASE.md §6），CI 不再产出签名包，且原「标签必须已配置签名」的 error 门禁已降为 warning（release.yml:103-106）；②4 个 secrets 仍未配置（RELEASE.md:33-44），CI 签名路径未跑通；③单元测试仍在观察期不拦门（build.yml:98-111；Q63/Q80）；④HEAD `0450863` 对应的 CI run id 本轮未核（不联网）——核法：GitHub Actions 页面或 `gh run list --branch integration/v1.0.0`；⑤release.yml 不跑 `scripts/verify-so-alignment.sh`（`docs/ADR-tools-native-implementation.md:95` 声称会跑）。**需 lead 决策**：是否接受「本地签名 + 手动上传」作为 v1.0.0 的发布方式，或补配 secrets 恢复 CI 签名 |
| D2 行 330：六个 Tab 的 Must 项全部在真机验证通过 | 待真机 | `docs/VERIFY-m2-video.md:3-4`（CI 只验证能编译能打包）、`:6-68`（视频 12 项）；`docs/ADR-files-implementation.md:136-147`（文件 10 项）；`docs/ADR-live-implementation.md:97-108`（直播 10 项）；`docs/ADR-photo-implementation.md:105-117`（修图 11 项）；`docs/ADR-tools-media-implementation.md:101-113`（媒体工具 11 项）；`docs/ADR-tools-native-implementation.md:97-104`（原生增强 6 项）；`docs/ADR-theme-background.md:323-332`（主题 8 条全未勾选）；`docs/ADR-me-update-implementation.md:78-83`（未列真机清单） | 无任何真机结论。下一步：按第二章逐项执行并回填「结果」列（本文表格留结果列待填）；M6「我的/更新」无 ADR 真机清单，第二章 2.6 为自拟 |
| D3 行 331：液态玻璃 + 自定义背景 + 主题可用；高/中/低/关四档均正常 | 待真机 | `docs/ADR-theme-background.md:202-216`（四档参数）、`:220-229`（判定与降档）、`:231-237`（组件落点）、`:323-332`（验收 8 条未勾选）；`app/src/main/java/com/saki/linkdeck/ui/MainActivity.kt:162`（LinkDeckThemeProvider）、`:271`（BackgroundHost）；`README.md:45`、`:49-51` | 四档 × 三种背景未真机验；自动降档未实现（`docs/OPEN_QUESTIONS.md:207-210` Q39：firstFrameMs 未采集、JankStats 未实现）；内置壁纸未提供（Q40 行 212-215）；LOW 档描边色与 ADR Q9 有差异（Q41 行 217-220）；ShapeSpec 未接线（Q45 行 236-238）。下一步：按 2.7 执行并把四档截图存档 |
| D4 行 332：性能指标不劣于旧版基线，且优化项有对比数据 | 待真机 | `docs/BASELINE.md:64-73`（§5 真机性能表为空，行 66「M0 未采集」）、`:7-15`（体积有数据：M6 54,528,791 B）、`:21`（M2 52,527,098 B vs M0 23,837,916 B，+120.35%）、`:55-60`（构建耗时）；`docs/ADR-theme-background.md:240-250`（预算占位）、`:252-256`（要求写 `docs/perf/m1-glass-tiers.md`）；**`docs/perf/` 目录不存在**（本轮 ls 核实） | 冷启动、帧耗时 P50/P95、PSS 全空；仓库内无旧版 com.saki.videocut 的性能基线（待核：是否有旧版基线文档或 APK 可比）；下一步：按 `docs/BASELINE.md:64-73` 的 adb 命令（am start -W / dumpsys gfxinfo / dumpsys meminfo）在真机采集，并新建 `docs/perf/m1-glass-tiers.md` 填四档数据 |
| D5 行 333：无明文存储的账号/Cookie；日志中无 Cookie、令牌、签名参数 | 部分满足 | `README.md:15`（不做登录与 Cookie）、`:22`（网盘需登录仅占位）；`docs/VERIFY-m2-video.md:61-64`（logcat 全程不落 Cookie、URL 查询串抹成 ?…）；`docs/ADR-me-update-implementation.md:47-55`（DiagnosticsCollector 脱敏 authorization/token/api_key/secret/password/cookie/bearer、gh[pousr]_*、长度 ≥ 40 令牌串）；`scripts/files-fixtures-check.py`（键名不得出现 Cookie/token/签名串/真实账号）；`scripts/live-fixtures-check.py`；`docs/DISCLAIMER.md:13-15`（v2 §2：填写内容只保存在本机） | ①files 模块任务 JSON 明文保存 Mega 分享密钥与节点密钥（`docs/OPEN_QUESTIONS.md:289-291` Q59；`docs/ADR-files-implementation.md:127`）——非账号 Cookie，但属敏感材料，是否接受需用户确认；②日志脱敏与「无 Cookie 落盘」需真机 logcat 复核（V-13、X-21）；③免责声明 v1 中「凭据保存在本机加密存储」的措辞已在 v2 删除，本条不再是文案缺口 |
| D6 行 334：更新通道可用：检查、下载、校验、安装 | 待真机 | `docs/ADR-me-update-implementation.md:36-46`（匿名 GET releases/latest、ETag、6 小时节流、onTimeout、忽略版本、UpdateDownloader/UpdateInstaller/Digest）；`feature/me/src/main/AndroidManifest.xml`（REQUEST_INSTALL_PACKAGES；UpdateService foregroundServiceType=dataSync）；`docs/OPEN_QUESTIONS.md:396-399`（Q75：无 `.sha256` 资产时不校验）、`:400-403`（Q76：三参 onTimeout 签名未核）、`:428-431`（Q83：匿名限流 60 次/小时/IP） | ①release 流程目前只产 `SHA256SUMS`（release.yml:117-127），不产 `<apk>.sha256` 资产，App 内校验分支永远走「未提供校验值」（Q75）；②三参 `onTimeout` 能否回调未核（Q76），需真机覆盖超长下载；③仓库尚无 v1.0.0 Release，端到端（检查→下载→校验→安装）无法验；④安装未知来源权限需真机（X-16）。下一步：发布流程补 `.sha256` 资产 + 真机跑 M-07–M-12 |
| D7 行 335：没有任何复制自「只参考」项目的代码；许可证清单已核对 | 已满足 | `THIRD_PARTY_NOTICES.md:61-64`（§3 明确不取用 PureLive AGPL-3.0、Real-ESRGAN 权重）、`:66-70`（§4 已核清）、`:73-80`（§5 保留义务落点）；`docs/licenses-audit.md:100-123`（§5 结论：行 106 不可取 PureLive、行 107 暂不打包清单）；`docs/PROVENANCE.md:1-320`（台账，含 205 修图、258 工具、267 saki-videocut 移植、307 媒体工具）；`scripts/check-provenance.py`（含反向防漏检查）；`docs/OPEN_QUESTIONS.md:45-48`（Q6） | 遗留（不阻塞）：Q6 上游 kit 仓库 commit hash 未记录，PROVENANCE 只记 probe/kit-toolchain 快照 `6fbf3d6b68440aa3881d59f1da617ff237f51042`；`docs/licenses-audit.md:96` probe 仅 150 文件 vs 上游 331 文件，缺失未逐一比对。**需 lead 确认**是否接受 |
| D8 行 336：复制自 Apache-2.0 项目（含 ImageToolbox）的代码满足 §3.1：原文件头、修改声明、许可证全文、NOTICE 检查、PROVENANCE.md 台账、关于页公开、CI 文件头检查通过 | 部分满足 | `docs/ADR-photo-toolbox.md:187-299`（§4 合规台账：文件头、修改声明、34 个 .kt 台账、LICENSE 与 NOTICE、PROVENANCE 字段）、`:339-419`（§7 CI 脚本设计）；`scripts/check-provenance.py`（六项检查）、`scripts/check-license-headers.sh`；`build.yml:34-40` 与 `release.yml:27-31`（两工作流都跑）；`docs/PROVENANCE.md:205-257`；`THIRD_PARTY_NOTICES.md:73-80`；`feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutContent.kt`（24 项许可列表，见 ADR-me:57-61） | ①「关于页公开」待核：`THIRD_PARTY_NOTICES.md:80` 仍写「当前仍显示上游 kit 的仓库链接」，`docs/OPEN_QUESTIONS.md:20-23`（Q1）称源码链接仍指上游 kit，且 `core/ui/src/main/res/values/strings.xml:11` 的 `about_source_link` 仍在（核法：读 `feature/me/.../ui/screen/about/AboutScreen.kt` 与 `AboutContent.kt` 确认链接目标与许可列表是否已接线）；②ADR-photo-toolbox 的 16 KB 检查（`docs/ADR-photo-toolbox.md:397-408`）与 `scripts/verify-so-alignment.sh` 均未进 CI |
| D9 行 337：修图用到的 AI 模型、字体等资源已逐个核对许可；核对不了的未打包 | 部分满足 | `docs/ADR-photo-toolbox.md:322-338`（§6 模型与字体许可核对）、`:79-83`（§1.5 不可连带复制的上游资产）；`docs/licenses-audit.md:84-98`（§4 未核对/风险 8 条）、`:100-123`（§5 结论）；`docs/OPEN_QUESTIONS.md:337-342`（Q67：Real-ESRGAN 权重 licenseVerified=false，ModelScreen 禁用下载）、`:368-372`（Q72：ncnn 预编译库上游 commit 未记录）；`docs/licenses-audit.md:94`（未发现 .ttf/.otf/.lut/.cube/.onnx/.pth/.pkl/.bin/.param 资产） | ①`docs/licenses-audit.md:90-93`、`:107` 仍写「kit WebView 资产核清前不要随 APK 分发」，但 `THIRD_PARTY_NOTICES.md:66-68` 已核定为 tiann/KernelSU（GPL-3.0）且 `docs/BASELINE.md:27-28` 显示 10 个 webview 文件已随 APK 分发 → audit 文档滞后需更新；②`docs/licenses-audit.md:98` ONNX Runtime ThirdPartyNotices.txt 抓取被截断未逐条核对，而 gradle/libs.versions.toml 与各 build.gradle.kts 中 grep 不到 onnx（本轮核实）→ ONNX Runtime 是否在当前构建内待核（核法：`grep -ri onnx` 全仓 + 解包 APK 查 lib/）；③Q72 ncnn 上游 commit 未记录 |
| D10 行 338：README 写清功能范围、已知限制、免责声明 | 部分满足 | `README.md:10-51`（功能范围）、`:53-62`（已知限制 8 条）、`:64-72`（免责声明，已指向 v2）；`docs/DISCLAIMER.md:1-46`（v2，8 条 + 变更记录） | ①`README.md:61`「CI 只跑 :app:assembleDebug，不编译单元测试与仪器测试」与 `build.yml:98-111`（已加 testDebugUnitTest 观察期）不一致；②`docs/ADR-me-update-implementation.md:32` 仍写 `CURRENT_VERSION(1)`，代码为 2（`feature/me/src/main/java/com/saki/linkdeck/me/disclaimer/DisclaimerContent.kt:13-15`）；③README 未写「自动降档未实现」（Q39）与「直播 PiP/后台播放未做」（Q54）——待核是否需补 |

**状态分布（10 条）**：已满足 1（D7）；部分满足 5（D1、D5、D8、D9、D10）；待真机 4（D2、D3、D4、D6）；待用户提供 0。注：D1 的「签名密钥库与 4 个 secrets」与 D6 的「v1.0.0 Release 资产」实质上待用户提供/决策，若单独计则 D1 签名子项为「待用户提供」。

## 二、真机验证清单

### 2.0 通用前置与图例

- 机型：A = Android 12 真机（minSdk 31）；B = Android 14；C = Android 16（targetSdk 37，16 KB 页设备）。x86_64 模拟器不可用于原生与 Chaquopy 验证（`docs/ADR-video-engine.md:57`）。
- 网络：N1 常规 Wi-Fi；N2 断网/飞行模式；N3 弱网或切网。
- 权限：P1 POST_NOTIFICATIONS；P2 安装未知应用（REQUEST_INSTALL_PACKAGES）；P3 存储（MediaStore Downloads / SAF）；P4 Photo Picker（免权限）。
- 模型：M1 RIFE 补帧权重（许可已核，URL 占位，Q68 回填后才可下载）；M2 Real-ESRGAN 超分权重（v1.0.0 不提供下载，Q67）。
- 日志：统一 `adb logcat -d -v time -t 400`，或「我的 → 设置 → 诊断」导出（DiagnosticsCollector，`docs/ADR-me-update-implementation.md:47-55`）。仓库内未见各模块统一日志标签，排查时按类名 grep；如需精确 tag 待核（核法：`grep -rn "Log\.\|TAG =" feature/*/src/main/java`）。
- 结果列：本文表格未设结果列，执行时在每行后追加「通过 / 失败 / 不适用 + 现象 + 截图或日志文件名」。

### 2.1 视频 Tab（来源 `docs/VERIFY-m2-video.md:6-68`，12 项全覆盖）

| 编号 | 模块 | 验证项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- | --- |
| V-01 | 视频 | 内核可用性 | 机型 A、已装 APK | 切「视频」Tab 有地址输入框、「粘贴」「解析」，不崩、不出现「内核不可用」 | VERIFY-m2-video.md:6-9；Chaquopy 资产（BASELINE.md:25-31）；logcat 查 Python 加载异常 |
| V-02 | 视频 | B站链接解析 | N1 | 结果卡片（标题/缩略图/时长）+ 格式列表（分辨率/编码/预估大小），不落账号信息 | VERIFY-m2-video.md:11-16 |
| V-03 | 视频 | YouTube 解析（已知限制） | N1 | 部分格式解析失败属预期（未打包 quickjs-ng）；记录失败 format_id | VERIFY-m2-video.md:70-75；OPEN_QUESTIONS.md:144-146（Q27） |
| V-04 | 视频 | 抽测 ≥5 站点（计划书 M2 行 314） | N1 | B站、YouTube、抖音等 ≥5 站点能解析并下载 | 计划书行 314；OPEN_QUESTIONS.md:162-164（Q30 播放列表只解析第一条） |
| V-05 | 视频 | 单文件格式下载（无需合并） | N1、P1 | 队列进度 + 前台服务通知 + 进「已完成」 | app/src/main/AndroidManifest.xml:51-54（VideoDownloadService，dataSync） |
| V-06 | 视频 | 音视频分离下载与合并 | N1 | 下载中 → 合并中 → 单个 MP4；「已完成」可「打开」「分享」 | VERIFY-m2-video.md:23-26；OPEN_QUESTIONS.md:150-152（Q28 Transformer 未真机） |
| V-07 | 视频 | HLS 转 MP4 | N1 | 自动转封装；落「合并失败」须记录站点与 format_id | VERIFY-m2-video.md:28-31；Q28 |
| V-08 | 视频 | 暂停/继续/取消 | N1 | 断点续传不重下；取消后队列消失且不进「已完成」 | VERIFY-m2-video.md:33-36；OPEN_QUESTIONS.md:167-169（Q31） |
| V-09 | 视频 | 错误态 | N2 | 无网络→「无网络」；站点不支持→「站点不支持」；无效链接→「解析失败」；DRM→「有版权保护，无法下载」 | VERIFY-m2-video.md:38-43 |
| V-10 | 视频 | 重复下载提醒 | N1 | 「已经下载过」确认框，选「仍然下载」才入队 | VERIFY-m2-video.md:45-48 |
| V-11 | 视频 | 已完成列表 | N1 | 打开（系统选择器/播放器）、分享（系统分享面板）、删除（文件删除、列表项消失） | VERIFY-m2-video.md:50-54 |
| V-12 | 视频 | 进程被杀后恢复 | 手动杀进程 | 重开仍列 filesDir/video 最近 50 个；排队/下载中/暂停不恢复（.part 保留可续传） | VERIFY-m2-video.md:56-59；Q31 |
| V-13 | 视频 | 隐私与日志 | 全程 logcat | 不要求登录、不落 Cookie、URL 查询串被抹成 ?… | VERIFY-m2-video.md:61-64；DoD 行 333 |
| V-14 | 视频 | 16 KB 页设备加载 | 机型 C | Python 解释器与 Chaquopy .so 正常加载（spike 已核 PT_LOAD p_align ≥ 0x4000） | VERIFY-m2-video.md:66-68；ADR-video-engine.md:72-74（V2 全量校验） |

### 2.2 文件 Tab（来源 `docs/ADR-files-implementation.md:136-147`，10 项全覆盖）

| 编号 | 模块 | 验证项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- | --- |
| F-01 | 文件 | Mega 匿名单文件端到端 | N1、P3 | 识别 → 解析 → 下载 → 解密 → MAC 校验 → 落盘 → 打开/分享 | ADR-files-implementation.md:138；MegaCrypto（ADR-file-provider.md:280-309） |
| F-02 | 文件 | Mega 匿名文件夹 | N1 | 节点树（多层子目录、无法解密的节点）、客户端分页（每页 100）、目录内文件下载（父节点密钥解包） | ADR-files-implementation.md:139 |
| F-03 | 文件 | Mega 错误分类 | 构造失效/错密钥/限流/过期链接 | -9 链接失效、-14 密钥错误、-17 限流、-8 过期的提示正确 | ADR-files-implementation.md:140；ADR-file-provider.md:133-139（ProviderResult 错误分类） |
| F-04 | 文件 | 直链探测 | N1 | HEAD/Range 探测、Content-Disposition 文件名（含 filename* 与路径穿越）、不支持 Range 时单连接、未知大小、Range 被忽略 | ADR-files-implementation.md:141、:126（LinkDetector 域名状 token 误判） |
| F-05 | 文件 | 分片续传 | 杀进程、断网、暂停/继续、取消、票据过期 | 保留已落盘分片，不重下 | ADR-files-implementation.md:142；OPEN_QUESTIONS.md:293-295（Q59） |
| F-06 | 文件 | dataSync 前台服务时限 | 机型 C、超长任务 | ForegroundBudget 主动降级与后台续传无缝、进度不丢 | ADR-files-implementation.md:143；OPEN_QUESTIONS.md:298-300（Q60） |
| F-07 | 文件 | POST_NOTIFICATIONS 拒绝与授权 | P1 先拒后授 | 拒绝时降级为应用内进度；授权后通知有进度与动作按钮 | ADR-files-implementation.md:144；feature/files/src/main/AndroidManifest.xml:14-22（SystemForegroundService、DownloadActionReceiver） |
| F-08 | 文件 | MediaStore 落盘 | P3 | 重名追加 " (1)"、IS_PENDING 期间崩溃后的清理、ACTION_VIEW / ACTION_SEND 分享 | ADR-files-implementation.md:145；OPEN_QUESTIONS.md:302-304（Q61） |
| F-09 | 文件 | 空间不足与校验失败 | 构造 NO_SPACE / CHECKSUM_MISMATCH | NO_SPACE 有提示；校验失败删除 .part 且不落正式名 | ADR-files-implementation.md:146 |
| F-10 | 文件 | 123 / 百度 / 夸克 | N1 | 显示「暂不支持，需要登录」而不是消失 | ADR-files-implementation.md:147；README.md:22 |
| F-11 | 文件 | 两家网盘端到端 + 大文件断点续传（计划书 M3 行 316） | N1 | 2 家网盘端到端通过，含大文件断点续传 | 计划书行 316；ADR-files-implementation.md:138-142 |
| F-12 | 文件 | 任务记录含密钥 | 备份/导出场景 | filesDir/downloads/tasks/<id>.json 含 Mega 分享密钥与节点密钥；删任务同时删 JSON 与 .part | OPEN_QUESTIONS.md:293-295（Q59）；README.md:58 |

### 2.3 直播 Tab（来源 `docs/ADR-live-implementation.md:97-108`，10 项全覆盖）

| 编号 | 模块 | 验证项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- | --- |
| L-01 | 直播 | Media3 运行 | 机型 A/B/C | Media3 1.11.1 + compileSdk 37 构建已过（CI），真机运行不崩 | ADR-live-implementation.md:99 |
| L-02 | 直播 | B站 FLV/HLS | N1 | 起播时间、延迟、卡顿率与 ≥30 分钟稳定性达标 | ADR-live-implementation.md:100 |
| L-03 | 直播 | 虎牙 FLV | N1 | 可播；HLS 匿名 403 已禁用，只走 FLV | ADR-live-implementation.md:100；OPEN_QUESTIONS.md:258-261（Q50）；README.md:57 |
| L-04 | 直播 | 斗鱼 | N1 | 无播放地址（playUrls=false），仅分区/列表/详情；不得崩溃或假播放 | ADR-live-implementation.md:100、:92；OPEN_QUESTIONS.md:253-256（Q49） |
| L-05 | 直播 | FLV 走内置解析 | N1 | FLV 确由内置 FlvExtractor 处理 | ADR-live-implementation.md:101 |
| L-06 | 直播 | 明文 http | 任意 | 只播 https，明文 http 一律禁用 | ADR-live-implementation.md:102、:93；OPEN_QUESTIONS.md:278-281（Q55） |
| L-07 | 直播 | 地址过期重取 | N1、长播放 | 地址过期重取 + setMediaItem 恢复无感 | ADR-live-implementation.md:103 |
| L-08 | 直播 | 断网/切网/飞行模式 | N2、N3 | 错误文案可读 | ADR-live-implementation.md:104 |
| L-09 | 直播 | 多线路/多清晰度切换 | N1 | 音画连续 | ADR-live-implementation.md:107 |
| L-10 | 直播 | 弹幕层重排与性能 | 机型 A、分屏/折叠屏 | Canvas 帧率与同时在屏条数上限可接受（PiP 本片未做） | ADR-live-implementation.md:108 |
| L-11 | 直播 | B站弹幕 | N1 | getDanmuInfo 本机 IP 恒 -352 → 映射为可读错误；protover=3（brotli）不实现 | ADR-live-implementation.md:90；OPEN_QUESTIONS.md:267-273（Q52、Q53） |
| L-12 | 直播 | 虎牙弹幕 | N1 | 握手按可行性文档字段实现，本机 12 秒内无数据；记录是否收到弹幕 | ADR-live-implementation.md:91；OPEN_QUESTIONS.md:263-265（Q51） |
| L-13 | 直播 | 每平台多直播间抽测（计划书 M4 行 318） | N1 | 每个平台抽测多个直播间可播、弹幕正常 | 计划书行 318；docs/live-feasibility.md §6.7 |
| L-14 | 直播 | PiP / 后台播放 | 任意 | 本片未做（Q54），确认无残留入口、不崩溃 | ADR-live-implementation.md:105-106、:94；OPEN_QUESTIONS.md:275-277 |

### 2.4 工具 Tab（来源 `docs/ADR-tools-media-implementation.md:101-113` 与 `docs/ADR-tools-native-implementation.md:97-104`）

| 编号 | 模块 | 验证项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- | --- |
| T-01 | 工具/媒体 | A01 非精确裁剪是否无损 | 本地视频 | 结果页显示实际路径与 optimizationResult，确为无损 | ADR-tools-media-implementation.md:103 |
| T-02 | 工具/媒体 | A02 旋转 90° + 目标高度 | 本地视频 | 偶数对齐与画面方向正确 | ADR-tools-media-implementation.md:104 |
| T-03 | 工具/媒体 | A03 亮度/对比度/饱和度/色相 | 本地视频 | 叠加后颜色与预期一致 | ADR-tools-media-implementation.md:105 |
| T-04 | 工具/媒体 | A04 变速 | 本地视频 | 音高保持、响度符合音量设定、静音轨彻底 | ADR-tools-media-implementation.md:106 |
| T-05 | 工具/媒体 | A05 水印 | 多分辨率视频 | 字号自适应、文字清晰可读 | ADR-tools-media-implementation.md:107 |
| T-06 | 工具/媒体 | A06 多段拼接 | 同编码与跨编码素材 | 顺序与首尾衔接正确；跨编码自动重编码 | ADR-tools-media-implementation.md:108、:98 |
| T-07 | 工具/媒体 | A08 中间时间点截帧 | 长视频、HDR | seek 精度可用、截帧成功 | ADR-tools-media-implementation.md:109 |
| T-08 | 工具/媒体 | A09 AAC/m4a 输出 | 本地音频 | 系统播放器可识别（无 MP3 编码器） | ADR-tools-media-implementation.md:110、:96 |
| T-09 | 工具/媒体 | A11 容器识别 | 多种容器 | 识别结果与不支持容器提示文案正确（不覆盖 AVI/ASF/RealMedia） | ADR-tools-media-implementation.md:111、:97 |
| T-10 | 工具/媒体 | 导出中途取消 | 本地视频 | 清理 cacheDir 临时文件 | ADR-tools-media-implementation.md:112 |
| T-11 | 工具/媒体 | 磁盘满 | 构造空间不足 | 错误提示可读 | ADR-tools-media-implementation.md:113 |
| T-12 | 工具/媒体 | A07 / A10 | 待核 | ADR 真机清单未列 A07、A10（A09 无 MP3、A10 固定 MP4 属已知限制）；是否补验需 lead 定 | ADR-tools-media-implementation.md:96、:101-113 |
| T-13 | 工具/增强 | libenhance.so 16 KB 加载与推理 | 机型 C、模型 M1/M2 | 超分、补帧可加载可推理 | ADR-tools-native-implementation.md:99；scripts/verify-so-alignment.sh；native/enhance/build.gradle.kts:83、:89-90 |
| T-14 | 工具/增强 | 图片超分 | P4、SAF、模型 | Photo Picker 与 SAF 两条选图路径、1.5x/2x、导出到相册与 SAF 另存 | ADR-tools-native-implementation.md:100；ImageUpscaler（:111） |
| T-15 | 工具/增强 | 视频增强 | 本地视频、模型 | probe 信息、目标帧率与倍率、输出可播放 | ADR-tools-native-implementation.md:101；EnhancePipelineImpl（:111） |
| T-16 | 工具/增强 | 模型下载 | 模型 M1/M2、真实 URL | 许可弹窗、断点续传、sha256 校验失败与重试；占位 URL 期间必然失败属预期 | ADR-tools-native-implementation.md:102、:80；OPEN_QUESTIONS.md:337-348（Q67、Q68） |
| T-17 | 工具/增强 | 增强前台服务 | P1、机型 C | 通知栏进度、取消、onTimeout 降级后的续跑与收尾通知、唤醒锁释放 | ADR-tools-native-implementation.md:103；feature/tools/src/main/AndroidManifest.xml:13-16（dataSync、mediaProcessing）；OPEN_QUESTIONS.md:362-366（Q71） |
| T-18 | 工具/增强 | 工具 shell | 机型 A、宽屏 | 分组、搜索、进入与返回、不可用项置灰与原因、宽屏布局 | ADR-tools-native-implementation.md:104 |
| T-19 | 工具/增强 | 增强设置（线程数/FP16/后端） | :native:enhance 已合入 | 三项可调；backend 仅 auto/cpu/vulkan（Vulkan 编译期关闭） | ADR-tools-native-implementation.md:114-118；OPEN_QUESTIONS.md:432-435（Q84 EnhanceNative）；README.md:55 |
| T-20 | 工具/增强 | 内存预算 | 机型 A/C | EnhanceBudget = availMem×0.35，夹 96–384 MB；每像素系数仍为推算值 | ADR-tools-native-implementation.md:108-112；OPEN_QUESTIONS.md:350-354、:374-378（Q69、Q73） |

### 2.5 修图 Tab（来源 `docs/ADR-photo-implementation.md:105-117`，11 项全覆盖 + Slice 2）

| 编号 | 模块 | 验证项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- | --- |
| P-01 | 修图 | 12 / 48 / 108 MP 大图 | P4、机型 A | 预览解码耗时、导出峰值内存、导出耗时与降采样提示；不 OOM（计划书 M5.5 行 322） | ADR-photo-implementation.md:107 |
| P-02 | 修图 | Photo Picker 多选 | P4 | >100 张多选与批量上一张/下一张切换 | ADR-photo-implementation.md:108 |
| P-03 | 修图 | 裁剪 | P4 | 单指缩放、框拖动、比例锁定；导出结果与预览框一致（归一化矩形换算） | ADR-photo-implementation.md:109；OPEN_QUESTIONS.md:108-111（Q20） |
| P-04 | 修图 | 连续 32 步撤销/重做 | P4 | 重放耗时与内存可接受（最多 32 步、每步 ≤2 MP） | ADR-photo-implementation.md:110、:100 |
| P-05 | 修图 | EXIF 读写与清除 | P4 | 读取（含 GPS）、改写单标签、仅清位置、一键清除；导出文件复核无 GPS | ADR-photo-implementation.md:111；OPEN_QUESTIONS.md:118-121、:134-137（Q22、Q25） |
| P-06 | 修图 | 保存到相册与 SAF 另存 | P3 | Android 11+ MediaStore IS_PENDING 流程与 SAF 另存为均可用 | ADR-photo-implementation.md:112 |
| P-07 | 修图 | 分享 | P3 | FileProvider Uri 授权给第三方 App（微信/相册/文件管理器） | ADR-photo-implementation.md:113；app/src/main/AndroidManifest.xml:40-48（${applicationId}.fileprovider） |
| P-08 | 修图 | 目标大小二分求质量 | JPEG、WebP | 收敛与最终字节数符合预期 | ADR-photo-implementation.md:114 |
| P-09 | 修图 | 导出中途取消 | P4 | 进度条停止、临时文件清理、不留半成品 | ADR-photo-implementation.md:115 |
| P-10 | 修图 | WebP / PNG 导出 | P4 | WebP 质量参数生效；PNG 忽略质量 | ADR-photo-implementation.md:116 |
| P-11 | 修图 | 低内存降级 | 低内存机型 | exportBudgetBytes() 降级触发 | ADR-photo-implementation.md:117 |
| P-12 | 修图 | 调色与滤镜链（Must 7） | P4 | 10 项调整 + 18 个预设（16 矩阵 + 2 LUT）预览与导出一致 | ADR-photo-implementation.md:126、:133-136；ToneProgram / ColorMatrixMath / Lut3D / LutFilters；OPEN_QUESTIONS.md:320-323（Q65 无自动化测试） |
| P-13 | 修图 | 标记层（Must 8） | P4 | 涂鸦/文字/形状/马赛克；线宽 = stroke×min(w,h)、马赛克块 = 短边×strength/8；标记恒排 Pipeline 最后 | ADR-photo-implementation.md:128-141；MarkupGeometry / MarkupOverlay / MarkupRenderer；OPEN_QUESTIONS.md:315-318（Q64） |
| P-14 | 修图 | 应用到全部 | 多张不同长宽比 | 已知会变形（Q66），记录表现，不作为通过项 | ADR-photo-implementation.md:136；OPEN_QUESTIONS.md:325-328 |
| P-15 | 修图 | Must 12 一键设为 App 背景 | 待核 | 未实现（依赖 M1 背景层出口）；是否纳入 v1.0.0 需 lead 定 | ADR-photo-implementation.md:101、:119-122 |

### 2.6 我的 / 更新 / 设置 / 关于（ADR 未列真机清单，按 `docs/ADR-me-update-implementation.md` §2–§7 与 Q75–Q85 自拟）

| 编号 | 模块 | 验证项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- | --- |
| M-01 | 我的 | 首次启动免责声明 Gate | 全新安装 | 未同意只显示不可取消确认弹窗；「同意」写 DataStore 并渲染主界面；「退出」结束 Activity | ADR-me-update-implementation.md:29-34；MainActivity.kt:208（DisclaimerGate）；OPEN_QUESTIONS.md:424-427（Q82） |
| M-02 | 我的 | 免责声明重看 | 已同意 | 「我的 → 免责声明」「关于 → 免责声明」可打开全文；App 内文案与 docs/DISCLAIMER.md 正文一致 | ADR-me-update-implementation.md:34；app/src/main/assets/disclaimer_v2.md；DisclaimerContent.kt:13-15 |
| M-03 | 我的 | 文案版本递增 | 把 CURRENT_VERSION 改为 3 | 升级后要求重新确认 | DisclaimerContent.kt:13-17；docs/DISCLAIMER.md:3-4 |
| M-04 | 我的 | 公告拉取与回退 | N1、N2 | 主源 → 镜像 → DataStore 缓存 → 内置 assets/announcements.json；页脚显示数据来源 | ADR-me-update-implementation.md:20-27；AnnouncementRepository |
| M-05 | 我的 | 公告过滤与已读红点 | 构造 minVersion/maxVersion | 按版本（含边界）过滤、按 date 倒序；important 未读显示红点并在免责声明确认之后弹一次 | ADR-me-update-implementation.md:20-27 |
| M-06 | 我的 | 公告 schema 异常 | 构造损坏 JSON 或 schemaVersion≠1 | 整份作废并回退内置 | ADR-me-update-implementation.md:20-27 |
| M-07 | 更新 | 检查更新 | N1 | 匿名 GET releases/latest（Accept: application/vnd.github+json、User-Agent: saki-LinkDeck）、带 ETag 的 If-None-Match | ADR-me-update-implementation.md:36-46；OPEN_QUESTIONS.md:428-431（Q83） |
| M-08 | 更新 | 6 小时节流与强制检查 | 6 小时内重复检查 | 间隔内用缓存并标记 skippedByInterval；手动「检查更新」force=true 可强制 | ADR-me-update-implementation.md:36-46 |
| M-09 | 更新 | 下载与校验 | N1 | 断点续传；存在 <apk>.sha256 时校验，缺失时提示「发布未提供校验值」 | ADR-me-update-implementation.md:36-46；OPEN_QUESTIONS.md:396-399（Q75） |
| M-10 | 更新 | 安装 | P2 | 拉起系统安装器完成安装 | feature/me/src/main/AndroidManifest.xml（REQUEST_INSTALL_PACKAGES、UpdateService）；UpdateInstaller |
| M-11 | 更新 | 忽略此版本 | N1 | updateIgnoredTag 生效，不再提示 | ADR-me-update-implementation.md:36-46 |
| M-12 | 更新 | 前台服务超时 | 机型 C、超长下载 | onTimeout 后 stopForeground(STOP_FOREGROUND_REMOVE) 并在界面提示已降级 | ADR-me-update-implementation.md:36-46；OPEN_QUESTIONS.md:400-403（Q76 三参签名未核） |
| M-13 | 设置 | 通用项 | 机型 A/B | UI 模式下拉、主题跳转、语言（API 33+ 可用，API 31–32 置灰并写原因）、通知开关 | ADR-me-update-implementation.md:47-55；OPEN_QUESTIONS.md:404-407（Q77） |
| M-14 | 设置 | 缓存清理 | 已产生缓存 | 先统计再清：cacheDir/theme_bg + Coil 内存缓存、cacheDir/updates + okhttp + temp、filesDir/video 下 part/ytdl/temp（仅当下载队列无进行中任务）；HistoryCleaner 删 history- 前缀任务 | ADR-me-update-implementation.md:47-55；OPEN_QUESTIONS.md:412-415（Q79 Coil 磁盘缓存未调用） |
| M-15 | 设置 | 诊断导出 | 已产生错误日志 | 收集 [app]/[device]/[recent-errors]；脱敏 authorization/token/api_key/secret/password/cookie/bearer、gh[pousr]_*、长度 ≥40 令牌串；ACTION_SEND 纯文本截断 60000 字符；SAF CreateDocument 保存 | ADR-me-update-implementation.md:47-55；DiagnosticsCollector |
| M-16 | 设置 | 增强参数组 | :native:enhance 已合入 | 线程数/FP16/后端可调；模块不存在时整组置灰并写原因 | ADR-me-update-implementation.md:47-55；OPEN_QUESTIONS.md:432-435（Q84） |
| M-17 | 关于 | 关于页内容 | 机型 A | 版本卡、构建信息（包名/minSdk/targetSdk）、24 项开源许可列表、来源台账摘要、免责声明入口、检查更新入口、源码链接 | ADR-me-update-implementation.md:57-61；AboutContent.kt；OPEN_QUESTIONS.md:20-23（Q1 源码链接待核） |
| M-18 | 关于 | 隐藏入口 | 关于页 | 版本卡连点 7 次或长按进入 PerfPage（8,000,000 次整数混合 + 24 MB SHA-256） | ADR-me-update-implementation.md:57-61；PerfBenchmark |
| M-19 | 我的 | C01 推广位 | N1 | 三条推广入口可见，点击后用系统浏览器打开带推广参数的第三方链接；免责声明 v2 第 8 条已覆盖免责 | Promotion.kt:28-60（items）、:66-90（PromotionSection，ACTION_VIEW）；docs/DISCLAIMER.md:37-39；OPEN_QUESTIONS.md:420-423（Q81 已关闭） |
| M-20 | 我的 | 公告与 Gate 的先后 | 全新安装 | 重要公告在免责声明确认之后弹一次 | ADR-me-update-implementation.md:20-27 |

### 2.7 主题与背景（来源 `docs/ADR-theme-background.md:323-332`，8 条全覆盖）

| 编号 | 模块 | 验证项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- | --- |
| G-01 | 主题 | 四档均正常 | 机型 A/B/C | 高/中/低/关逐档切换正常并截图存档；参数符合 §4.1（blurSigma 4/8/0/0、surfaceTintAlpha 0.10/0.35/0.72/1.00、LOW 半透明纯色+1dp 描边、OFF 不透明纯色） | ADR-theme-background.md:202-216、:323-332；FloatingBottomBar.kt:328-332、:406-411 |
| G-02 | 背景 | 三种背景即时生效 | 机型 A | 纯色/渐变/图片即时生效，切换不整树重组 | ADR-theme-background.md:323-332；BackgroundHost（MainActivity.kt:271） |
| G-03 | 背景 | 取色驱动主题与玻璃着色 | 图片背景 | 从背景取色驱动主题色与玻璃着色（目标取色 ≤50 ms @64×64 缩略图） | ADR-theme-background.md:252-256、:323-332；OPEN_QUESTIONS.md:227-229（Q43 LruCache key 不含 mtime） |
| G-04 | 主题 | 四档性能数据 | 机型 A | HIGH ≤2.0 ms@120Hz、MEDIUM ≤1.0 ms、LOW ≤0.2 ms、OFF ≈0；结果写入 docs/perf/m1-glass-tiers.md（目录当前不存在） | ADR-theme-background.md:240-256 |
| G-05 | 许可 | liquid 文件头与台账 | 任意 | liquid 5 文件 Apache-2.0 文件头保留、PROVENANCE.md 已更新、CI 文件头检查通过 | ADR-theme-background.md:323-332；scripts/check-license-headers.sh；build.yml:34-36 |
| G-06 | 许可 | 无只参考项目代码 | 任意 | 无 PureLive / PanDL / link-downloader 代码；Coil / palette / datastore 已登记 THIRD_PARTY_NOTICES.md | ADR-theme-background.md:323-332；THIRD_PARTY_NOTICES.md:61-64 |
| G-07 | 数据 | DataStore 配置与旧键迁移 | 旧版 SharedPreferences 存在 | 配置带 schema_version；旧键迁移有单测（ThemeMigrationTest 未在 CI 执行）；旧键不删 | ADR-theme-background.md:323-332；OPEN_QUESTIONS.md:14、:182-211、:240-243（Q34–Q38、Q46） |
| G-08 | 主题 | 视频播放页无实时模糊 | 机型 A | 视频播放页上方不使用实时模糊 | ADR-theme-background.md:231-237、:323-332 |
| G-09 | 主题 | 自动降档 | 机型 A | JankStats 未实现 → 不会自动降档；确认无「已自动降低玻璃档位」Snackbar 误触发 | OPEN_QUESTIONS.md:207-210（Q39） |
| G-10 | 背景 | 内置壁纸 | 任意 | assets/wallpapers 未随包提供，个性化页只有「从相册选择」 | OPEN_QUESTIONS.md:212-215（Q40）；README.md:45 |

### 2.8 ADR 真机清单覆盖对照

| 来源 ADR | ADR 内真机项数 | 本文编号 | 覆盖 |
| --- | --- | --- | --- |
| docs/VERIFY-m2-video.md:6-68 | 12 | V-01–V-14（含 V-04 计划书 M2 抽测） | 全覆盖 |
| docs/ADR-files-implementation.md:136-147 | 10 | F-01–F-12（含 F-11 计划书 M3、F-12 Q59） | 全覆盖 |
| docs/ADR-live-implementation.md:97-108 | 10 | L-01–L-14（含 L-11/L-12 弹幕、L-13 计划书 M4、L-14 未做项） | 全覆盖 |
| docs/ADR-tools-media-implementation.md:101-113 | 11 | T-01–T-12（A07、A10 ADR 未列，标待核） | 全覆盖 |
| docs/ADR-tools-native-implementation.md:97-104 | 6 | T-13–T-20（含 T-19、T-20 Slice 2） | 全覆盖 |
| docs/ADR-photo-implementation.md:105-117 | 11 | P-01–P-15（含 Slice 2 的 P-12–P-15） | 全覆盖 |
| docs/ADR-theme-background.md:323-332 | 8 | G-01–G-10 | 全覆盖 |
| docs/ADR-me-update-implementation.md | 0（未列） | M-01–M-20（自拟） | 自拟 |

## 三、跨模块联调项

| 编号 | 联调项 | 前置条件 | 预期结果 | 失败时排查点 |
| --- | --- | --- | --- | --- |
| X-01 | 底栏五项切换 | 机型 A | 视频/文件/直播/工具/修图五项可切换，图标与文案正确（Videocam / Folder / LiveTv / Build / Photo；tab_video / tab_files / tab_live / tab_tools / tab_photo），底栏不拥挤（计划书 M0 行 310） | core/ui/src/main/java/com/saki/linkdeck/ui/component/bottombar/MainDestinations.kt；OPEN_QUESTIONS.md:35-38（Q4）；MainActivity.kt:238-240 |
| X-02 | 左上角头像入口 | 机型 A | 头像入口可打开「我的」（六 Tab 中「我的」不在底栏） | MainActivity.kt（MeAvatarEntry）；OPEN_QUESTIONS.md:25-28（Q2） |
| X-03 | 宽屏 rail 模式 | 宽屏机型（widthDp ≥ 840，或 ≥600 且高宽比 <1.2） | 头像入口与 SideRail header 的展开/收起按钮不重叠 | OPEN_QUESTIONS.md:25-28（Q2）；MainActivity.kt:238-240（useNavigationRail） |
| X-04 | 设置页底部留白 | 机型 A | SettingPager（bottomInnerPadding = 0.dp）底部无多余留白 | OPEN_QUESTIONS.md:30-33（Q3） |
| X-05 | 玻璃四档切换 | 机型 A/B/C | 高/中/低/关四档在底栏与顶栏即时生效，LOW/OFF 走纯色降级 | ADR-theme-background.md:202-216、:231-237；FloatingBottomBar.kt:328-332；BlurExt.kt:31-45 |
| X-06 | AUTO 判定与缓存 | 机型 A/B/C | DeviceCapability 一次性采集并缓存 device_capability，7 天刷新；AUTO 取三项最低档；runtimeShaderSupported=false 最高 MEDIUM，renderEffectSupported=false 最高 LOW | ADR-theme-background.md:220-229；Lens.kt |
| X-07 | 自动降档 | 机型 A | 未实现（Q39），不应出现降档 Snackbar；如出现说明有未登记实现 | OPEN_QUESTIONS.md:207-210 |
| X-08 | 视频播放页无实时模糊 | 机型 A | 播放页上方无实时模糊 | ADR-theme-background.md:231-237 |
| X-09 | 视频下载通知 | N1、P1 | VideoDownloadService 前台通知显示进度与状态 | app/src/main/AndroidManifest.xml:51-54 |
| X-10 | 文件下载通知与动作 | N1、P1 | WorkManager 前台通知显示进度；暂停/继续/取消动作可用（BroadcastReceiver + goAsync，进程被杀靠 WorkManager 恢复） | feature/files/src/main/AndroidManifest.xml:14-22；ADR-files-implementation.md:130 |
| X-11 | 增强任务通知 | P1、机型 C | EnhanceService 通知进度、取消可用、onTimeout 降级后续跑与收尾通知、唤醒锁释放 | feature/tools/src/main/AndroidManifest.xml:13-16；ADR-tools-native-implementation.md:56-63；OPEN_QUESTIONS.md:362-366（Q71） |
| X-12 | 应用更新通知 | N1、P1、P2 | UpdateService/UpdateNotifier 通知下载进度与安装提示 | feature/me/src/main/AndroidManifest.xml（UpdateService）；ADR-me-update-implementation.md:36-46 |
| X-13 | 四类通知并存 | N1、P1 | 视频下载、文件下载、增强、应用更新同时进行时通知不互相覆盖、渠道与分组清晰 | 四个 service 清单项（X-09–X-12）；排查用「设置 → 诊断」导出 |
| X-14 | dataSync 时限降级 | 机型 C、长任务 | 24 小时累计 6 小时上限触发前由 ForegroundBudget（5h45m）主动降级为普通后台 Work 续传，进度不丢 | OPEN_QUESTIONS.md:298-300（Q60）；ADR-files-implementation.md:143 |
| X-15 | POST_NOTIFICATIONS | P1 拒绝/授权 | 拒绝时四类任务均降级为应用内进度；授权后通知恢复 | app、feature/files、feature/tools 清单均声明 POST_NOTIFICATIONS；ADR-files-implementation.md:144 |
| X-16 | 安装未知应用 | P2 | 更新安装时系统授权流程可完成；拒绝时不崩 | feature/me/src/main/AndroidManifest.xml（REQUEST_INSTALL_PACKAGES）；UpdateInstaller |
| X-17 | 存储与 SAF | P3 | MediaStore Downloads 落盘（RELATIVE_PATH=Download、IS_PENDING、重名 " (1)"）与 SAF CreateDocument（诊断导出、修图/增强另存）均可用 | OPEN_QUESTIONS.md:302-304（Q61）；ADR-me-update-implementation.md:47-55；ADR-photo-implementation.md:112；ADR-tools-native-implementation.md:124 |
| X-18 | 遗留权限复核 | 任意 | app 清单声明 MANAGE_EXTERNAL_STORAGE、RECORD_AUDIO、SYSTEM_ALERT_WINDOW，但功能范围未使用；确认无运行时申请、无越权行为 | app/src/main/AndroidManifest.xml（权限声明段）；**待核**：是否应移除（核法：`grep -rn "RECORD_AUDIO\|SYSTEM_ALERT_WINDOW\|MANAGE_EXTERNAL_STORAGE" app feature core native` 看是否有调用） |
| X-19 | 16 KB 页设备冷启动 | 机型 C | 冷启动成功，Python/Chaquopy 与 libenhance.so 均可加载 | VERIFY-m2-video.md:66-68；ADR-video-engine.md:72-74；scripts/verify-so-alignment.sh；native/enhance/build.gradle.kts:83 |
| X-20 | 与旧版 com.saki.videocut 并存安装 | 机型 A、已装旧版 | 两包可同时安装、互不覆盖（applicationId 不同：com.saki.linkdeck vs com.saki.videocut；签名不同不影响并存）；各自数据目录独立 | app/build.gradle.kts:113；计划书行 326「旧版覆盖安装/升级流程通过（若包名相同）【待确认】」→ 本仓库包名不同，结论为并存；**待核**：旧版 APK 是否可用于实测（核法：向用户索取旧版包或确认无需实测） |
| X-21 | 首次启动免责声明 Gate | 全新安装 | Gate 包住 MainActivity 全部内容；未同意不可绕过；同意后主界面渲染；后续重构 NavDisplay 外层须保持 Gate 在最外层 | MainActivity.kt:105、:208；ADR-me-update-implementation.md:29-34；OPEN_QUESTIONS.md:424-427（Q82） |
| X-22 | 升级安装保留设置 | 同包名升级（1.0.0 → 后续版本） | DataStore me.preferences_pb 的 13 个键与旧 SharedPreferences 的 15 个键、主题键全部保留；设置/主题/公告已读/免责同意版本不丢 | ADR-me-update-implementation.md:68-72；OPEN_QUESTIONS.md:14（主题旧键不删）；**待核**：本次无第二个版本可测（核法：等 1.0.1 或用同 versionCode 重装验证「重装保留」） |

## 四、发布前清单

| 编号 | 事项 | 现状证据 | 待办与负责人 |
| --- | --- | --- | --- |
| R-01 | 模型真实 URL 回填（Q68） | `feature/tools/src/main/assets/enhance_models.json` 两个模型 url 指向 GitHub Release（cysakiovo/saki-LinkDeck，tag models-v1）与阿里云 OSS 占位，placeholder=true；sha256 与 sizeBytes 是旧项目真实模型文件的值；`README.md:56` 已声明回填前「超分增强」与「补帧」不可用；`docs/OPEN_QUESTIONS.md:344-348` | 上传模型（GitHub Release 或 OSS，选项 A/B/C）→ 回填 url → 重新核对 sha256 与 sizeBytes → 真机跑 T-16。负责人：用户（上传）+ lead（回填）。**需 lead 决策**：v1.0.0 是否接受「增强模型不可用」发布 |
| R-02 | 签名密钥库与 4 个 secrets | `docs/RELEASE.md:19-49`（§2 密钥库与 secrets）、`:84-109`（§6 本地签名，v1.0.0 采用；:105 密钥库 /root/work/_apps/_keystore/saki-release.jks 别名 saki；:106 证书 DN CN=saki-VideoCut，RSA 2048；:107 已产出 saki-LinkDeck_v1.0.0_1_release-signed.apk 32,817,694 B 与 sha256）；`.github/workflows/release.yml:81-106`、`:134-139` | ①确认本地签名 APK 即 v1.0.0 发布产物，并手动上传 APK + SHA256SUMS 到 GitHub Releases（RELEASE.md:109）；②密钥库与口令不在仓库，须异地备份（RELEASE.md:31 丢失将无法覆盖升级）；③是否补配 4 个 secrets 以恢复 CI 签名需 lead 决策。负责人：用户（密钥库/上传）+ lead（决策） |
| R-03 | C01 推广文案（Q81） | 已填三条：`feature/me/src/main/java/com/saki/linkdeck/me/promotion/Promotion.kt:28-60`（ginka 行 30-38、yyssr 行 39-47、yzt 行 48-56），来源标注为旧版 saki-VideoCut 工具页（`app/src/main/java/com/saki/videocut/ui/ToolsScreen.kt:66-115` 与 `strings_tools.xml`）；`docs/OPEN_QUESTIONS.md:420-423` Q81 已关闭；`docs/DISCLAIMER.md:37-39`（v2 第 8 条） | ①**待核**：sourceNote 引用的 `com/saki/videocut` 路径不在本仓库（本轮 `ls app/src/main/java/com/saki/` 只有 linkdeck）→ 需用户提供旧版仓库或确认引用可接受；②三条链接为带推广参数的第三方站点（api.ginka.asia、lpmc20.yyssr.net、yzt.moe），发布前请用户最终确认文案与合规；③真机验证点击跳转（M-19）。负责人：用户确认 + 需真机 |
| R-04 | 免责声明文案确认 | v2 已重置为 8 条：`docs/DISCLAIMER.md:1-46`（§1 源码公开 行 9、§2 隐私 行 13、§3 内容版权 行 17、§4 免责 行 21、§5 许可 行 25、§6 提取限制 行 29、§7 AI 模型 行 33、§8 推广链接 行 37；变更记录 行 43-46：v2 按旧版「安全声明」重置，v1 未随任何版本发布）；App 内 `app/src/main/assets/disclaimer_v2.md` 与正文一致（本轮 diff 仅差引用说明与变更记录）；代码 `DisclaimerContent.kt:13-15`（CURRENT_VERSION=2） | ①请用户确认 v2 措辞（尤其第 7 条 AI 模型、第 8 条推广链接）；②`docs/ADR-me-update-implementation.md:32` 仍写 `CURRENT_VERSION(1)` 需更正；③若再改文案必须递增版本号并要求重新确认（DISCLAIMER.md:3-4）。负责人：用户确认 + lead 改文档 |
| R-05 | announcements.json 内容 | 仓库根 `announcements.json` 与 `app/src/main/assets/announcements.json` 内容一致，均为 `{"schemaVersion":1,"updatedAt":"2026-12-08","announcements":[]}`（本轮核对）；主源 `https://raw.githubusercontent.com/cysakiovo/saki-LinkDeck/main/announcements.json`、镜像 jsDelivr（ADR-me:20-27） | ①决定 v1.0.0 是否带公告（当前为空数组，App 会走内置回退且无红点）；②若填内容，主源文件须与仓库根文件同步，且 schemaVersion 必须为 1；③真机验证 M-04–M-06。负责人：lead + 用户（内容） |
| R-06 | v1.0.0 标签发布流程 | `docs/RELEASE.md:51-65`（§3：checkout integration/v1.0.0 → tag v1.0.0 → push → assembleRelease（isMinifyEnabled、isShrinkResources）→ apksigner verify → 产物 + SHA256SUMS → gh release create）；`release.yml:103-106`（未配置签名时只 warning，不创建 Release）、`:134-139` | ①按 §6 本地签名路径产出并手动上传；②R8 keep 不足会导致 release 构建缺类（RELEASE.md:80）→ 需一次 release 构建验证；③**待核**：HEAD `0450863` 是否为最终发布提交（整理期间有并发提交）。负责人：lead |
| R-07 | README 最终复核 | `README.md:10-51` 功能范围、`:53-62` 已知限制、`:64-72` 免责声明（已 v2）、`:62` 发布签名说明 | ①更正 `README.md:61`（CI 已加 testDebugUnitTest 观察期，build.yml:98-111）；②补「自动降档未实现」（Q39）与「PiP/后台播放未做」（Q54）；③确认 M6 内容（公告/更新/设置/关于/推广位）已在 `README.md:44-47` 写全。负责人：lead |
| R-08 | THIRD_PARTY_NOTICES 最终复核 | `THIRD_PARTY_NOTICES.md:9-132`（§1–§10）、`:66-70`（§4 已核清）、`:73-80`（§5 保留义务）、`:122-130`（§10 M6 零新增依赖） | ①更正 `:80`（关于页已内置 24 项许可列表，见 ADR-me:57-61）；②与 `docs/PROVENANCE.md`、`docs/licenses-audit.md` 三处一致性复核（audit 行 90-93/107 滞后）；③确认推广链接不涉及新的第三方代码许可（仅外链）。负责人：lead |
| R-09 | Release 资产补 `.sha256` | `release.yml:117-127` 只产 `SHA256SUMS`；`docs/OPEN_QUESTIONS.md:396-399`（Q75：App 仅在存在 `<apk>.sha256` 或同名 `.sha256` 时校验） | 发布时额外产出 `<apk>.sha256` 资产（本地签名路径同样需要），否则 App 内更新永远提示「发布未提供校验值」。负责人：lead |
| R-10 | 更新通道前置 | `docs/ADR-me-update-implementation.md:36-46`；`docs/OPEN_QUESTIONS.md:428-431`（Q83 匿名限流 60 次/小时/IP）；公告主源/镜像同 R-05 | 确认 `cysakiovo/saki-LinkDeck` 仓库已公开且存在 releases（否则检查更新恒失败）；真机跑 M-07–M-12。负责人：用户（仓库权限）+ 需真机 |

## 五、风险与优先级

### 5.1 P0（阻塞发布）

| 编号 | 风险 | 理由（证据） | 建议负责人 |
| --- | --- | --- | --- |
| P0-1 | 六个 Tab 与主题背景零真机验证 | 计划书 §9 行 330–331 要求真机确认；`docs/VERIFY-m2-video.md:3-4`、各 ADR §9/§10/§12 真机清单、`docs/ADR-theme-background.md:323-332`（8 条全未勾选） | 需真机（用户）+ lead 排期 |
| P0-2 | 性能基线缺失，DoD 行 332 无法判定 | `docs/BASELINE.md:64-73` 表为空；`docs/perf/` 不存在；仓库内无旧版基线数据 | 需真机 + lead（补 docs/perf/m1-glass-tiers.md） |
| P0-3 | 发布签名方式偏离 DoD 且门禁已降级 | 计划书行 329 要求「Release 包由 CI 签名生成」；现为本地签名（`docs/RELEASE.md:84-109`），`release.yml:103-106` 由 error 降为 warning、`:134-139` 未签名时不创建 Release；4 个 secrets 未配置 | lead 决策 + 用户（密钥库/secrets） |
| P0-4 | 增强模型不可用（URL 占位 + 超分权重不提供下载） | `docs/OPEN_QUESTIONS.md:337-348`（Q67、Q68）；`README.md:56` 已声明；功能入口存在但必然失败 | lead 决策（是否接受 v1.0.0 无增强）+ 用户（上传模型） |
| P0-5 | 更新通道端到端未验且缺 `.sha256` 资产 | 计划书行 334；`docs/OPEN_QUESTIONS.md:396-403`（Q75、Q76）；仓库尚无 v1.0.0 Release | 需真机 + lead（R-09） |
| P0-6 | 整理期间有并发提交，发布基线不确定 | 任务书基线 HEAD `653df86`，整理期间前进到 `0450863`；发布前须冻结并确认最终提交 | lead |

### 5.2 P1（发布前应做）

| 编号 | 事项 | 理由（证据） | 建议负责人 |
| --- | --- | --- | --- |
| P1-1 | 更正 `README.md:61` 的 CI 描述 | 与 `build.yml:98-111`（已加 testDebugUnitTest 观察期）不一致 | lead |
| P1-2 | 更新 `docs/licenses-audit.md:90-93`、`:107` | WebView 资产已核清（`THIRD_PARTY_NOTICES.md:66-68`）且已随 APK 分发（`docs/BASELINE.md:27-28`），audit 仍写「核清前不要分发」 | lead |
| P1-3 | 更正 `THIRD_PARTY_NOTICES.md:80` 与 `docs/ADR-me-update-implementation.md:32` | 关于页已内置许可列表；免责声明版本已为 2 | lead |
| P1-4 | 关于页源码链接改指本仓库（Q1） | `docs/OPEN_QUESTIONS.md:20-23`；GPL-3.0 要求提供修改后源码；`core/ui/src/main/res/values/strings.xml:11` 仍存在 | lead |
| P1-5 | Release 资产补 `<apk>.sha256`（R-09） | Q75；否则 App 内校验分支永不触发 | lead |
| P1-6 | `scripts/verify-so-alignment.sh` 与 fixtures 检查入 CI | `docs/ADR-tools-native-implementation.md:95` 声称 CI 会跑，实际 `.github/workflows/` 无引用（本轮 grep 零命中）；`scripts/files-fixtures-check.py`、`scripts/live-fixtures-check.py` 同样无引用 | lead |
| P1-7 | 单元测试从观察期转门禁 | `build.yml:98-111`（continue-on-error）；Q11/Q24/Q46/Q63/Q65/Q80 | lead |
| P1-8 | 复核 app 清单遗留权限 | MANAGE_EXTERNAL_STORAGE、RECORD_AUDIO、SYSTEM_ALERT_WINDOW 与功能范围不符（X-18） | lead |
| P1-9 | 确认 Q59 任务记录含密钥的处置 | `docs/OPEN_QUESTIONS.md:293-295`；`README.md:58` 已写备份排除；是否需要「一键清除任务记录」待定（ADR-files:127） | 用户确认 + lead |
| P1-10 | 确认 announcements.json 空数组可接受 | R-05；空数组时无公告、无红点 | 用户 + lead |
| P1-11 | 推广链接 sourceNote 引用路径核实 | R-03；`com/saki/videocut` 不在本仓库 | 用户 |

### 5.3 P2（可推到 1.0.x）

| 编号 | 事项 | 理由（证据） | 建议负责人 |
| --- | --- | --- | --- |
| P2-1 | 玻璃自动降档 | Q39（firstFrameMs 未采集、JankStats 未实现） | lead |
| P2-2 | 内置壁纸、ShapeSpec 接线、Miuix 个性化套 | Q40、Q45、Q42 | lead |
| P2-3 | 直播：斗鱼播放签名、B站 Wbi 搜索、虎牙 HLS、弹幕 brotli、抖音/快手/YouTube | Q48–Q53、Q57；`README.md:57` | lead + 用户（平台范围） |
| P2-4 | 直播 PiP / MediaSession / 后台播放 | Q54；需解除 app manifest 禁区 | lead |
| P2-5 | 视频：quickjs-ng、播放列表选集、下载队列持久化、Transformer 真机验证 | Q27、Q28、Q30、Q31 | lead |
| P2-6 | 修图：Must 12 设为背景、标记层几何操作、应用到全部变形、高光/阴影 | `docs/ADR-photo-implementation.md:101`、Q64、Q66、`README.md:60` | lead |
| P2-7 | 工具：Vulkan 开启、A14 局部预览完整验收、修图接入 GallerySaver | `README.md:55`、Q70/Q74、`docs/ADR-tools-native-implementation.md:125` | lead |
| P2-8 | 语言切换支持 API 31–32 | Q77 | lead |
| P2-9 | 上游 commit hash 与 ncnn 来源记录 | Q6、Q72 | lead |
| P2-10 | ONNX Runtime 是否在构建内 | `docs/licenses-audit.md:98`；本轮 grep 无 onnx 命中 | lead |

## 附录 A 待核清单（怎么核）

| 编号 | 待核事项 | 核法 |
| --- | --- | --- |
| A-1 | 计划书 §9 第 11 条 DoD 指哪一条 | 读计划书行 329–338；或由 lead 指认 |
| A-2 | HEAD `0450863` 对应的 CI 是否全绿、run id | GitHub Actions 页面或 `gh run list --branch integration/v1.0.0`（本轮不联网） |
| A-3 | 关于页源码链接与 24 项许可列表是否已接线 | 读 `feature/me/src/main/java/com/saki/linkdeck/ui/screen/about/AboutScreen.kt` 与 `AboutContent.kt` |
| A-4 | ONNX Runtime 是否属当前构建 | `grep -ri onnx` 全仓 + 解包 APK 查 lib/ 与 assets/ |
| A-5 | 旧版 com.saki.videocut 是否有性能基线或 APK 可比 | 向用户索取；仓库内无旧版性能数据 |
| A-6 | 旧版 APK 是否可用于并存安装实测（X-20） | 向用户索取旧版包 |
| A-7 | 推广链接 sourceNote 引用的旧版路径 | 向用户索取旧版仓库；本仓库 `app/src/main/java/com/saki/` 下只有 linkdeck |
| A-8 | app 清单遗留权限是否有调用 | `grep -rn "RECORD_AUDIO\|SYSTEM_ALERT_WINDOW\|MANAGE_EXTERNAL_STORAGE" app feature core native` |
| A-9 | 各模块日志标签 | `grep -rn "Log\.\|TAG =" feature/*/src/main/java core/*/src/main/java` |
| A-10 | A07 / A10 是否需补真机验证 | 由 lead 决定；ADR 未列（`docs/ADR-tools-media-implementation.md:101-113`） |
| A-11 | Must 12（设为 App 背景）是否纳入 v1.0.0 | 由 lead 决定；`docs/ADR-photo-implementation.md:101`、`:119-122` |
| A-12 | 三参 `onTimeout` 是否回调 | 真机（机型 C）跑超长下载；`docs/OPEN_QUESTIONS.md:400-403` |
| A-13 | feature/tools 清单中被截断的 FOREGROUND_* 权限项 | 读 `feature/tools/src/main/AndroidManifest.xml` 全文 |
| A-14 | ADR 引用的 Q 编号与现行 OPEN_QUESTIONS 的对应 | 已发现 ADR-files（Q22/Q23/Q24）、ADR-live（Q2/Q20 起）、ADR-tools-native（Q32/Q33）、ADR-me（Q58–Q66）引用过期，需逐个复核 |
