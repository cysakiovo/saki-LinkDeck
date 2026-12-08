# saki-LinkDeck

saki-videocut 的 **GPL-3.0** 重构版：在原有功能代码的基础上重做整个 App，UI 全部重新设计。

- 包名 `com.saki.linkdeck`，应用名「saki LinkDeck」，与旧版 `com.saki.videocut` 并存、互不覆盖
- 版本 1.0.0（versionCode 1），minSdk 31 / targetSdk 37 / compileSdk 37，Java 21
- 底栏五项：视频 / 文件 / 直播 / 工具 / 修图；左上角头像进入「我的」
- 无账号体系：不登录、不绑定、不云同步；头像与昵称不可编辑

## 功能范围

### 视频
- 粘贴链接或整段文案 → 解析（yt-dlp 内核，Chaquopy）→ 选格式 → 下载队列（暂停 / 继续 / 取消）→ 音视频分离合并或 HLS/TS 转 MP4（Media3 Transformer）→ 已完成列表（打开 / 分享 / 删除）
- 前台服务 + 通知栏；失败按 8 类错误归类，单文件回退重试一次
- 不做：登录与 Cookie、DRM、播放列表（只解析第一条）、封面 / 字幕保存、内置播放器、队列持久化、剪辑与增强（推到 1.1）

### 文件
- 首批：Mega 匿名（单文件 + 文件夹）与 http/https 直链
- 下载引擎：分片并发、Range 续传、地址刷新、可选 sha256、重试与卡死判定、磁盘预分配；WorkManager + dataSync 前台服务 + 通知
- Mega 解密自研（AES-CTR 流式 + MAC），不引官方 SDK
- 落盘默认 MediaStore Downloads，可选 SAF；粘贴整段文案会识别多个链接逐个解析
- 不做：123 / 百度 / 夸克（需登录，仅占位并提示「暂不支持」）、登录 / 扫码 / 凭证持久化 / 转存 / 验证码 / 剪贴板监听

### 直播
- 首批可用：B站、虎牙、斗鱼、自定义地址（https HLS / FLV）
- 多线路多清晰度、地址提前 60 秒预刷新、断流三分类（网络中断 / 地址过期 / 主播下播）、连续失败 3 次停止自动重试
- 自绘弹幕层（开关 / 不透明度 / 在屏上限 5–100，默认 30）
- 不做：抖音、快手、YouTube（仅占位）、斗鱼搜索与弹幕、B站 Wbi 搜索、登录 / 关注 / 发送 / 礼物、画中画 / MediaSession / 后台播放

### 工具
- 视频 / 音频（Media3）：片段裁剪、画面裁切、调色、变速与音量、文字水印、多段拼接、导出、截帧导出、提取音频、无损封装转换、完整性校验
- 图片 / 增强（`:native:enhance`，CPU only）：超分增强、补帧、增强任务、模型管理、增强设置
- 模型按需下载：不随 APK；下载前展示来源、许可与 sha256；落在应用私有目录
- 不做：Vulkan（编译期关闭）、长任务悬浮窗（改为前台服务 + 通知 + 应用内进度页）

### 修图
- Photo Picker 多选批量；裁剪 / 旋转 / 翻转 / 调整尺寸；格式转换与压缩
- EXIF 23 项查看 / 编辑 / 清位置 / 一键清除
- 调色 7 项 + 18 个滤镜，可叠加成链、调序 / 开关 / 删除；标记层（涂鸦、系统字体文字、形状、马赛克）
- 撤销 / 重做、保存到相册（MediaStore / SAF）、分享、批量「应用到全部选中图片」
- 预览降采样（≤2 MP）、导出全分辨率，受内存预算约束
- 不做：背景移除（AI）、二维码、水印、拼图、AVIF / JXL、OCR、PDF

### 我的
- 个性化：明暗、配色来源与方案、玻璃四档（高 / 中 / 低 / 关）与自动、背景（纯色 / 渐变 / 图片）
- 公告（双源拉取 + 内置回退，重要公告未读红点）、免责声明（首次启动必须同意）、应用内更新（GitHub Releases 匿名检查，sha256 校验）、设置（通知 / 缓存 / 历史 / 诊断 / 语言 / 增强参数 / 更新）、关于（许可列表与来源台账）
- 推广位：保留入口与数据模型，文案与链接待定

### 主题与背景
- `:core:theme`：ThemeState / BackgroundSpec / GlassParams / BgPalette / 背景取色与盒式模糊；`:core:data`：DataStore 仓库 + 旧键一次性迁移 + 双向桥接
- 玻璃四档只改 effects / onDrawSurface / highlight；低档与关档走纯色降级

## 已知限制

1. 原生库只带 arm64-v8a；Vulkan 编译期关闭，推理全部走 CPU。
2. 超分（Real-ESRGAN）权重许可尚未核对，v1.0.0 不提供下载（`docs/OPEN_QUESTIONS.md` Q67）；补帧（RIFE）权重许可已核对，但模型下载地址目前是占位，发布前需回填（Q68）。因此「超分增强」与「补帧」在回填前不可用。
3. 直播：抖音 / 快手 / YouTube 未实现；斗鱼播放地址需要签名；虎牙 HLS 匿名 403（走 FLV）；虎牙弹幕握手与 B站 getDanmuInfo 未在本机验证。
4. 网盘：123 / 百度 / 夸克需要登录，v1.0.0 不支持；Mega 匿名接口可能变动；任务记录含分享密钥，已在备份规则里排除。
5. 视频：yt-dlp 只带 certifi 等少量 extras，未打包 quickjs-ng，部分格式可能解析失败；播放列表只解析第一条；下载队列不持久化。
6. 修图：「应用到全部」套到长宽比不同的图片会变形；高光 / 阴影未实现；标记层恒排最后，几何操作不作用于标记。
7. CI 只跑 `:app:assembleDebug`，不编译单元测试与仪器测试；各模块的运行期行为仍需真机验证（清单见各 ADR 与 `docs/VERIFY-m2-video.md`）。
8. 发布签名：v1.0.0 的 Release APK 由维护者用本地密钥库签名（见 `docs/RELEASE.md` §6）；仓库未配置签名 secrets 时，CI 的 Release 构建产物未签名。

## 免责声明

完整文案见 `docs/DISCLAIMER.md`（v2）。要点：

- 源码以 GPL-3.0 公开，第三方开源程序、模型与接口资料遵循各自许可（`THIRD_PARTY_NOTICES.md`）。
- 应用内填写的内容只保存在本机；不上传、不收集、不统计个人信息，联网只发生在解析、下载、直播拉流、获取公告与检查更新上。
- 解析、下载的视频与直播内容版权归原平台及权利人所有；第三方接口可能随时变更或失效，由此产生的纠纷由使用者自行承担。
- AI 模型按需下载，下载前展示来源、校验值与许可；许可未核清的不提供下载。
- 「我的」页的推荐入口是带推广参数的第三方网站链接，应用不对其内容与服务负责。
- 首次启动需阅读并同意免责声明；文案变更会递增版本号并要求重新确认。

## 构建与发布

- 构建环境：JDK 21、Python 3.13（Chaquopy）、Android SDK 37、NDK 26.1.10909125 + CMake 3.22.1（原生模块）
- 调试包：`./gradlew :app:assembleDebug`
- 发布包：推送 `v*` 标签触发 `.github/workflows/release.yml`；签名、校验与常见失败见 `docs/RELEASE.md`
- 检查脚本：`scripts/check-license-headers.sh`、`scripts/check-provenance.py`、`scripts/live-fixtures-check.py`、`scripts/files-fixtures-check.py`、`scripts/verify-so-alignment.sh`

## 模块结构

| 模块 | 内容 |
| --- | --- |
| `:app` | 应用入口、底栏与路由、Chaquopy 视频引擎实现 |
| `:core:common` | 通用工具、权限、设备信息、视频引擎接口 |
| `:core:ui` | 液态玻璃底栏、顶栏、对话框、Markdown、主题桥接 |
| `:core:data` | DataStore 主题仓库、背景图片存储、更新与设置数据层 |
| `:core:network` | 网络工具 |
| `:core:theme` | 主题模型、玻璃参数、背景取色与模糊 |
| `:feature:video` | 视频解析与下载 UI |
| `:feature:files` | 网盘 / 直链下载（Provider 抽象、下载引擎、任务列表） |
| `:feature:live` | 直播平台、播放器、弹幕层 |
| `:feature:tools` | 工具外壳、模型按需下载、增强服务 |
| `:feature:tools:media` | 纯 Media3 视频 / 音频工具 |
| `:feature:photo` | 修图：解码、EXIF、调色滤镜链、标记层、导出 |
| `:feature:me` | 我的、个性化、公告、免责声明、设置、关于 |
| `:native:enhance` | ncnn + RIFE + Real-ESRGAN（JNI，arm64-v8a，CPU only） |

## 许可

本项目以 [GNU General Public License v3.0](LICENSE) 发布。第三方组件与保留义务见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)，取自上游的文件台账见 [docs/PROVENANCE.md](docs/PROVENANCE.md)。

## 来源

- 前身：[cysakiovo/saki-videocut](https://github.com/cysakiovo/saki-videocut)
- 设计思路参考：[chenaizhang/KernelSU-Style-UI-Kit](https://github.com/chenaizhang/KernelSU-Style-UI-Kit)（主题分层、卡片层级、玻璃底栏等思路，不复制其代码）

## 文档

- 架构与实现：`docs/ADR-*.md`（视频引擎、文件 Provider、直播、主题与背景、工具、工具原生、工具 Media3、修图）
- 待决问题：`docs/OPEN_QUESTIONS.md`
- 体积与耗时基线：`docs/BASELINE.md`
- 许可审计：`docs/licenses-audit.md`、`docs/tools-inventory.md`
- 发布：`docs/RELEASE.md`；公告：`docs/announcements.md`；免责声明：`docs/DISCLAIMER.md`

## 状态

M0–M6 与 M5.5 已合入 `integration/v1.0.0`；M7 联调与修复待做。

## 已知限制

- 网盘下载任务以明文 JSON 存放在应用私有目录（含 Mega 分享链接密钥），用于断点续传；不进备份与设备转移，1.1 改为 Keystore 字段级加密（Q88）
- Release APK 由维护者本地签名后手动上传，CI 只产出未签名包（Q87）；配置 4 个签名 secrets 后可恢复 CI 签名
- 视频增强（Real-ESRGAN / RIFE）模型按需下载，v1.0.0 未提供下载源，功能暂不可用（Q67 / Q68）
- 虎牙直播流地址带时效签名，仅驻留内存，不落盘、不写日志
- 单元测试只覆盖纯数值层（调色矩阵、3D LUT、色调程序、导出管线、标记几何、取色数学），渲染层未覆盖；v1.0.0 起 CI 的 `testDebugUnitTest` 已转为拦门步骤
