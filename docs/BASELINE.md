# 基线（BASELINE）

M0 可量化基线，供后续里程碑（M1–M6）对比。采集日期：2026-12-08。

## 1. Debug APK 体积

| 阶段 | commit | CI run | APK 路径 | 字节数 | MiB |
| --- | --- | --- | --- | --- | --- |
| 阶段 1 单模块 | `164bdee6294e23dd1f6677b667d2541a1a7b7ed8` | 47985503365 | `out/phase1/saki-LinkDeck_v1.0.0_1-debug.apk` | 23,886,583 | 22.78 |
| 阶段 2 模块化 | `b4a7db1378a8cad96223ec65a20baa704cfd5e0b` | 47989703383 | `out/phase2/saki-LinkDeck_v1.0.0_1-debug.apk` | 23,837,916 | 22.73 |
| M2 视频下载 | `622aa59239ccc303589b400ef19cd08f0b151610` | 47998966511 | `out/m2/saki-LinkDeck_v1.0.0_1-debug.apk` | 52,527,098 | 50.09 |
| M1 主题与背景 | `86148f5a6215780e63be4db8b3e8116eb585679c` | 47999749589 | `out/m1/saki-LinkDeck_v1.0.0_1-debug.apk` | 25,028,432 | 23.87 |
| M4 直播 Slice 1 | `b01ee8386ab82535a44118cab548eddc8b823f40` | 48006093596 | `out/m4-slice1/saki-LinkDeck_v1.0.0_1-debug.apk` | 26,919,095 | 25.67 |
| M3 文件/网盘（m3-files） | `49ed2de39b90fc44f15644a28df4a9fc4aaa42c5` | 48007343562 | `out/m3-slice1/saki-LinkDeck_v1.0.0_1-debug.apk` | 24,656,739 | 23.51 |
| M6 我的 / 更新 / 发布 Slice 1 | `676b4ca5ef714e4a5e5ec8961259b65b04d13356` | 48012319142 | `out/m6-slice1/saki-LinkDeck_v1.0.0_1-debug.apk` | 54,528,791 | 52.00 |

M6（我的 / 更新 / 发布）在基线 6edce72 上新增公告、免责声明、应用内更新、设置页、关于页与推广位骨架（零新增依赖）：APK 54,528,791 B，比开工时 integration/v1.0.0 最新成功产物（run 48008304600，commit `4c52dee436d17dbc8174de9b56fe0bd9e5f30445`，实测 54,306,889 B）大 221,902 B（+0.41%），比 M0 基线 23,837,916 B 大 30,690,875 B（+128.75%）。

两阶段 applicationId、versionCode、versionName 相同，APK 文件名相同；`out/` 下按 `phase1/`、`phase2/` 分目录存放，避免覆盖。阶段 2 比阶段 1 小 48,667 B（-0.20%）。

M2（视频下载）在阶段 2 基线上加入 Chaquopy + yt-dlp 内核：APK 52,527,098 B，比 M0 基线 23,837,916 B 大 28,689,182 B（+120.35%）。按 APK 条目压缩后大小拆分：classes*.dex 26,978,895 B；Chaquopy 资产（`assets/chaquopy/`，含 `requirements-common.imy` 5,843,010 B、`stdlib-common.imy` 4,334,436 B、两个 ABI 的 stdlib、`cacert.pem` 137,047 B）15,278,642 B；原生库（`lib/arm64-v8a/` 4,886,018 B + `lib/x86_64/` 5,105,731 B）9,991,749 B；其余 234,396 B。同一源码重复构建会有几百字节抖动（`requirements-common.imy` 内 .pyc 头部时间戳不同：run 47997243876 为 52,527,750 B，run 47998966511 为 52,527,098 B），本表记录 `out/m2/` 中实际保留的那一份。

## 2. 资产与原生库

| 项 | 数值 | 说明 |
| --- | --- | --- |
| 源码 assets | 10 个文件 / 58,270 B | `core/ui/src/main/assets/webview/`（markdown 模板、样式、脚本） |
| APK 内 assets/ | 11 条 / 压缩 64,887 B / 未压缩 182,815 B | `webview/` 10 个文件（压缩 15,918 B）+ `PublicSuffixDatabase.list`（webkit 自带，压缩 48,969 B）；两阶段相同 |
| APK 内 lib/ | 0 条 | 当前无原生库；`packaging.excludes` 已排除 `lib/*/libandroidx.graphics.path.so` |
| APK 内 classes*.dex | 阶段 1：16 条 / 压缩 23,661,418 B；阶段 2：19 条 / 压缩 23,612,442 B | 拆模块后各模块独立 dex，条目增加、总量略降 |
| APK 条目总数 | 阶段 1：157；阶段 2：160 | 压缩后合计：阶段 1 23,856,828 B；阶段 2 23,807,852 B |

## 3. 源码规模

只统计 `src/`（含 test 与 androidTest）下的 `.kt`。

| 模块 | 文件数 | 行数 |
| --- | --- | --- |
| `:app` | 4 | 560 |
| `:core:common` | 9 | 426 |
| `:core:network` | 4 | 102 |
| `:core:data` | 3 | 149 |
| `:core:theme` | 3 | 84 |
| `:core:ui` | 66 | 7,530 |
| `:feature:me` | 19 | 3,855 |
| `:feature:video` | 2 | 34 |
| `:feature:files` | 2 | 34 |
| `:feature:live` | 2 | 34 |
| `:feature:tools` | 2 | 34 |
| `:feature:photo` | 2 | 34 |
| 合计 | 118 | 12,876 |

## 4. 构建耗时（GitHub Actions）

| 阶段 | 构建步骤耗时 | 备注 |
| --- | --- | --- |
| 阶段 1 | 约 2 分 27 秒 | 18 个 task，单模块 |
| 阶段 2 | 2 分 47 秒（job 全程 3 分 23 秒） | 12 个模块，run 47989703383 |
| M2 | 1 分 05 秒（job 全程 1 分 53 秒） | Chaquopy pip 安装 + 2 个 ABI，run 47998966511；同分支前一轮 run 47997243876 为 3 分 23 秒 |
| M1 主题与背景 | 2 分 31 秒（job 全程 2 分 53 秒） | 12 个模块 + Coil 3.6.3 / DataStore 1.3.0 / Palette 1.1.0，run 47999749589 |

构建命令固定为 `./gradlew :app:assembleDebug --no-daemon --console=plain`，debug 构建未开启混淆与资源压缩。

## 5. 真机性能（待填）

需要真机或模拟器采集，M0 未采集。下表为表头，数值留空待补。

| 指标 | 设备 | 数值 | 采集方式 |
| --- | --- | --- | --- |
| 冷启动耗时（首帧） | | | `adb shell am start -W` |
| 首屏帧耗时 P50 / P95 | | | `adb shell dumpsys gfxinfo` |
| 底栏切换帧耗时 P50 / P95 | | | `adb shell dumpsys gfxinfo` |
| 应用内存占用（PSS） | | | `adb shell dumpsys meminfo` |

## 6. 对比口径

- 后续里程碑沿用同一 runner、同一构建命令、debug 变体；release 变体（混淆 + 资源压缩）体积另行记录。
- 体积与行数用仓库内脚本复算：`find app core feature -name '*.kt' -exec cat {} + | wc -l`（文件数用 `find ... | wc -l`）。

## 7. M5 修图 Slice 3（m5-photo3 分支，2026-12-08）
| 阶段 | commit | CI run | APK 路径 | 字节数 | MiB |
| --- | --- | --- | --- | --- | --- |
| M5 修图 Slice 3（Must 12 + B04 + 单测） | `027d5e011728bc2b54e4e0f174457f51e8af5b91` | 48021178913 | `out/m5-photo3-slice1/saki-LinkDeck_v1.0.0_1-debug.apk` | 61,195,169 | 58.36 |
- 相对本分支基线 `37b4f16f44465528480c1e4aa321e7155d0f42ea`（run 48012490039，61,153,357 字节）：+41,812 字节（+0.07%）。
- 相对任务书口径（origin/integration/v1.0.0 最新一次成功 Build APK，run 48015008301 / `653df86`，61,368,835 字节）：−173,666 字节（−0.28%）。
- 两份 APK 均由 artifact 下载解压后直接 `stat` 量得，未做二次处理；口径同 §6（同一 runner、同一构建命令、debug 变体）。

## 8. v1.0.0 发布基线（标签 `v1.0.0` → `8a7e039`，2026-12-08）

| 变体 | CI run | 产物 | 字节数 | sha256 |
| --- | --- | --- | --- | --- |
| Release（未签名） | 48026696106（Release APK，tag v1.0.0） | `out/release-tag-v1.0.0/saki-LinkDeck_v1.0.0_release.apk` | 32,834,838 | `fe6e42a7d4e43a80ff87b50df02b4cdf9342e02c4d5c5fa558d3921a99e75178` |
| Release（本地签名，已发布） | 同上 + `apksigner`（V2+V3，V1 关闭） | `out/signed-v1.0.0/saki-LinkDeck_v1.0.0_1_release-signed.apk` | 32,838,174 | `3d515046a3749046c9baa46090ac2910405cadd46a36791f7e6b71f4306c90f5` |
| Debug | 48026696040（Build APK，tag v1.0.0） | artifacts `saki-LinkDeck-debug-8a7e0398` | 见 artifacts | 见 artifacts |

- 签名证书与旧版 saki-VideoCut 同一密钥库：DN `CN=saki-VideoCut, OU=Personal, O=Personal, L=NA, ST=NA, C=CN`，SHA-256 `68e1e1e7bd2d2cb075bd1cba7b2f6e67ca277b443a658195414ea2f56952004f`；`zipalign -c -P 16 4` 通过；`aapt2 dump badging`：package `com.saki.linkdeck`，versionCode 1，versionName 1.0.0，minSdk 31，targetSdk 37，compileSdk 37。
- 已发布到 <https://github.com/cysakiovo/saki-LinkDeck/releases/tag/v1.0.0>（release id 473489762，published 2026-12-08T09:24:40Z），资产：签名 APK、同名 `.sha256`、`SHA256SUMS`。
- 预备基线（integration/v1.0.0 `d15b432`，run 48024000421，未签名 32,834,690 B / `57fadf41bc429e16f379bb07d89fc637976b18019133531cd062b20a042b2a70`，签名 32,838,174 B / `3d6329fb4fedf8c0981b529b3241261e47e25c710d87076a8a96cd6384b6267b`）：与标签版同源码，字节不同（构建时间戳），已归档到 `out/signed-stale-156f2fc/`。
- 相对 `156f2fc` 阶段的旧签名产物（32,817,694 B / `6d1189890ec91db2cd738eb572a99e874e4abf2068219a91ca2a0f18d2033cba`）：+20,480 B（+0.06%），来自 m5-photo3 合入。
- 性能基线（启动耗时、内存、帧率等）仍待真机实测后回填，见 §7 与 `docs/VERIFY-m7-integration.md` 的 P0 清单。
