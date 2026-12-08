# ADR：视频 Tab 下载引擎选型（v1.0.0 / M2 前期 spike）

- 状态：草案，待用户拍板
- 日期：2026-12-08（所有外部事实均在该日核实：GitHub API、Maven Central、官方文档、本地只读 clone 与已发布 AAR 产物解包）
- 范围：v1.0.0 视频 Tab 只做「解析 → 选格式 → 后台下载」，不做剪辑/增强（推 1.1）；明确不做 DRM 绕过
- 技术基线：minSdk 31 / compileSdk 37.0 / Gradle 9.7.1 + AGP 9.4.1 + Kotlin 2.4.20 / JDK 21；本机不能跑 Gradle，只能 GitHub Actions 构建
- 许可口径：与 docs/licenses-audit.md 一致（本项目根 LICENSE = GNU GPL v3.0）

## 1. 决策摘要

**结论：推荐方案 B —— Chaquopy 17.2（Python 3.13）+ 自带 yt-dlp（pip 固定版本，含 yt-dlp[default]）+ 自建 qjs（quickjs-ng）+ 自备 ffmpeg；A（youtubedl-android 0.18.1）仅作为 Chaquopy 在 CI 上与 AGP 9.4.1 / compileSdk 37 配不通时的回退，且回退时 ffmpeg 仍必须自带。**

推荐理由（按权重）：

1. **上游活跃度**：Chaquopy 2026-11-27 仍有提交、yt-dlp 2026-12-06 发布 2026.12.06；A 的 master 自 2025-11-16 停更，内置 yt-dlp 为 2025.11.12，落后约 13 个月，YouTube 解析必须依赖在线更新才可能可用。
2. **16 KB 页对齐（Android 15+ 必答项）**：实测 A 的 Python 栈 16 KB 干净（libpython.zip.so 内 126 个真实 ELF 全为 p_align=0x4000），但其 ffmpeg 模块 libffmpeg.zip.so 内 webp 家族 5 个 .so 仍是 0x1000（与上游 issue #365 完全吻合）→ **A 的 HLS 转 MP4 / 音视频合流在 16 KB 设备上会崩**。Chaquopy 运行时 16 KB 已就绪（issue #1171 于 2024-06-04 关闭）。
3. **可控的暂停/继续/取消与热更新**：进程内 CPython + yt-dlp `progress_hooks` 抛自定义异常即可中断并保留 `.part`，继续即续传；yt-dlp 与 yt-dlp-ejs 是纯 Python，运行时 `sys.path` 前置新版本即可热更新（候选 C 明确不支持应用内更新）。
4. **AGP 兼容有官方依据**：Chaquopy 17.2 官方版本表声明 AGP 7.3–9.5（17.1 上限 9.4），覆盖本项目 AGP 9.4.1；A 自身用 AGP 8.13.0 构建，但作为 AAR 消费方不受其影响。
5. **许可义务最轻**：Chaquopy MIT + yt-dlp Unlicense + qjs MIT + ffmpeg LGPL（动态链接）；A 为 GPL-3.0，与本项目 GPL-3.0 兼容但会带入上游不可审计的预编译原生运行时（issue #358 / #363）。
6. **代价（必须承认）**：B 需要自建 qjs 与 ffmpeg；A 白送 qjs + aria2c + 应用内更新 API。但 ffmpeg 两种方案都得自带，所以 B 的净增成本主要是 qjs（约 1 MB 的 NDK 构建）与一层 Python runner。

## 2. 候选方案对比表

体积均按「仅保留 arm64-v8a」估算，**均为待 CI 实测值**。

| 维度 | A) youtubedl-android 0.18.1 | A') deniscerri fork 0.19.0 | B) Chaquopy 17.2 + 自带 yt-dlp（推荐） | C) ffmpegkit-maintained/yt-dlp-android 2.0.2 | D) 其他（JVM 移植 / 外部进程 / Termux） |
| --- | --- | --- | --- | --- | --- |
| 许可 | GPL-3.0（与本项目 GPL-3.0 兼容，需保留其许可与源码可得性） | GPL-3.0（同 A） | Chaquopy MIT；yt-dlp / yt-dlp-ejs Unlicense；qjs MIT；ffmpeg LGPL（不可用 -gpl 变体除非接受 GPL 义务） | 封装 MIT；内含 yt-dlp Unlicense + Chaquopy MIT（见其 THIRD-PARTY-NOTICES.txt） | 不适用 |
| 最新版本与维护状态 | 0.18.1（2025-11-16，全部 release 标 prerelease）；master HEAD d725d5c 自 2025-11-16 无提交；117 open issues | Maven 有 0.19.0（2025-11-13）；master HEAD 9ef5517（2026-01-02）仍是 AGP 8.13.0 / 版本号 0.18.1；11 stars、0 open issues；未修 16 KB / ffmpeg | Chaquopy 17.2.0（2026-10-26，pushed 2026-11-27，MIT）；yt-dlp 2026.12.06（pushed 2026-12-06） | v2.0.2（2026-07-03 正式版）；HEAD c853e0b（2026-12-01）；3 stars、5 open issues、单维护者 | 2026-12 检索未发现成熟的 yt-dlp JVM/原生移植；外部进程方案受 Android exec 与打包限制 |
| APK 体积增量 | library ≈ 18 MB（ytdlp zipapp 3 MB + libpython/libqjs 约 15 MB）；+aria2c ≈ 6.6 MB；+ffmpeg ≈ 35 MB（**16 KB 不可用**）→ 可用组合 ≈ 18–25 MB（不含 ffmpeg） | 与 A 同构（AAR 59 MB，res/raw/ytdlp 2.94 MB，Python 3.12 栈） | Chaquopy 运行时 + stdlib（单 ABI）≈ 20–30 MB（参考 C 的 60–80 MB 双 ABI AAR）；yt-dlp/ejs/certifi 等纯 Python ≈ 5–8 MB；qjs ≈ 1 MB；ffmpeg ≈ 10–15 MB（自建最小 CLI）或 20–40 MB（ffmpeg-kit 变体）→ **合计约 45–65 MB** | AAR 60–80 MB（arm64-v8a + x86_64），单 ABI 约 30–40 MB；另需 ffmpeg | 不适用 |
| minSdk / AGP 9.4.1 / compileSdk 37 | minSdk 24（满足）；自身 AGP 8.13.0 / compileSdk 34 / Kotlin 1.7.22，作为 AAR 消费不受限；**与 compileSdk 37 的 manifest 合并未验证**；仓库内无 AGP 9 相关 issue | 同 A（AGP 8.13.0 / compileSdk 34 / minSdk 24） | Chaquopy 17.2：minSdk 24、**AGP 7.3–9.5（覆盖 9.4.1）**、Python 3.10–3.15；**官方文档未提 compileSdk 37（未验证）**；buildPython 次版本必须与 app Python 一致 | 库自身 AGP 8.7.3 / compileSdk 35 / minSdk 24 / Chaquopy 17.0.0；作为 AAR 消费同样未验证 compileSdk 37 | 不适用 |
| 内核更新方式 | 内置 `updateYoutubeDL(context, channel)`（STABLE / NIGHTLY / MASTER，走 GitHub releases/latest，按 asset 名下载后重装 ytdlp 目录） | 同 A | 构建期 `pip install("yt-dlp==<ver>")` 固定；**运行时热更新自建**：下载官方 release（zipapp/wheel）+ 同步更新 yt-dlp-ejs，sha256 校验后 `sys.path` 前置，失败回滚 | **不支持应用内更新**（README 明示：只能升库版本） | 不适用 |
| 断点续传 / 暂停继续 | 库无 pause/resume API，只有 `destroyProcessById`（取消）；续传靠 yt-dlp `--continue` + `.part`；暂停 = 杀进程后续跑（语义粗糙） | 同 A | **可控**：`progress_hooks` 内检查共享标志并抛自定义异常中断（保留 `.part`），继续 = 同输出路径续传；取消 = 抛异常 + 清理 | 封装未提供 pause/resume（API 与 A 兼容：YtDlp.init / YtDlpRequest / YtDlpResponse / DownloadProgressCallback） | 不适用 |
| HLS 转 MP4 | 依赖其 ffmpeg 模块，**16 KB 设备上崩（webp 家族 0x1000，issue #365）**；另有 #369（缺 libc++_shared.so） | 同 A（未修） | 需自带 ffmpeg：① CI 用 NDK 自建最小 CLI（仅 mux/remux，16 KB 对齐）→ 传 `--ffmpeg-location`；② 或 ffmpeg-kit-maintained LGPL AAR（16 KB 对齐、SDK 35）→ yt-dlp 只下载（`--hls-prefer-native` / 分开下音视频），Kotlin 侧 `FFmpegKit.execute` 做 remux/merge | 无 ffmpeg，需自行搭配（其 README 推荐同作者的 ffmpeg-kit 维护分支） | 不适用 |
| 播放列表 | yt-dlp 原生支持（`--flat-playlist` / `--playlist-items`），A 透传参数 | 同 A | 同（直接控制 yt-dlp 参数，`extract_flat` 解析后选集） | 同 | 不适用 |
| 字幕 / 封面 | yt-dlp 原生（`--write-subs` / `--write-thumbnail`）；嵌入容器需 ffmpeg（受 16 KB 问题影响） | 同 A | 同；嵌入需自带 ffmpeg；建议 v1.0.0 只作为独立文件下载 | 同 | 不适用 |
| Cookie | 传 `--cookies <file>`（Netscape 格式）；加密存储需自建 | 同 A | 同（自建加密 + Netscape 文件）；无 curl_cffi 时 Cookie 是绕过部分站点风控的主要手段 | README 提供 cookie 变通方案；免费版无 curl-cffi | 不适用 |
| 风险 | 上游停更、内置 yt-dlp 落后 13 个月、ffmpeg 16 KB 崩、#344/#335（Android 16 存储权限）、#371（libqjs.so 加载慢）、#326（无 curl-cffi）、#358/#363（预编译原生运行时来源不可审计）、#360/#361（Python 3.14 + curl_cffi PR 未合并） | 与 A 同源且社区更小 | 需自建 qjs 与 ffmpeg；curl_cffi 无预编译包；compileSdk 37 未验证；CI 构建时长与体积增加；热更新需自建校验与回滚 | 与 B 同源风险（Chaquopy）＋不支持热更新＋单维护者＋Pro 付费墙（curl-cffi $24 / $62） | 不可行 / 成本过高 |

补充说明：

- A 与 A' 的 Python 栈实测：`jni/arm64-v8a/libpython.so`、`libqjs.so` 的 p_align=0x4000；`libpython.zip.so` 内 126 个真实 ELF 全部 0x4000（另有 22 个符号链接），无 4 KB 库。
- A 的 ffmpeg 模块实测：外层 `libffmpeg.so` / `libffprobe.so` 为 0x4000；`libffmpeg.zip.so` 内 85 个真实 ELF 中 80 个 0x4000、**5 个 0x1000**（`usr/lib/libwebp.so`、`libwebpdecoder.so`、`libwebpdemux.so`、`libwebpmux.so`、`libsharpyuv.so`）。
- C 本质是 B 的现成封装（v2.0.0 起由 youtubedl-android 换成 Chaquopy + Python 3.13），因此 B 的运行时风险 C 同样承担，且 C 少了热更新能力。
- yt-dlp 侧硬约束（两种方案都适用）：YouTube 解析需要 **外部 JS 运行时**（`--js-runtimes`，支持 deno / node / quickjs / bun，quickjs 最低 2025-4-26 或 quickjs-ng 0.12.0，以子进程 + 临时文件方式运行）与 **yt-dlp-ejs**（`default` extra 钉死 `yt-dlp-ejs==0.9.0`）。

## 3. 关键风险与未验证项

| # | 风险 / 未验证项 | 影响 | 验证方式 |
| --- | --- | --- | --- |
| R1 | Chaquopy 17.2 × compileSdk 37 / AGP 9.4.1 / Kotlin 2.4.20 / JDK 21 未验证（官方只声明 AGP 7.3–9.5，未提 compileSdk 37） | 阻塞级：配不通则整个方案 B 失效 | V1 |
| R2 | 自建 qjs：需 quickjs-ng ≥ 0.12.0，NDK 构建 + 16 KB 对齐；作为 `libqjs.so` 放 jniLibs，用 `nativeLibraryDir` 路径传 `--js-runtimes quickjs:<path>`；yt-dlp 以子进程 + 临时文件运行，需可执行权限与可写 TMPDIR | YouTube 解析不可用 | V2 / V4 |
| R3 | ffmpeg 形态：yt-dlp 的 `--ffmpeg-location` 需要**可执行文件**，而 ffmpeg-kit-maintained 只提供 Java API（FFmpegKit.execute） | HLS 转 MP4 / 音视频合流不可用 | V5 / V7 |
| R4 | curl_cffi 不可用：Chaquopy 原生包仓库无 curl-cffi（A 上游 #326 也未加），自建需编译 libcurl + cffi，成本高 | 部分站点 impersonation 失败；YouTube 现状未知 | V4 |
| R5 | 热更新与钉死依赖：`yt-dlp[default]` 要求 `yt-dlp-ejs==0.9.0`、`certifi>=2026.10.19`；热更新 yt-dlp 时必须同步更新 ejs，否则 YouTube 解析失败 | 更新后解析静默失败 | V11 |
| R6 | 进程内 Python 在前台服务中的表现：GIL 与并发下载、长时间运行内存、进程被系统回收后的恢复；Android 15/16 前台服务类型与 POST_NOTIFICATIONS | 下载中断 / ANR / 无法恢复 | V10 |
| R7 | ABI 只留 arm64-v8a：Chaquopy Python 3.12+ 仅 64 位，arm64-only 技术可行；但 x86_64 模拟器将无法本地验证，CI 需要 arm64 设备 | 本地/CI 验证路径受限 | V3 |
| R8 | 存储：Android 16 存储权限（A 上游 #344 / #335） | 下载失败 / 无法导出 | V5 |
| R9 | CI 构建时长：Chaquopy 运行时下载 + pip 安装（需网络与缓存）+（可选）qjs / ffmpeg 构建 | CI 超时或变慢 | V12 |
| R10 | 体积：预估单 ABI +45–65 MB（待实测） | 超出体积预算 | V12 |
| R11 | 许可义务：MIT / Unlicense 需保留版权与许可全文；ffmpeg LGPL 需动态链接 + 保留许可、不可用 -gpl 变体；若回退 A 则整体 GPL-3.0 且需保留其许可；A 的预编译原生运行时来源不可审计（#358 / #363） | 合规风险 | 落地时补 docs/PROVENANCE.md 与应用内开源许可页 |
| R12 | YouTube 2026-12 实际解析可用性（qjs + ejs + 无 curl_cffi）未验证 | 核心功能风险 | V4 |

## 4. 落地验证清单（CI 上要跑通的最小验证）

统一前提：workflow 里 `actions/setup-java@v4`（temurin 21）+ `actions/setup-python@v5`（3.13，buildPython 次版本必须与 app Python 一致）+ Gradle 缓存；所有 `.so` 产物在入库前做 16 KB 校验。

- **V1 构建打通（最高优先级，1 天内出结论）**
  - 命令：`./gradlew :app:assembleDebug --stacktrace`
  - 断言：APK 内存在 `lib/arm64-v8a/libpython3.13.so`；Chaquopy 生成的 Python 资源（`assets/chaquopy` 或等价目录）存在；`pip` 块安装的 `yt_dlp` / `yt_dlp_ejs` 可被 `importlib.util.find_spec` 找到。
  - 若失败：记录失败点（AGP 9.4.1 插件解析 / compileSdk 37 / manifest 合并 / extractNativeLibs），并触发 A 回退评估。
- **V2 16 KB 全量校验（脚本要点）**
  - 遍历 APK/AAB 内所有 `.so`（含 `*.zip.so` 内嵌条目，排除符号链接），解析 ELF program header 的 `p_align`，断言 `>= 0x4000`；对自建 qjs / ffmpeg 同样执行。
  - 伪代码：`for so in apk: if so.endswith('.so'): assert max(p_align of PT_LOAD) >= 0x4000`；内嵌 zip 需先 `zipfile` 展开再判。
- **V3 16 KB 设备冒烟（Gradle Managed Device）**
  - 配置要点：`testOptions.managedDevices.devices { pixel8(ManagedVirtualDevice) { require64Bit = true; pageSize = PageSize.PAGE_SIZE_16KB } }`（AGP 8.5+ 支持 `pageSize`），跑 `./gradlew pixel8DebugAndroidTest`。
  - 若 CI 无 arm64 能力：改用 Firebase Test Lab 或 GitHub arm64 runner（`ubuntu-24.04-arm`）。
- **V4 解析冒烟（YouTube）**
  - Python 侧：`YoutubeDL({'quiet': True, 'no_warnings': True, 'js_runtimes': {'quickjs': {'path': <nativeLibraryDir>/libqjs.so}}}).extract_info(url, download=False)`
  - 断言：`info['formats']` 非空；同时存在 `vcodec != 'none' and acodec == 'none'`（纯视频）与 `acodec != 'none' and vcodec == 'none'`（纯音频）；日志中不出现 `JS runtime`、`Sign in to confirm you're not a bot`、`yt-dlp-ejs` 相关错误。
- **V5 下载冒烟**
  - 两次：① 仅音频（`format='bestaudio'`）；② 1080p 合流（`format='bestvideo[height<=1080]+bestaudio/best'`，需 ffmpeg）。
  - 断言：文件存在且大小 > 0；用自带 `ffprobe`（或 `FFmpegKit` 的 `getMediaInformation`）校验容器与时长；`progress_hooks` 回调次数 > 0 且 `downloaded_bytes` 单调递增。
- **V6 暂停 / 继续 / 取消**
  - 暂停：`progress_hooks` 中读取共享标志，命中则 `raise DownloadPaused()`；断言 `.part` 保留、任务状态为 Paused。
  - 继续：同 `outtmpl` 重新执行（yt-dlp 默认 `--continue`）；断言最终文件字节数与一次性下载一致（可用 `sha256` 对比）。
  - 取消：断言 `.part` 与临时文件被清理，状态为 Cancelled。
- **V7 HLS 转 MP4**
  - 取一个 m3u8 测试源 → 断言输出为 `.mp4` 且存在 `moov` box（`ffprobe` / 读取前 32 MB 查 `moov`）。
- **V8 播放列表选集**
  - `extract_flat=True` 解析出 N 条目 → 断言 N > 1；按 `--playlist-items 1,3` 下载，断言只产出 2 个文件。
- **V9 失败自动换格式**
  - 人为指定不存在的 `format_id` → 断言任务按候选链回退到下一个格式并成功；记录重试次数上限（建议 3）。
- **V10 前台服务与恢复**
  - API 36 设备：声明前台服务类型（下载建议 `dataSync`）+ `POST_NOTIFICATIONS` 运行时权限；断言通知进度更新；`am force-stop` 后重启，任务从历史记录恢复为可继续状态。
- **V11 内核热更新**
  - 下载 yt-dlp release 资产 + 对应 `yt-dlp-ejs`，校验 sha256（GitHub release asset digest 或自建 manifest），解压到 `noBackupFilesDir/ytdlp/<version>/`，`sys.path.insert(0, ...)` 后重新 import。
  - 断言：`yt_dlp.version.__version__` 变为目标版本；故意写入损坏包时回滚到内置版本且不崩溃。
- **V12 体积与 CI 时长**
  - 记录 `app-debug.apk` / AAB 大小（分 ABI）、`assembleDebug` 墙钟时长（含 pip 与 Chaquopy 运行时下载）、缓存命中率；目标 CI < 15 min。

## 5. 集成方式要点（推荐方案 B）

### 5.1 依赖与构建配置

- 插件：`com.chaquo.python` version `17.2.0`（Maven Central：`com.chaquo.python:com.chaquo.python.gradle.plugin`）。**Chaquopy 插件只能应用在一个模块**（建议 `:app`，或独立 `:video-engine` 模块但需该模块承载 Python 资源）。
- 仓库：`google()` + `mavenCentral()` + `maven { url = uri("https://chaquo.com/pypi-13.1/") }`（Chaquopy 原生包仓库，Maven 布局，**不是** PEP503 `/simple/`）。
- ABI：`android.defaultConfig.ndk.abiFilters += "arm64-v8a"`（可选 `x86_64` 仅用于模拟器）。
- Python 配置要点（`chaquopy { defaultConfig { ... } }`）：
  - `version = "3.13"`（3.12+ 仅 64 位 ABI）。
  - `pip { install("yt-dlp==2026.12.06") }`；若 extras 语法在 Chaquopy 的 pip 块中不被支持，则逐条安装：`yt-dlp-ejs==0.9.0`、`certifi>=2026.10.19`、`mutagen`、`pycryptodomex`、`brotli`、`websockets>=13.0`、`requests`、`urllib3`（brotli / pycryptodomex / cffi 在 Chaquopy 原生仓库有预编译包；其余为纯 Python，走 PyPI）。
  - `buildPython`：CI 用 `actions/setup-python` 提供 3.13（次版本必须一致）。
- 自有 Python 源码：`app/src/main/python/ytdlp_runner.py`（Chaquopy 会预编译为 pyc）。
- qjs：`app/src/main/jniLibs/arm64-v8a/libqjs.so`（CI 用 NDK 构建 quickjs-ng，链接参数加 `-Wl,-z,max-page-size=16384`）。
- ffmpeg（二选一）：
  - ① 自建最小 CLI：`libffmpeg.so` / `libffprobe.so` 放 jniLibs（仅 mux/remux、无编码器、16 KB 对齐、LGPL 配置），调用时传 `--ffmpeg-location <nativeLibraryDir>`。
  - ② ffmpeg-kit-maintained LGPL 变体 AAR（16 KB 对齐、SDK 35、arm64-v8a + x86_64）：yt-dlp 只负责下载（`--hls-prefer-native`；音视频分开下载），Kotlin 侧用 `FFmpegKit.execute("-i v.mp4 -i a.m4a -c copy out.mp4")` 之类做合流 / remux。坐标需在 CI 上复核（其 README 提到 8.1 LTS 与 group-ID 迁移）。
- 打包：确认 `android:extractNativeLibs` 取值（A 的 README 要求 `true`；Chaquopy 需在 V1 验证默认值下能否直接从 APK 加载 `libpython`）。

### 5.2 初始化

- 首次进入视频 Tab（或 `Application` 启动）时：`Python.start(AndroidPlatform(context))`（若视频 Tab 不常用，建议延迟启动以缩短冷启动）。
- 取模块：`Python.getInstance().getModule("ytdlp_runner")`，通过 `callAttr("extract_info", url, optsJson)` / `callAttr("download", taskJson, callback)` 调用；参数用 JSON 字符串传递避免 PyObject 生命周期问题。

### 5.3 后台服务里如何调用

- 下载跑在前台服务（Android 14+ 需声明 `foregroundServiceType`，下载建议 `dataSync`）+ 通知进度；每个任务一个 yt-dlp `YoutubeDL` 实例，运行在专用线程/协程调度器上（Python 侧阻塞调用，Java 侧不要在主线程等待）。
- Python 侧要点：
  - `progress_hooks`：上报 `downloaded_bytes` / `total_bytes` / `speed` / `eta`，并检查共享取消/暂停标志，命中则抛自定义异常（yt-dlp 会保留 `.part`）。
  - `postprocessor_hooks`：上报合流 / 转封装阶段状态。
  - 固定输出模板与 `.part` 路径，保证「继续」时命中同一路径（yt-dlp 默认 `--continue`）。
  - 传入 `js_runtimes={'quickjs': {'path': '<nativeLibraryDir>/libqjs.so'}}`、`ffmpeg_location`、`cookies`、`paths`（输出到 app-specific 目录，避免 Android 16 存储权限问题）。
- Java 侧要点：把任务状态持久化（Room），服务被回收后重启时把未完成任务恢复为「可继续」。

### 5.4 错误如何映射到 UI 状态

- 状态机：`Queued → Running(progress, speed, eta) → Paused / Completed / Failed(reason) / Cancelled`。
- Python 侧把异常归一化为「错误码 + 原始文本」，Java 侧映射：
  - 网络类（超时 / 连接重置 / 5xx）→ `Failed(retryable)`，自动重试或换格式；
  - 解析类（`Unable to extract`、`Unsupported URL`、`Sign in to confirm you're not a bot`）→ `Failed(need_kernel_update)`，提示并触发热更新后重试；
  - 需要登录 / Cookie 缺失 → `Failed(need_cookie)`，引导到 Cookie 管理；
  - JS 运行时类（`JS runtime`、`yt-dlp-ejs` 缺失或版本不匹配）→ `Failed(need_runtime)`，提示检查 qjs / ejs；
  - ffmpeg 类（合流 / 转封装失败）→ `Failed(mux_error)`，降级为「仅下载不合并」或换格式；
  - 磁盘满 / 权限 / 存储 → `Failed(storage)`；
  - 用户主动暂停 / 取消 → `Paused` / `Cancelled`（不走失败分支）。
- 「失败自动换格式」：维护候选格式链（建议 3 个：用户所选 → 同高度次选 → `best`），逐个尝试并记录失败原因。

### 5.5 内核热更新（Should）

- 下载官方 release 资产（yt-dlp zipapp / wheel）+ 对应 `yt-dlp-ejs`，校验 sha256（GitHub release asset digest 或自建 manifest），解压到 `noBackupFilesDir/ytdlp/<version>/`。
- Python 侧 `sys.path.insert(0, <dir>)` 并重新 import；失败立即回滚到内置版本。
- 必须同步更新 ejs（`yt-dlp[default]` 钉死 `yt-dlp-ejs==0.9.0`），否则热更新后 YouTube 解析会静默失败。

### 5.6 许可与署名

- 把 Chaquopy（MIT）、yt-dlp / yt-dlp-ejs（Unlicense）、certifi、qjs（MIT）、ffmpeg（LGPL，动态链接）的许可文本落到 `docs/PROVENANCE.md` 与应用内「关于 / 开源许可」页，口径与 `docs/licenses-audit.md` 一致。

## 6. 待确认问题（请用户拍板）

1. **是否接受自建 qjs + 自备 ffmpeg 的 CI 成本**（多两个构建步骤，CI 时长预计 +5–10 min）？若不接受，v1.0.0 是否接受降级：不做音视频合流（只下单一 progressive 格式）、HLS 先落 `.ts` 不转 MP4？
2. **ffmpeg 路线**：① CI 自建最小 ffmpeg CLI（yt-dlp 原生合流 / 转封装，代码最少，需 NDK 构建）；② ffmpeg-kit-maintained LGPL AAR + Kotlin 侧 remux/merge（无需 NDK 构建，但需自写合并与状态逻辑）？
3. **ABI 策略**：是否只保留 `arm64-v8a`（放弃 x86_64 模拟器与 32 位设备）？若保留 x86_64，体积预计再 +约 30 MB。
4. **体积预算上限**？当前预估单 ABI +45–65 MB（待 CI 实测）。
5. **是否需要 curl_cffi（TLS 指纹 impersonation）**？YouTube 目前不强制，但部分站点需要；Chaquopy 无预编译包，自建成本高。
6. **内核在线更新**：是否允许运行时从 GitHub 下载 yt-dlp / yt-dlp-ejs 并热替换（需网络、sha256 校验、回滚）？更新通道选 stable 还是 nightly？
7. **Cookie**：是否需要登录态下载（YouTube 会员 / 年龄限制内容）？若需要，加密存储方案与导入 / 导出方式（浏览器导出的 Netscape cookies）？
8. **字幕 / 封面**：v1.0.0 仅作为独立文件下载（不嵌入容器）是否可接受？
9. **暂停 / 继续语义**：暂停 = 中断并保留 `.part`，继续 = 续传（不保证分段精确）是否接受？
10. **失败自动换格式策略**：重试次数上限（建议 3）与候选顺序（按 `format_id` 列表还是按分辨率降序）？
11. **内置播放器**：完成后打开的播放器选型（例如 Media3 ExoPlayer）是否已有 ADR？若无，是否纳入 M2 范围？
12. **回退授权**：若 Chaquopy 在 CI 上与 AGP 9.4.1 / compileSdk 37 不兼容，是否授权回退到 A（GPL-3.0，自带 qjs / aria2c / 应用内更新 API，但 ffmpeg 必须自带且上游自 2025-11 停更）？

## 附：证据索引（只列仓库 URL + 文件路径 + commit hash，未复制任何第三方源码）

- youtubedl-android：https://github.com/yausername/youtubedl-android @ `d725d5c`（master，2025-11-16）
  - `library/src/main/java/com/yausername/youtubedl_android/YoutubeDL.kt`（第 199 行注入 `--js-runtimes quickjs:<path>`，第 316 行 `quickJsBinName = "libqjs.so"`）
  - `library/src/main/java/com/yausername/youtubedl_android/YoutubeDLUpdater.kt`（第 18–22 行动态 releases/latest，第 83–92 行按 asset 名下载）
  - `library/src/main/jniLibs/arm64-v8a/libpython.zip.so`（126 个真实 ELF 全 0x4000）
  - `ffmpeg/src/main/jniLibs/arm64-v8a/libffmpeg.zip.so`（5 个 webp 家族 .so 为 0x1000）
  - issues：#365（16 KB / libwebp）、#350、#369（缺 libc++_shared.so）、#371（libqjs.so 加载慢）、#344 / #335（Android 16 存储权限）、#326（curl-cffi）、#358 / #363（预编译原生运行时来源）、#360 / #361（Python 3.14 + curl_cffi PR，未进 master）
  - Maven Central：`io.github.junkfood02.youtubedl-android:library:0.18.1`（另有 `:ffmpeg`、`:aria2c`）
- deniscerri fork：https://github.com/deniscerri/youtubedl-android @ `9ef5517`（2026-01-02）；Maven Central `io.github.deniscerri.youtubedl-android:library:0.19.0`
- Chaquopy：https://github.com/chaquo/chaquopy （master，17.2.0，MIT，pushed 2026-11-27）
  - 版本表：https://chaquo.com/chaquopy/doc/current/versions.html
  - Android 配置文档：https://chaquo.com/chaquopy/doc/current/android.html
  - 原生包仓库：https://chaquo.com/pypi-13.1/
  - issues：#1171（16 KB 支持，closed 2024-06-04）、#1456、#1448、#1462
- yt-dlp：https://github.com/yt-dlp/yt-dlp @ `8a9aca7067428e6f51179854f51da86d2c8dfab9`（2026-12-06，`__version__ = '2026.12.06'`）
  - `pyproject.toml`（`optional-dependencies.default` 含 `yt-dlp-ejs==0.9.0`、`certifi>=2026.10.19` 等；`curl-cffi`、`deno` 为独立 extra）
  - `yt_dlp/extractor/youtube/jsc/_builtin/quickjs.py`（quickjs / quickjs-ng 最低版本，子进程 + 临时文件）
  - `yt_dlp/extractor/youtube/jsc/_builtin/ejs.py`、`yt_dlp/options.py`（第 472 行运行时优先级 deno > node > quickjs > bun）
- ffmpegkit-maintained/yt-dlp-android：https://github.com/ffmpegkit-maintained/yt-dlp-android @ `c853e0bac5aada2c0f28411a412d21a907d23f61`（2026-12-01，v2.0.2，MIT）
  - `README.md`、`library/build.gradle`（compileSdk 35 / minSdk 24 / Chaquopy 17.0.0）、`THIRD-PARTY-NOTICES.txt`、`settings.gradle`
  - Maven Central：`dev.ffmpegkit-maintained:yt-dlp-android:2.0.2`
- ffmpeg-kit 维护分支：https://github.com/ffmpegkit-maintained/ffmpeg-kit （main 分支 README：LGPL-3.0、SDK 35、16 KB 对齐、arm64-v8a + x86_64；仅 Java API，无 ffmpeg 可执行文件）
- 本次调研的本地只读产物（未纳入仓库）：`/tmp/adr/` 下的 clone、AAR 与校验脚本
