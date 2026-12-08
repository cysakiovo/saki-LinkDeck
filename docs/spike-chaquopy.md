# Chaquopy V1 spike 报告（视频引擎选型最高风险验证项）

- 日期：2026-12-08（UTC）
- 分支：`spike/chaquopy`（从 `probe/kit-toolchain` 拉出；worktree `/root/app开发/spike-chaquopy`）
- 结论：**V1 通过** —— Chaquopy 17.2.0 + Python 3.13 + yt-dlp 2026.12.06 在本项目工具链上由 GitHub Actions 构建成功，**无需降级**。
- 本文件为验证记录，未 `git add`；spike 分支未合入任何主线分支。

## 1. 结论

Chaquopy 17.2.0 与 AGP 9.4.1 / Gradle 9.7.1 / Kotlin 2.4.20 / JDK 21 / compileSdk 37.0 / minSdk 31 完全兼容，pip 能装 yt-dlp 并打进 APK；代价是 debug APK **+17.01 MB**（仅 arm64-v8a），全部 67 个 .so 的 PT_LOAD p_align ≥ 0x4000（16 KB 页就绪）。不需要换 Chaquopy 版本，也不需要降 compileSdk。

## 2. 验证范围与做法

接入清单（全部在 `spike/chaquopy`）：

| 文件 | 改动 |
| --- | --- |
| `settings.gradle.kts` | `dependencyResolutionManagement.repositories` 加 `maven("https://chaquo.com/pypi-13.1/")` |
| `build.gradle.kts`（根） | plugins 加 `id("com.chaquo.python") version "17.2.0" apply false` |
| `app/build.gradle.kts` | plugins 加 `id("com.chaquo.python")`；顶层 `chaquopy { defaultConfig { version = "3.13"; buildPython("python3.13"); pip { install("yt-dlp==2026.12.06"); install("yt-dlp-ejs==0.9.0") } } }`；`defaultConfig` 加 `ndk { abiFilters += listOf("arm64-v8a") }` |
| `app/src/main/python/spike_probe.py`（新增） | `probe()` 返回 Python 版本 / yt_dlp 版本 / 逐个 import 结果字符串 |
| `app/src/main/java/com/example/kernelsustyleuikit/ChaquopySpike.kt`（新增） | `Python.start(AndroidPlatform(appContext))` + `getModule("spike_probe").callAttr("probe")`，结果 `Log.i`，异常不外抛 |
| `TemplateApplication.kt` | `onCreate` 里（`templateApp = this` 之后、`isUserUnlocked` 早退之前）调一次 `ChaquopySpike.run(this)` |
| `.github/workflows/build.yml` | 拆成 `baseline`（checkout `probe/kit-toolchain` 构建无 Chaquopy 的对照 APK）+ `apk`（setup-python 3.13 → 构建 → 下载 baseline → 跑 `.github/spike_analyze.py` → 上传 APK → 把报告 commit 回分支，message 带 `[skip ci]`）；顶层 `permissions: contents: write` |
| `.github/spike_analyze.py`（新增） | APK 条目差分、ABI 列表、全部 .so（含 .imy/.zip 嵌套）ELF PT_LOAD 最大 p_align 审计、dist-info 版本读取、容器成员明细、构建日志 Chaquopy/pip 行提取、失败时 FAILURE 段摘录 |

为什么把报告 commit 回分支：未认证 GitHub API 下载 Actions 日志/产物需要 admin（403 `Must have admin rights to Repository.`），且未认证 API 有 60 次/小时限流；用 GITHUB_TOKEN 回写 + `raw.githubusercontent.com` 读取可以无鉴权拿到结论，`[skip ci]` 不会触发新 run（已验证）。

## 3. CI 证据

- 代码 commit：`c05d7f0`（接入）、`c39f62f`（分析脚本增强）；CI 回写报告 commit：`22cc9f3`（run 1）、`d1be5f1`（run 2）。
- run 1（Actions run id `47985773321`，head `c05d7f0`）Gradle 结论 **BUILD SUCCESSFUL**；run 2（head `c39f62f`）同样 **BUILD SUCCESSFUL**。
- 构建日志关键行（run 2 报告摘录）：

```text
> Task :app:installDebugPythonRequirements
Chaquopy: Installing for arm64-v8a
Looking in indexes: https://pypi.org/simple, https://chaquo.com/pypi-13.1
Collecting yt-dlp==2026.12.06
Collecting yt-dlp-ejs==0.9.0
Successfully installed yt-dlp-2026.12.6 yt-dlp-ejs-0.9.0
> Task :app:generateDebugPythonRequirementsAssets
Unable to strip the following libraries, packaging them as they are: libchaquopy_java.so,
libcrypto_chaquopy.so, libcrypto_python.so, libpython3.13.so, libpython3.so,
libsqlite3_chaquopy.so, libsqlite3_python.so, libssl_chaquopy.so, libssl_python.so.
```

- 耗时：run 1（冷 Gradle 缓存，baseline + apk + 分析串行）04:20:19 → 04:26:04 UTC ≈ **5 分 45 秒**；run 2（缓存命中）≈ **2 分 45 秒**。pip 安装走 pypi.org，CI 需联网。
- 报告（可无鉴权读取）：https://raw.githubusercontent.com/cysakiovo/saki-LinkDeck/spike/chaquopy/spike-report/spike-report.md

## 4. 产物分析（run 2 报告，权威数字）

| 项 | 值 |
| --- | --- |
| spike APK | `app/build/outputs/apk/debug/KernelSUStyleUIKit_v0.1.2_102-debug.apk`，41,702,635 bytes（39.77 MB） |
| 基线 APK（`probe/kit-toolchain`，无 Chaquopy） | 23,863,836 bytes（22.76 MB） |
| 原始差值 | +17,838,799 bytes（**+17.01 MB**） |
| 仅 spike 存在条目（压缩后合计） | 17,821,564 bytes（17.00 MB） |
| 仅基线存在条目 | 0 bytes（基线本身只有 arm64-v8a，abiFilters 未删掉任何东西） |
| Chaquopy 净增量 | ≈ **17.01 MB**（debug、未 strip） |
| Chaquopy 相关条目 | 25 个，压缩后 17,816,549 bytes（16.99 MB），未压缩 26,328,213 bytes（25.11 MB） |
| `lib/` 下 ABI | 仅 **arm64-v8a** |
| 检查 .so 数（含 .imy/.zip 嵌套） | 67 |
| PT_LOAD p_align | 全部 ≥ 0x4000 → **16 KB 页就绪**（静态校验） |

仅 spike 存在的主要条目（压缩后字节）：

```text
5713049  assets/chaquopy/requirements-common.imy      # yt-dlp + yt-dlp-ejs（.pyc）
4334436  assets/chaquopy/stdlib-common.imy            # Python 3.13 标准库 .pyc（529 成员）
1889254  lib/arm64-v8a/libpython3.13.so               # 未压缩 5,419,800
1814215  lib/arm64-v8a/libcrypto_python.so            # 未压缩 4,544,368
1440117  assets/chaquopy/stdlib-arm64-v8a.imy         # 46 个原生扩展
 672346  lib/arm64-v8a/libsqlite3_python.so
 604329  assets/chaquopy/bootstrap.imy                # 129 成员（java / pkg_resources / setuptools-68.2.2）
 438535  lib/arm64-v8a/libssl_python.so
 350623  assets/chaquopy/bootstrap-native/arm64-v8a/java/chaquopy.so
 137047  assets/chaquopy/cacert.pem                   # Chaquopy 自带 CA 证书
```

## 5. 打包内容确认

- yt-dlp：dist-info 版本 **2026.12.06**（`assets/chaquopy/requirements-common.imy!yt_dlp-2026.12.6.dist-info/METADATA`）。
- yt-dlp-ejs：dist-info 版本 **0.9.0**。
- `requirements-common.imy`：1085 个成员，其中 1048 个 .pyc，顶层目录只有 4 个：`yt_dlp`、`yt_dlp-2026.12.6.dist-info`、`yt_dlp_ejs`、`yt_dlp_ejs-0.9.0.dist-info`。
- `app.imy`：1 个成员 = `spike_probe.pyc` → 自带 Python 入口已进包。
- `requirements-arm64-v8a.imy`：0 成员 → 两个 requirement 都是纯 Python wheel，无原生扩展。
- **yt-dlp 的可选依赖全部未打包**：certifi / brotli / mutagen / pycryptodomex / requests / urllib3 / websockets / curl-cffi 都不在 APK 里（它们在 yt-dlp 的 extras 里，裸 `pip install` 不拉）。
  - 影响：mutagen 缺失 → 不能往文件里写封面/元数据；pycryptodomex 缺失 → AES 加密的 HLS/DASH 流解密会失败；brotli 缺失 → 部分站点压缩响应回落；websockets 缺失 → 个别站点不可用；curl-cffi 缺失 → 无法 impersonate（部分站点 403）。Chaquopy 自带 `cacert.pem`，可替代 certifi。
  - 处理：v1 落地时在 `chaquopy.pip` 里显式 install 除 curl-cffi 外的上述包（纯 Python，Chaquopy 仓库有）；curl-cffi 需要原生 wheel，Chaquopy 官方仓库确认没有 → 只能放弃或自行构建，属已知缺口。
- **外部 JS 运行时未包含**：yt-dlp 2026.12.06 的 YouTube 提取需要外部 JS 运行时（quickjs-ng / deno）配合 yt-dlp-ejs；ejs 已打包，运行时需自建（ADR 已列）。本次未验证，是 V2 的关键路径。

## 6. 风险与未验证项

1. **运行时未验证**：CI 无设备，`Python.start` + `import yt_dlp` + 真实解析 YouTube 都没在真机/模拟器跑过；本报告只覆盖构建与打包。
2. **体积是 debug 数字**：构建日志有 9 个库未 strip 的警告；release（R8 + strip + 资源压缩）预计明显更小，但未实测。
3. **16 KB 只做了静态校验**：p_align 全部 ≥ 0x4000，且当前 packaging 为 `jniLibs { useLegacyPackaging = true }`（.so 压缩、安装时解压），不依赖 APK 内 16 KB zip 对齐；仍需 Android 15/16 的 16 KB 设备实测加载。
4. **只留 arm64-v8a**：x86_64 模拟器跑不了，开发期需 arm64 模拟器或真机；ABI 收窄本次未带来体积收益（基线本来就只有 arm64-v8a）。
5. **buildPython 与 CI Python 次版本必须一致**：本次 `setup-python 3.13` + `buildPython("python3.13")` 通过；升级 Python 次版本时两处要同步。
6. **Chaquopy 插件只能挂一个模块**，并会改写该模块的打包流程；与 lsplugin.apksign、kotlin-parcelize 共存已验证通过，后续引入其他打包插件需回归。
7. **yt-dlp 内核更新方式变了**：Chaquopy 的 pip 依赖是构建期钉死的，不能像 youtubedl-android 那样运行期热更 yt-dlp；要么发版更新，要么自研「下载新 wheel 到私有目录 + `sys.path` 注入」的在线更新（Should 项，需评估）。
8. **pip 走 pypi.org**：CI 需联网，偶发失败需重试或加缓存。

## 7. ffmpeg 路线建议

不建议引入 youtubedl-android 的 ffmpeg 模块：其 `libffmpeg.zip.so` 内 webp 家族 .so 的 p_align = 0x1000（16 KB 设备会崩，上游 issue #365 未修），且预编译原生运行时来源不可审计（issue #363 / #358）。许可本身不构成阻塞（项目根 LICENSE 为 GPL-3.0，与之一致）。建议按顺序在 V2 验证：

1. **优先评估零 ffmpeg 方案**：让 yt-dlp 只负责解析与下载（分轨时分别下 video-only / audio-only，不让 yt-dlp 调 ffmpeg 合并），合并与 HLS→MP4 封装交给 Media3 Transformer（纯 Kotlin，无 native 体积、无 16 KB 风险）。若能满足 v1.0.0 的「HLS 转 MP4 + 分轨合并 + 字幕/封面另存」，可直接去掉 ffmpeg。
2. **若必须用 ffmpeg**：自建精简 ffmpeg（NDK 交叉编译 arm64-v8a，只留 h264/aac/mp4/hls/ts 相关 demuxer/muxer/编码器，`--enable-small`，禁用 GPL 组件），体积目标 ≤ 8 MB，可执行文件放 `nativeLibraryDir` 或 assets 解压后通过 `--ffmpeg-location` 传给 yt-dlp；必须自检 p_align ≥ 0x4000，并把 16 KB 审计固化进 CI（本次 `.github/spike_analyze.py` 可直接复用）。

## 8. 后续（建议的 V2 最小清单）

1. 真机/模拟器跑通 `Python.start` → `import yt_dlp` → 对一个 YouTube 链接 `yt_dlp.YoutubeDL().extract_info(url, download=False)`，确认能出格式列表。
2. 显式补装 certifi / brotli / mutagen / pycryptodomex / urllib3 / websockets，测 HLS AES 流与封面写入。
3. 自建 quickjs-ng，验证 `--js-runtimes quickjs`（或等价配置）下的 YouTube 解析。
4. 决定 ffmpeg 路线（第 7 节 1 或 2），并把 16 KB 审计步骤固化进 CI。
5. 评估 yt-dlp 在线更新方案（Should 项）。

## 9. 证据索引

- 分支与 commit：`spike/chaquopy` @ `c05d7f0`（接入）、`c39f62f`（分析脚本）、`22cc9f3` / `d1be5f1`（CI 回写报告）
- CI 报告：https://raw.githubusercontent.com/cysakiovo/saki-LinkDeck/spike/chaquopy/spike-report/spike-report.md
- Actions run（run 1）：https://github.com/cysakiovo/saki-LinkDeck/actions/runs/47985773321
- 本地报告副本：`/tmp/adr/spike-report.md`（run 1）、`/tmp/adr/spike-report2.md`（run 2）
- worktree：`/root/app开发/spike-chaquopy`（未合入任何主线分支；本地落后 origin 一个报告 commit）
- 选型依据：`docs/ADR-video-engine.md`
- Chaquopy 文档：https://chaquo.com/chaquopy/doc/current/android.html
- Chaquopy 仓库：https://github.com/chaquo/chaquopy（17.2.0，2026-10-26）

