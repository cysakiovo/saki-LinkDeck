# ADR：M4 直播 Tab 实施（Slice 1）

- 日期：2026-12-08
- 分支：m4-live（基线 origin/m0-skeleton @9a735db）
- 依据：docs/live-feasibility.md（§0 红线、§1.1 接口形态、§2 平台细节、§5 契约测试与脱敏 fixtures、§6 ExoPlayer 验证要点、§7 待确认问题）
- 状态：Slice 1 代码完成并通过本地类型检查与单测；真机验证未做（见 §9）

## 1. 决策摘要

1. 只按可行性文档的「自拟设计」实现，不复制 PureLive（AGPL-3.0）或任何第三方直播项目代码；仓库内不含账号、Cookie、密钥；不实现绕过风控的逻辑，平台实现只声明「需要什么凭据」。
2. 平台范围按 Q3 未拍板的建议值：B站 + 虎牙 + 斗鱼；抖音 / 快手 / YouTube 只留占位与 capabilities 声明（全部为不支持）。
3. 只播放 https 流（Q2 未拍板）：拿到的 http 地址先改写为 https，实测不可用的线路标记为不可用并在 UI 禁用。
4. 不做斗鱼弹幕（Q1 未拍板），不写任何关闭 SNI / 放宽 cipher / 不校验证书的代码。
5. 不依赖 :core:network（m2-video 正在改），:feature:live 自建 OkHttpClient（libs.okhttp 5.5.0）。
6. JSON 用自写的最小解析器（纯 Kotlin、无新依赖），解析器全部是纯函数，便于离线契约测试。
7. 播放器用 Media3 1.11.1（media3-exoplayer + media3-exoplayer-hls，Apache-2.0）；FLV 走内置 ProgressiveMediaSource 的 FlvExtractor，不引入第三方 FLV 扩展；不用 media3-ui，Compose 里用 SurfaceView。

## 2. 平台抽象与包划分

包根：`feature/live/src/main/java/com/saki/linkdeck/feature/live/`

| 包 | 内容 |
| --- | --- |
| `json/` | `Json.kt`：`JsonValue` 密封层级、`Json.parse / parseObject`、取值扩展（`obj/arr/str/long/int/bool`） |
| `net/` | `LiveHttp.kt`：OkHttpClient 单例、`getText / getJsonObject`，异常映射为 `LiveException.Network / Http`；无日志拦截器 |
| `platform/` | `LivePlatform.kt`（抽象与模型）、`CustomUrlLivePlatform.kt`、`PlaceholderLivePlatform.kt`、`LiveRegistry.kt` |
| `platform/bilibili/` | `BilibiliParsers.kt`（纯解析）、`BilibiliLivePlatform.kt`（网络编排）、`BilibiliDanmaku.kt`（包编解码 + 事件映射 + WebSocket 源） |
| `platform/huya/` | `HuyaParsers.kt`、`HuyaLivePlatform.kt`、`HuyaTars.kt`（最小 Tars 编解码）、`HuyaDanmaku.kt` |
| `platform/douyu/` | `DouyuParsers.kt`、`DouyuLivePlatform.kt` |
| `player/` | `LivePlayerSupport.kt`：数据源工厂、MediaItem / MediaSource 构造、过期判定、失败分类与文案 |
| `danmaku/` | `DanmakuLine.kt`、`DanmakuLayer.kt`（Canvas 自绘） |
| `settings/` | `LiveDanmakuSettings.kt`（本模块自己的 SharedPreferences） |
| 根 | `LiveViewModel.kt`、`LiveScreen.kt` |

抽象要点：

- `LivePlatform`：`id / displayName / capabilities`，可选方法 `recommend / areas / roomsInArea / search / roomDetail / playUrls / danmakuSource`，默认实现抛 `LiveException.Unsupported`。
- `LiveCapabilities`：`recommend / areas / search / searchIsLocalFilter / roomDetail / playUrls / danmaku / requiresCredential / notes`。UI 按声明降级：无 search 就不显示搜索框；`searchIsLocalFilter` 为真时提示「本地过滤」；无 playUrls 的平台房间页只显示状态说明。
- `PlayUrl`：`url / protocol(FLV|HLS) / quality / qualityId / bitrate / codec / lineId / expiresAtEpochMs / note / usable`；`usable` 默认 `url.startsWith("https://")`。
- `RoomStatus`：`OFFLINE / LIVE / REPLAY / ENCRYPTED_OR_PAID / NOT_FOUND`。
- `DanmakuEvent`：`Chat / Gift / Enter / SuperChat / Online / RoomState`，各平台弹幕源只负责映射到这六种。
- `CredentialProvider`：只接受用户自行提供的凭据；本片所有已实现平台均为匿名访问，`requiresCredential = false`，登录 UI 不做（Q6 建议值）。
- 占位 SPI：`ExternalLiveResolver`（后续接 M2 的 yt-dlp 服务解析 YouTube 直播，本片不实现）、`DouyuStreamSigner`（斗鱼播放签名占位，本片不实现）。

## 3. 各平台接口与凭据需求

| 平台 | capabilities | 分区 / 列表 | 搜索 | 详情 | 播放 | 弹幕 | 凭据 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| B站 | 全开，`searchIsLocalFilter = true` | `/room/v1/Area/getList`、`/room/v1/area/getRoomList`；推荐 `/xlive/web-interface/v1/webMain/getMoreRecList` | 远端 Wbi 签名未实现（属风控，红线禁止），降级为「推荐 + 前 6 个父分区首页」聚合后本地关键词过滤，缓存 5 分钟 | `/room/v1/Room/get_info` + `/xlive/web-room/v2/index/getRoomPlayInfo`（后者给 encrypted / pwd_verified / is_hidden / is_locked / live_status，失败退回 get_info） | v2 `getRoomPlayInfo`（多线路多协议多编码）→ 空则 v1 `/room/v1/Room/playUrl?quality=4` 兜底 | `getDanmuInfo` 取 token 与 host_list，连 `wss://{host}:{wssPort}/sub`；16 字节头 + JSON，protover=2（zlib），30 秒心跳 | 不需要（匿名游客；buvid3 匿名指纹来自 `/x/frontend/finger/spi`） |
| 虎牙 | areas / search / roomDetail / playUrls / danmaku；recommend 为 false | `cache.php?m=Game&do=getGameList`、`m=LiveList&do=getLiveListByPage` | `search.cdn.huya.com`（无签名，按 `gameLiveOn` 在播优先） | `mp.huya.com/cache.php?m=Live&do=profileRoom`（UA 必须是 iPhone MicroMessenger；只接受短房号 `profileRoom`） | `stream.flv.multiLine × rateArray`，逐档追加 `&ratio={iBitRate}`（0 为原画不加）；http 改 https 已实测可用；HLS 匿名探测 403 → 一律 `usable = false` | `wss://cdnws.api.huya.com:443`，Tars 二进制：两条 WupReq 握手 + RegisterGroupReq + 60 秒心跳 + S2C_MsgPushReq 映射 | 不需要（匿名游客可收弹幕，Q14 建议值） |
| 斗鱼 | recommend / areas / roomDetail；search / playUrls / danmaku 均为 false | `/gapi/rkc/directory/mixList/{cid1}_{cid2}/{page}`（路径 cid1 恒为 2）；失败或空则 `open.douyucdn.cn/api/RoomApi/live/{cid}` 兜底 | 不做（searchShow 高频触发 IP 级风控，Q4 建议 A） | `/betard/{rid}`（`room.show_status == 1` 为直播中；`room.pwd` 为付费/密码房） | 不支持：`did / tt / auth / enc_data` 需实现平台请求签名，属绕过风控，红线禁止；开放 API 无流地址 | 不做（Q1 未拍板） | 不需要（若将来实现播放，需签名能力，属待决问题） |
| 自定义地址 | 仅 playUrls | — | — | 状态固定为 LIVE 并注明无法查询房间状态 | 用户粘贴的 https HLS / FLV；http 标记「需要明文放行（Q2 待拍板）」并禁用 | — | 不需要 |
| 抖音 / 快手 / YouTube | 全部 false，notes 说明未实现 | — | — | — | — | — | — |

## 4. 播放地址获取与刷新策略

- 选择：只取 `usable` 的线路；按「上次选择的 lineId + qualityId」→「qualityId」→「lineId」→ 第一条 的顺序匹配，默认最高档（Q7 建议值）。所有线路不可用时提示「需要明文放行，Q2 待拍板」。
- `expiresAtEpochMs`：B站 v2 的 `stream_ttl > 0` 用 `now + ttl`，否则解析 `extra` 查询串的 `expires / deadline`（秒）；虎牙解析 `wsTime`（十六进制秒）；都没有则为 null（不预刷新，靠错误码重取）。
- 预刷新：`expiresAt - 60s` 触发重取 `playUrls`（至少 5 秒后），保持用户所选线路与清晰度，换源用 `setMediaSource + prepare`。
- HLS 低延迟：`MediaItem.LiveConfiguration` target 3000ms / min 1500ms / max 6000ms / 播放速度 1.0–1.1（数值待真机实测）。
- 房间状态轮询：45 秒一次，`status != LIVE` 时写入提示并停止轮询。

## 5. 断流恢复三分类

| 分类 | 判据 | 处理 | 文案 |
| --- | --- | --- | --- |
| NETWORK | UnknownHost / Connect / SocketTimeout / 其它 IOException、其它 HTTP 码 | 保留 MediaItem 退避重试，连续失败 3 次后停止自动重试并提示手动重试（防风控） | 网络中断，正在重试 |
| EXPIRED | HTTP 401 / 403 / 404 / 410 | 立即重取 `playUrls` 后换源 | 播放地址已过期，正在重新获取 |
| ENDED | 房间状态非直播中（B站 `live_status != 1`、虎牙 `liveStatus / realLiveStatus` 非 ON、斗鱼 `show_status != 1`） | 停止重试 | 直播已结束 |

- `LivePlayerSupport.classify` 只看异常类型与 HTTP 状态码，不读异常 message；UI 侧 `describe()` 把查询串替换为 `?…` 并截断 160 字符，避免签名串进入日志或界面。

## 6. 弹幕层设计

- 各平台弹幕源只产出统一事件；ViewModel 把 `Chat / Gift / Enter / SuperChat` 转成 `DanmakuLine`（保留最近 200 条），`Online` 更新在线人数，`RoomState` 写入房间状态提示。
- `DanmakuLayer`：Canvas + `rememberTextMeasurer` + `withFrameMillis` 推进，每条 8 秒横穿，行高 30.dp；同时在屏上限 `maxOnScreen`（默认 30，可调 5–100）；用 `mutableStateMapOf` 记录每条首次出现帧时间，不依赖 ViewModel 时钟。
- 开关 / 不透明度 / 同时在屏上限存 `:feature:live` 自己的 SharedPreferences（`live_danmaku_settings`），不动 `:core:data`。
- 不做礼物特效、粉丝牌、弹幕发送（Q8 建议值）。

## 7. fixtures 与脱敏规则

- 目录：`feature/live/src/test/resources/fixtures/live/<platform>/<capability>/…`，共 41 个 JSON + 13 个二进制弹幕帧；`_meta/manifest.json`（每个 fixture 的来源 URL 形态、采集时间、是否合成、脱敏规则版本、字段断言摘要）与 `_meta/sanitize-rules.json` 齐备。
- 全部为合成脱敏数据，不采集真实响应：房间号 `10000001 / 10000002`、uid `20000002`、privateHost `30000003`、昵称 `user_0001`、标题 `title_0001`、弹幕 `danmaku_0001`、头像 `https://example.invalid/avatar/0001.png`、流域名 `stream.invalid / stream2.invalid`、签名与令牌一律 `REDACTED`、时间戳固定基准 `1700000000`。
- `scripts/live-fixtures-check.py`（python3 标准库，可直接跑）校验：JSON 合法性；每平台字段白名单；禁止的头字段（Cookie / Authorization / Set-Cookie / X-CSRF-Token）；敏感键与敏感查询参数取值必须为 `REDACTED`；域名白名单；房间号 / uid / 昵称 / 标题占位格式；高熵串（≥32 位 base64/hex）；禁止片段（Cookie、令牌、真实 CDN 域名）；每平台必需字段是否齐全；manifest 与磁盘一一对应；二进制帧头长度自洽。本地运行退出码 0，反向自测能报出 6 类违规。
- 单测：54 个用例覆盖 JSON 解析、三平台解析器、错误分支、B站与虎牙弹幕帧、注册表与播放器辅助，本地 kotlinc + JUnit 实际运行通过。CI 不编译 test 源，属已知缺口。

## 8. 已知限制

1. B站搜索只有本地过滤（推荐 + 分区首页聚合），没有远端 Wbi 搜索。
2. B站弹幕 `getDanmuInfo` 在本机 IP 恒返回 `-352`（风控），实现已映射为可读错误，真机待验证；protover=3（brotli）不实现，解析器按设计跳过。
3. 虎牙弹幕握手在本机匿名探测未获服务器应答，字段 tag 取自可行性文档的字段顺序，需真机验证；HLS 线路匿名探测 403，本片禁用。
4. 斗鱼无播放地址与弹幕，搜索不做。
5. 只播 https；http 明文流一律禁用（Q2 未拍板）。
6. 无登录、关注、弹幕发送、礼物、录制、后台播放、PiP 与 MediaSession（后两者需要改 app manifest，属本片禁区）。
7. v2 播放接口的 `stream / format / codec / url_info` 树字段名来自可观测响应，由 fixtures 覆盖；字段缺失即跳过该条线路。

## 9. 真机待验证清单（对应可行性文档 §6.7）

1. Media3 1.11.1 + compileSdk 37.0 首次构建通过（CI 已验证构建，真机未验证运行）。
2. B站 FLV/HLS、斗鱼 FLV（待签名拍板）、虎牙 FLV/HLS（待明文/HLS 拍板）各取一路，在 Android 12 / 14 / 16 真机验证起播时间、延迟、卡顿率与 ≥30 分钟稳定性。
3. FLV 确由内置 FlvExtractor 处理。
4. http 明文是否需要 Network Security Config 放行，以及域名清单最小化。
5. 地址过期重取 + `setMediaItem` 恢复是否无感。
6. 断网 / 切网 / 飞行模式下的错误文案是否可读。
7. PiP 进出与通知栏 / 锁屏控制组合（本片未做，需先解除 app manifest 禁区）。
8. 后台播放 30 分钟的内存、耗电与进程回收恢复（本片未做）。
9. 多线路 / 多清晰度切换时的音画连续性。
10. 弹幕层在 PiP / 分屏 / 折叠屏下的重排与性能（Canvas 帧率、同时在屏条数上限）。

## 10. 待决问题

- Q1 斗鱼弹幕 TLS 降级：未拍板，本片不做斗鱼弹幕。
- Q2 http 明文流：未拍板，本片只播 https；虎牙 FLV 改 https 实测可用，虎牙 HLS 403 禁用。
- Q3 平台范围：按建议做 B站 + 虎牙 + 斗鱼；抖音 / 快手 / YouTube 待主人确认后由 lead 追加派单。
- 新增问题见 `docs/OPEN_QUESTIONS.md` 的 Q20 起：Wbi 搜索签名、斗鱼播放签名、虎牙 HLS 与明文、虎牙弹幕握手、B站弹幕风控与 brotli、PiP / MediaSession 与明文放行需要动 app 禁区、共享 HttpClient 归属、抖音 / 快手 / YouTube 范围。
