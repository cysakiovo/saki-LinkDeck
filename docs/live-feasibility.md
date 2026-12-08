# saki-LinkDeck v1.0.0 直播 Tab（M4）前期可行性调研

- 文档版本：v1（实测日期 2026-12-08）
- 调研范围：B站 / 斗鱼 / 虎牙 / 抖音 / 快手 / YouTube
- 目标：判断 LivePlatform 六个方法（recommend / areas / search / roomDetail / playUrls / danmakuSource）在各平台的可实现性、稳定性与凭据成本，给出汇总表、平台细节、风险、分批建议、契约测试方案、ExoPlayer 验证要点与待确认问题。
- 方法：本机 curl 实测（2026-12-08，UA 为桌面 Chrome 或 iPhone 微信）+ 公开文档与开源仓库事实核对。

## 0. 合规与许可证红线（先读）

1. PureLive（wzgrx/PureLive，AGPL-3.0）与 liuchuancong/pure_live（AGPL-3.0）**只参考设计思路与行为级事实**，本文未复制其任何代码或原文段落；实现阶段同样禁止复制。
2. 本文只记录**外部可观测事实**：域名、路径、参数名、字段名、协议握手顺序、包格式字段含义（文字描述）。不含任何第三方源码片段。
3. 涉及登录/签名的部分，只记录「需要哪些凭据、凭据如何获取（由用户自行提供）」，**不记录任何破解或绕过平台风控的实现步骤**；签名算法细节一律不写。
4. 引用第三方代码时只写 仓库 URL + 文件路径 + commit hash（见附录 A）。
5. 契约测试 fixtures 只允许匿名采集并脱敏后入库，禁止把真实账号 Cookie / token / 用户标识写进仓库（见第 5 节）。

## 0.1 结论摘要（TL;DR）

1. v1.0.0 首批建议落地 **B站 + 虎牙 + 斗鱼**：B站最稳（列表/详情/播放全匿名无签名，弹幕仅需一个 token）；虎牙的分区/列表/搜索三个接口无 Cookie 无签名、结构最干净；斗鱼内容最全但播放地址需时效签名、弹幕是双 WebSocket。
2. **抖音 / 快手** 建议放 Should 或推到 1.1：抖音依赖 ttwid + a_bogus 双凭据且弹幕 WS 域名整体更换过；快手整套 web 直播接口依赖 Cookie + 约 6 分钟时效的设备指纹签名，搜索/榜单未公开。
3. **YouTube** 建议推到 1.1：官方 Data API 只能读自己频道的直播聊天，取流只能走 InnerTube 私有 player（HLS manifest 带 expire 与客户端 IP 绑定、PO Token、SABR），稳定性由平台单方面决定。
4. 播放器：Media3 1.11.1（Google Maven 元数据 lastUpdated 2026-11-25，另有 1.12.0-alpha02）官方 Progressive 容器支持表已含 FLV（标注不可 seek），**不需要第三方 FLV 扩展**；HLS 走 HlsMediaSource + LiveConfiguration。
5. 最大工程风险不是播放器，而是**凭据生命周期**（wsSecret/wsTime、wsAuth、ttwid、a_bogus、PO Token 均为短时效，必须现取现用）与**契约测试**（fixtures 必须脱敏并定期重采）。

## 1. 汇总表

图例：✅ 匿名可用且结构稳定；⚠️ 可用但有条件（需凭据 / 有风控 / 需解析 HTML）；❌ 无公开接口或成本过高。

| 平台 | 推荐/热门 | 分区 | 搜索 | 房间详情 | 播放地址（协议） | 弹幕源 | 必须登录 Cookie | 签名/风控 | 稳定性评价 |
|---|---|---|---|---|---|---|---|---|---|
| B站 | ✅ getMoreRecList | ✅ Area/getList + area/getRoomList | ⚠️ wbi/search/type?search_type=live（需 Wbi 签名 + buvid3，否则 -412） | ✅ get_info / getRoomBaseInfo | ✅ getRoomPlayInfo，HTTP-FLV 与 HLS（protocol/format/codec/qn 参数） | WebSocket wss://broadcastlv.chat.bilibili.com:443/sub（zlib/brotli 压缩包） | 仅弹幕 token 需 SESSDATA（未登录为游客，mid=0、用户名打码）；播放与列表不需要 | 播放/列表/详情无签名；搜索需 Wbi；xlive second/getList 返回 -352 | ★★★★☆ 最稳，唯一变量是搜索签名与弹幕 token |
| 斗鱼 | ⚠️ 无 JSON 接口（首页推荐在 Next.js RSC HTML 里）；可用 mixList/0_0/1 全站最热替代 | ✅ getLeftNav + mixList/{cid1}_{cid2}/{page}（cid1 恒为 2） | ⚠️ searchShow/searchUser/overallSearchV8 高频触发 IP 风控（error 8/9，冷却数分钟）；getSearchRec/hotRankV1/searchWordRec 不受影响 | ✅ /betard/{rid}（108 字段） | ⚠️ POST getH5PlayV1/{rid}，需 did + tt + auth + enc_data，HTTP-FLV 带 wsAuth 时效；每档清晰度必须单独请求 | 双 WebSocket：网关 wsproxy.douyu.com:6671-6676 + 弹幕 danmuproxy.douyu.com:8501-8506，二进制 STT | 播放与弹幕匿名可用；关注/礼物/榜单需 Cookie | 播放 auth 时效签名；弹幕 vk；网关 TLS 握手需降级（见待确认） | ★★★☆☆ 内容最全，签名与 TLS 兼容是主要成本 |
| 虎牙 | ⚠️ 未发现独立全站推荐 JSON；用 getLiveListByPage + recommendStatus/recommendTagName 近似 | ✅ cache.php?m=Game&do=getGameList（335 个） | ✅ search.cdn.huya.com getSearchContent（无 Cookie 无签名） | ✅ mp.huya.com profileRoom（需 iPhone 微信 UA）；桌面 SSR 的 TT_ROOM_DATA 在非浏览器 UA 下恒为 OFF，不可靠 | ✅ 同 profileRoom 的 stream.flv / stream.hls.multiLine[].url，HTTP-FLV 与 HLS，带 wsSecret/wsTime | WebSocket wss://cdnws.api.huya.com:443（历史域名 wsapi.huya.com），Tars 二进制；官方 ws-apiext.huya.com 需开发者资质 | 列表/搜索/播放匿名可用；部分场景需 Cookie（第三方实现含 validateCookie） | 播放 wsSecret/wsTime 时效签名；弹幕匿名可收 | ★★★★☆ 列表/分区/搜索最干净，播放依赖 mp.huya.com + UA |
| 抖音 | ❌ 无稳定公开 JSON（均需 ttwid + a_bogus） | ❌ 同左 | ❌ 同左 | ⚠️ /webcast/room/web/enter（需 ttwid，返回 id_str 长房号与 stream_url） | ⚠️ enter 响应内 flv_pull_url / hls_pull_url_map（多清晰度），请求需 ttwid + 签名 | WebSocket wss://webcast3-ws-web-lf.douyin.com/webcast/im/push/v2/（protobuf + gzip，需签名 + ttwid + ACK + 10s 心跳） | ttwid 必需 | a_bogus（历史名 X-Bogus），每次重连需重新签名；WS 域名已整体更换过一次 | ★★☆☆☆ 双凭据 + 域名漂移，公开资料稀少 |
| 快手 | ⚠️ live_api/home/list（需 Cookie + 指纹签名） | ⚠️ live_api/category/classify（同左） | ❌ 未公开（第三方实现中直播搜索/榜单仍为规划中） | ⚠️ live_api/liveroom/livedetail?principalId=（含 liveStreamId、playUrls） | ⚠️ playUrls（协议与字段需实测确认） | WebSocket（webSocketInfo 取 wss 与 token，protobuf 二进制） | Cookie 必需（主站/创作者中心/直播站三站票据分别换取） | kwscode / kwssectoken，约 6 分钟有效，每请求现算 | ★★☆☆☆ 强依赖 Cookie 与短时效指纹签名 |
| YouTube | ❌ 无（官方 Data API search.list?eventType=live 需 API Key 且配额 100 units/次） | ❌ 无 | ❌ 无 | ⚠️ InnerTube player（playabilityStatus / videoDetails / streamingData） | ⚠️ HLS：streamingData.hlsManifestUrl（manifest.googlevideo.com，URL 内含 expire 与客户端 IP 绑定，expiresInSeconds 约 21540 即约 6 小时） | InnerTube /youtubei/v1/live_chat/get_live_chat（continuation token）；官方 liveChatMessages 仅限自有频道且需 OAuth | 年龄/地区/会员限定内容需要账号 Cookie | PO Token（GVS/HLS）、SABR（web 客户端已 SABR-only）、/n/ challenge（tv 客户端） | ★★☆☆☆ 取流与弹幕都依赖未公开端点 |

### 1.1 LivePlatform 能力矩阵与接口建议（自拟设计，非第三方代码）

六个方法的可用性矩阵（✅ 直接可用 / ⚠️ 有条件 / ❌ 不实现）：

| 平台 | recommend | areas | search | roomDetail | playUrls | danmakuSource |
|---|---|---|---|---|---|---|
| B站 | ✅ | ✅ | ⚠️ 需 Wbi 签名；可先用分区+本地过滤兜底 | ✅ | ✅ | ⚠️ 需 token（游客可用但打码） |
| 斗鱼 | ⚠️ 用全站最热替代 | ✅ | ⚠️ 风控敏感，需限流 | ✅ | ⚠️ 需 did/tt/auth/enc_data | ⚠️ 双 WS + TLS 降级 |
| 虎牙 | ⚠️ 近似 | ✅ | ✅ | ✅ | ✅（需微信 UA） | ⚠️ Tars 二进制 |
| 抖音 | ❌ | ❌ | ❌ | ⚠️ | ⚠️ | ⚠️ |
| 快手 | ⚠️ | ⚠️ | ❌ | ⚠️ | ⚠️ | ⚠️ |
| YouTube | ❌ | ❌ | ❌ | ⚠️ | ⚠️ | ⚠️ |

接口形态建议（要点，不含实现）：

1. 每个平台实现声明 `capabilities`（支持的方法集合 + 是否需要凭据），UI 按声明降级：例如某平台无 search 就不显示搜索框，而不是点了报错。
2. `playUrls` 返回**多线路多协议**列表，每项至少包含 url、protocol（FLV/HLS）、quality、bitrate、codec、lineId、expiresAt；播放器按优先级选择，并在 expiresAt 之前预刷新，避免播放中途 403。
3. 凭据通过统一的 CredentialProvider 注入（Cookie / ttwid / did / PO Token 等），**由用户自行提供**；平台实现只声明「需要什么凭据」，不内置任何获取或绕过风控的逻辑。
4. `danmakuSource` 返回事件流，统一映射为少量事件类型（弹幕 / 礼物 / 进场 / 醒目留言 / 在线人数 / 房间状态），各平台原始字段在各自实现内转换，自绘弹幕层只消费统一事件。
5. 房间状态要能表达：未开播 / 直播中 / 轮播或回放 / 加密或付费房 / 房间不存在，UI 据此给出状态说明而不是空白播放器。

## 2. 各平台细节

### 2.1 B站（api.live.bilibili.com）

基础域名：直播 api.live.bilibili.com；搜索与用户 api.bilibili.com；弹幕 broadcastlv.chat.bilibili.com。

**推荐/热门**

- GET https://api.live.bilibili.com/xlive/web-interface/v1/webMain/getMoreRecList?platform=web&web_location=333.1007
- 无需鉴权。响应 data.recommend_room_list[]，字段：roomid / title / uname / face / uid / cover / link / online / keyframe / area_v2_id / area_v2_parent_id / area_v2_name / area_v2_parent_name / broadcast_type / head_box / head_box_type / is_auto_play / flag / verify / pendant_Info；另有 data.top_room_id（置顶房）。

**分区**

- 分区树：GET https://api.live.bilibili.com/room/v1/Area/getList，无需鉴权。data[] 为父分区 {id, name, list[]}；子分区字段 id / parent_id / old_area_id / name / act_id / pk_status / hot_status（0/1 是否热门）/ lock_status / pic / parent_name / area_type。
- 分区房间列表：GET https://api.live.bilibili.com/room/v1/area/getRoomList?parent_area_id=&cate_id=&page=&page_size=，2026-12-08 实测匿名返回 code 0。data[] 字段：roomid / uid / title / uname / online / user_cover / user_cover_flag / system_cover / cover / show_cover / link / face / parent_id / parent_name / area_id / area_name / area_v2_parent_id / area_v2_parent_name / area_v2_id / area_v2_name / web_pendent / pk_id / session_id / group_id。
- 坑：/xlive/web-interface/v1/second/getList 与 second/getListByArea 实测返回 code -352（风控），不要用。

**搜索**

- GET https://api.bilibili.com/x/web-interface/wbi/search/type（旧路径 /x/web-interface/search/type），参数 search_type（live 直播间及主播 / live_room 直播间 / live_user 主播）、keyword、page、order 等；每页 20 条。
- 鉴权：Wbi 签名 + Cookie 含 buvid3 + Referer 在 .bilibili.com 下 + 常规 UA；Cookie 不足返回 -412（搜索被拦截），参数错误返回 -400。
- 综合搜索 GET /x/web-interface/wbi/search/all/v2?keyword=，data.pageinfo 内含 live_room / live / live_master / live_user 的计数与页数；热词与联想见 docs/search/hot.md、suggest.md。
- 结论：直播搜索是 B站唯一需要签名的一环。建议 v1.0.0 先用「分区列表 + 本地关键词过滤」兜底，搜索作为 Should。

**房间详情**

- GET /room/v1/Room/get_info?room_id=（真实房号）；批量 GET /xlive/web-room/v1/index/getRoomBaseInfo?req_biz=web_room_componet&room_ids=（字段 live_url / parent_area_id / title / area_name / live_time / description / tags / attention / online / short_id）。
- 房间页初始化 /room/v1/Room/room_init（短号与真实房号互查）；主播信息 /live_user/v1/Master/info、/live_user/v1/UserInfo/get_anchor_in_room；批量状态 /room/v1/Room/get_status_info_by_uids。均无需鉴权。

**播放地址**

- 推荐接口：GET /xlive/web-room/v2/index/getRoomPlayInfo，参数 room_id、protocol（0=http_stream，1=http_hls，可逗号多选）、format（0=flv，1=ts，2=fmp4）、codec（0=AVC，1=HEVC）、qn（默认 150）、platform=web、ptype=8、dolby=5、panorama=1、only_audio。无需鉴权。
- 响应 data 关键字段：room_id / short_id / uid / is_hidden / is_locked / is_portrait / live_status（0 未开播，1 直播中，2 轮播中）/ hidden_till / lock_till / encrypted / pwd_verified / live_time / room_shield / all_special_types / playurl_info{conf_json, playurl{cid, g_qn_desc[], ...}}。参数错误码 1002002。
- 旧接口（仍可用，字段更直白）：GET /room/v1/Room/playUrl?cid=&platform=（h5=hls，web=http-flv）&quality=（2 流畅，3 高清，4 原画）或 qn=（80/150/250/400/10000 原画/20000 4K/25000 默认/30000 杜比）；响应 data.current_quality / accept_quality / current_qn / quality_description / durl[]。错误码 -400 参数错误、19002003 房间不存在。

**弹幕**

- 认证密钥：GET /xlive/web-room/v1/index/getDanmuInfo，认证方式为 Cookie(SESSDATA)，可选；未登录视为游客，受隐私策略限制 DANMU_MSG / INTERACT_WORD 中 mid=0、用户名打码为 *，部分房间豁免。返回 data.token 与 data.host_list（host=broadcastlv.chat.bilibili.com）。
- 连接：wss://broadcastlv.chat.bilibili.com:443/sub（路径 /sub 必须带）。
- 历史弹幕（可选）：GET /xlive/web-room/v1/dM/gethistory。
- 包格式（文字描述）：16 字节定长头 + 正文。头字段：偏移 0 长度 4 uint32 封包总大小（头+正文）；偏移 4 长度 2 uint16 头长（固定 0x0010 即 16）；偏移 6 长度 2 uint16 协议版本（0 普通包不压缩 / 1 心跳与认证包不压缩 / 2 普通包 zlib / 3 普通包 brotli 且内含多个带头普通包）；偏移 8 长度 4 uint32 操作码（2 心跳 / 3 心跳回复人气值 / 5 普通包命令 / 7 认证 / 8 认证回复）；偏移 12 长度 4 uint32 sequence 递增。
- 流程：连接后 5 秒内发认证包（正文 JSON 含 uid、roomid、protover、platform、type、key=token；若 uid 填真实 mid 必须与 token 所属账号一致且 key 正确，否则强制断开；认证失败返回 HTTP/0.9 403，成功返回 code 0）→ 之后每 30 秒发心跳包（正文可带人气值查询）→ 持续收普通包，普通包可能含多条命令，每条命令自带长度头。
- 命令类型（映射到自绘弹幕层与状态说明）：DANMU_MSG、DM_INTERACTION、INTERACT_WORD / INTERACT_WORD_V2（protobuf base64）、GUARD_BUY、USER_TOAST_MSG、SUPER_CHAT_MESSAGE / _JPN / _DELETE、SEND_GIFT、GIFT_STAR_PROCESS、WIDGET_GIFT_STAR_PROCESS、COMBO_SEND、SPECIAL_GIFT、NOTICE_MSG、PREPARING（主播准备中）、LIVE（直播开始）、ROOM_REAL_TIME_MESSAGE_UPDATE、PLAYURL_RELOAD（播放链接刷新，可用于断流后重新取流）。
- 坑：短号与真实房号是两套 ID；live_status=2 是轮播；加密房看 encrypted / pwd_verified；PLAYURL_RELOAD 可作为断流恢复的触发信号。

### 2.2 斗鱼（douyu.com）

**推荐/热门**

- 首页推荐没有公开 JSON 接口：/japi/webHome/*、/wbapi/web/home/*、/wgapi/livenc/liveweb/homeRecommend* 实测全部 404，数据在 Next.js RSC HTML 的 self.__next_f.push 分片里，需解析 HTML，结构变动即失效。
- 替代方案：GET https://www.douyu.com/gapi/rkc/directory/mixList/0_0/1 = 全站最热 120 间，纯 JSON。

**分区**

- 分区树：GET /wgapi/live/liveweb/getLeftNav → data.cateList。一级 5 个（网游竞技 4 / 单机热游 5 / 手游休闲 6 / 娱乐 20 / 正能量 12），二级 55 个，字段 id / cn1 / stn1 / relId / isCate1 / list[{cid1, cid2, cn2, stn2, url}]。
- 分区房间列表：GET /gapi/rkc/directory/mixList/{cid1}_{cid2}/{page}。关键坑：路径里 cid1 恒为 2（用 getLeftNav 的 cid1 会返回 0 间）；mixList/0_0/1 为全站最热。房间字段 rid / rn(标题) / nn(主播) / uid / av(头像) / ol(热度) / cid1 / cid2 / cid3 / c2name / c2url / rs1 与 rs16(封面) / utag / roomLabel / type / url / authInfo；分页看 data.pgcnt 总页数。

**搜索**

- 直播间/主播：/japi/search/api/searchShow（字段 rid / nickName / roomName / roomSrc / cateName / cid / hot / isLive / avatar / followStatus / url）、searchUser、searchVideo、searchTopic、getSearchRec、hotRankV1；聚合 /wgapi/livenc/search/overallSearchV8（data.relateShow / relateUser / relateCate / relateVideo / relateMatch / relateTopic 等）；热词 /wgapi/livenc/search/searchWordDefault；联想 searchWordRec。
- 风控：searchShow / searchUser / searchVideo / overallSearchV8 高频触发 IP 级风控，返回 error 8（您的行为可能存在风险, 请完成验证）或 error 9（搜索行为异常），换 did、换 Cookie、加 X-Requested-With、换 Referer 均无效，冷却数分钟以上。
- 不受影响的接口：getSearchRec、hotRankV1、searchWordRec、searchTopic。兜底链路：getSearchRec → cid → 分区房间列表 → 标题本地过滤。

**房间详情**

- GET /betard/{rid}（108 字段，约 107KB）；弹幕网关 GET /lapi/live/gateway/web/{rid}?isH5=1（返回 data.wss 网关列表）；房间开关 /wgapi/live/liveweb/roomapi/biz/getSwitch?rid=；轮播 /wgapi/live/liveweb/getRoomLoopInfo?rid=；服务器时间 /api/v1/timestamp。

**播放地址**

- POST /lapi/live/getH5PlayV1/{rid}，form-urlencoded 参数：enc_data、tt(时间戳)、did、auth、cdn、rate、ver、iar、ive、prev=1、bs=2。
- 前置：GET /wgapi/livenc/liveweb/websec/getEncryption?did={did} 取服务端下发的 key / rand_str / enc_time / expire_at / enc_data / cpp{danmu, heartbeat}，再生成 auth。**签名算法细节属平台风控，本文不记录实现步骤**；只记录需要 did + 时间戳 + auth + enc_data，did 为客户端生成的设备号。
- 播放地址 = data.rtmp_url + / + data.rtmp_live，实测为 HTTP-FLV（video/x-flv，形如 https://huos1a.douyucdn2.cn/live/{rid}xxx_4000.flv?wsAuth=...），带 wsAuth 时效签名，需现取现用。
- 清晰度：rate（0 原画 / 4 蓝光4M / 3 超清 / 2 高清，每间不同以 multirates 为准）；iar=0 才会真正遵守 rate（iar=1 永远最高档）；ive=1 强制最低档；cdn 线路代码 hw-h5（线路7）/ hs-h5（线路13）；ver=Douyu_224011102 或 Douyu_new。
- 两个坑：① 签名与档位绑定，手改后缀复用 wsAuth 会 403，每档必须单独请求；② 原画可能别名到蓝光（multirates 列原画但 rate=0 返回 _4000 且 actual_rate=4）。
- 其它流形态字段：p2pMeta{pcdn_api_domain, xp2p_api_domain, xp2p_unity_api_domain, stream_props[{sid, txSecret}], stun, xp2p_txSecret, xp2p_txTime}、p2pCid、av1_url、rtc_stream_url、h265_p2p（普通房间多为空；混合流 is_mixed / H265 / AV1 房间字段不同）。已知未攻克：autoswitch、super/stream。

**弹幕**

- 两条 WebSocket：① 网关 wss://wsproxy.douyu.com:{6671..6676}/（来自 gateway 接口 data.wss）；② 弹幕 wss://danmuproxy.douyu.com:{8501..8506}/（来自网关下发的 msgrepeaterproxylist，按序故障切换）。
- 帧格式（文字描述）：二进制帧（非文本帧），依次为 u32 len、u32 len、i16 689、u8 0、u8 0、utf8 payload、结尾 0x00；len = 8 + len(payload 含结尾 NUL)。
- 负载为 STT 序列化：k@=v/k@=v/，转义规则 @→@A、/→@S，列表值二次转义（@AA= / @AS），需解两层后按 // 分割。
- 网关登录包 type=loginreq，字段 roomid / username / password / ltkid / biz / stk / devid / ct=0 / pt=2 / cvr=0 / tvr=7 / apd / jwt / rt / vk / ver=20190610 / aver=218101901 / dmbt / dmbv / er=1（vk 由 rt + 固定盐 + devid 计算，细节不记录）。匿名游客登录即可收全量弹幕（返回 userid、username=visitorXXXXXXX），无需账号。
- 心跳：网关每约 45 秒收 {type: keeplive, vbw: 已发送字节数, cdn: 空, tick: 时间戳, kd: 服务端下发}；弹幕 socket 发 {type: mrkl}。
- 消息类型：chatmsg(弹幕) / uenter(进场) / dgb(礼物) / loginres / setmsggroup / msgrepeaterproxylist / memberinfores / blst / ctl / ittl / fdm。弹幕字段：nn(昵称) / txt(内容) / level / col / cst(时间戳) / uid / rid / ic(头像) / bnn(粉丝牌) / bl / rg。
- 实现要点：两条 socket 需独立并发收包（共用一个循环会漏收）。
- TLS 兼容性坑：wsproxy.douyu.com 在带 SNI 时握手失败（SSLV3_ALERT_HANDSHAKE_FAILURE），第三方实现的做法是关闭 SNI + 放宽 cipher（SECLEVEL=0）+ 不校验证书；在 OkHttp 上意味着自定义 SSLSocketFactory / HostnameVerifier，属于降低传输安全的取舍，已列入待确认问题。

**登录才可用的接口**（匿名返回 未登录 / 请提供token / Unauthenticated request）：/wgapi/livenc/liveweb/follow/{top3,list,add,rm}、/wgapi/livenc/liveweb/csrfApi/getCsrfCookie、/web/member/panel/teenInfo/apinc/query、/japi/carnivalApi/nc/sign/getStatus、msg.douyu.com 的 /v3/login/getusersig、/v1.3/robot/allHash、/v1.2/switch、/v3/user/official、/mgapi/v2.4/user/role、/wgapi/yubanc/api/user/blacklist。

**开放 API（老版公开接口，仍在服务，无签名）**

- open.douyucdn.cn/api/RoomApi：GET /game（3222 个分类，字段 cate_id / game_name / short_name / game_url / game_src / game_icon）、GET /live/{cid}?limit=&page=（分区直播列表，每页最多 30 条，limit 传更大无效；字段 room_id / room_src / room_name / owner_uid / online / hn / nickname / url）、GET /live（全站）、GET /room/{rid}（房间信息 + 151 条礼物表 id / name / pc / gx / mimg / himg）。
- 优点：结构简单、无签名；缺点：无多清晰度流地址、每页 30 条。适合做分区与列表的兜底数据源。

### 2.3 虎牙（huya.com）

**分区**

- GET https://www.huya.com/cache.php?m=Game&do=getGameList，实测 200，无需 Cookie。响应 {status:200, total:335, gameList[], bussTypeGameList[], bussType}；gameList 项字段 gid / gameFullName / gameHostName / gameType / bussType / imgUrl / isHide / profileNum / totalCount。

**分区房间列表 / 热门**

- GET https://www.huya.com/cache.php?m=LiveList&do=getLiveListByPage&gameId={gid}&tagAll=0&page={n}，实测 200，无需 Cookie。响应 {status, message, data:{page, pageSize:120, totalPage, totalCount, datas[]}}。
- datas 项字段：privateHost(房间号，用于 URL) / uid / nick / roomName / totalCount(热度) / aliveNum / gameFullName / gameHostName / gid / screenshot / introduction / avatar180 / isBluRay / bluRayMBitRate / liveSourceType / bussType / channel / liveChannel / screenType / isRoomPay / attribute / profileRoom / recommendStatus / recommendTagName / imgRecInfo / boxDataInfo。
- 未发现独立的全站推荐 JSON 接口；可用 recommendStatus / recommendTagName 字段近似筛选推荐位（待实测确认）。

**搜索**

- GET https://search.cdn.huya.com/?m=Search&do=getSearchContent&q={词}&uid=0&v=4&typ=-5&livestate=0&rows={n}&start={offset}，实测 200，无需 Cookie、无签名。
- 响应 {response: { 1: {docs[], numFound, start}, 其它分组键（1024/1026/1027/122/16325/20151/3/6324） }, responseHeader}。
- docs 项字段：room_id / uid / yyid / game_id / game_name / game_nick / game_liveOn(是否在播) / game_activityCount(热度) / game_avatarUrl180 / game_avatarUrl52 / game_liveLink / game_profileLink / game_channel / game_longChannel / game_subChannel / game_level / game_recommendStatus / live_intro / rec_game_name / rec_live_time / recommended_text / sTagName / screen_type / aid。

**房间详情与播放地址**

- 接口：GET https://mp.huya.com/cache.php?m=Live&do=profileRoom&roomid={rid}&showSecret=1，2026-12 实测匿名 200（约 17.6KB），**UA 必须是 iPhone 微信 MicroMessenger**。
- 响应 {status:200, message:空, data:{stream, liveStatus, profileInfo, liveData, chTopId, subChId, welcomeText, roomPay, isRoomPay, realLiveStatus}}；status=422 且 message=该主播不存在！表示房间不存在；realLiveStatus 与 liveStatus 均为 ON/OFF，两者都 ON 才算在播；liveData.introduction 以「【回放】」开头表示回放（按未开播处理）。
- liveData 关键字段：uid / nick / roomName / introduction / gameFullName / gameHostName / gid / gameId / privateHost / profileRoom / avatar180 / screenshot / totalCount(热度) / userCount / startTime / liveId / liveChannel / channel / shortChannel / isBluRay / bluRayMBitRate / bitRate / bitRateInfo / multiStreamFlag / codecType / isAutoBitrate / isSecret / isRoomPay / roomLimit / screenType / liveSourceType / liveCompatibleFlag / mStreamRatioWeb（如 {AL13:-1, TX:29, AL:8, HS:18, HS24:25, TX15:20}，CDN 优先级）/ streamsInfo / time / updateCacheTime。
- liveData.streamsInfo 与 bitRateInfo 是 JSON 字符串（需二次 parse）；bitRateInfo 元素形如 {sDisplayName: 蓝光10M, iBitRate: 0, iCodecType: 0, iCompatibleFlag: 0, iHEVCBitRate: -1}（iBitRate=0 表示原画/最高档）、{蓝光4M, 4000}、{超清, 2000}。
- data.stream 三个键：baseSteamInfoList / flv / hls。
  - baseSteamInfoList（6 条线路）元素字段：sCdnType(AL/TX/HS 等) / iIsMaster / lChannelId / lSubChannelId / lPresenterUid / sStreamName / sFlvUrl / sFlvUrlSuffix(flv) / sFlvAntiCode（形如 wsSecret=...&wsTime=...&fm=...&ctype=tars_mp&fs=bgct&t=102）/ sHlsUrl / sHlsUrlSuffix(m3u8) / sHlsAntiCode / iLineIndex / iIsMultiStream / iPCPriorityRate / iWebPriorityRate / iMobilePriorityRate / vFlvIPList / iIsP2PSupport / sP2pUrl / sP2pUrlSuffix / sP2pAntiCode / lFreeFlag / iIsHEVCSupport / vP2pIPList / mpExtArgs / lTimespan / newCFlvAntiCode。
  - stream.flv 与 stream.hls 结构相同：{multiLine:[{url, cdnType, webPriorityRate, lineIndex}], rateArray:[{sDisplayName, iBitRate, iCodecType, iCompatibleFlag, iHEVCBitRate}]}。multiLine[].url 已是可直接播放的完整地址：FLV 形如 http://al-game.flv.huya.com/src/{sStreamName}.flv?wsSecret=...&wsTime=...&fm=...&ctype=tars_mp&fs=bgct&t=102；HLS 形如 http://al.hls.huya.com/src/{sStreamName}.m3u8?ratio=2000&wsSecret=...&wsTime=...（ratio 为码率档位，原画不带 ratio）。
- 结论：播放地址带 wsSecret/wsTime 时效签名，必须现取现用；切换清晰度 = 换 ratio 重新请求（不得手改后缀复用签名）；HEVC 可用 iHEVCBitRate 判断；线路按 webPriorityRate / mStreamRatioWeb 排序做故障切换。
- 桌面房间页不可靠：GET https://www.huya.com/{privateHost} 是 SSR 页面，内嵌 var TT_ROOM_DATA（字段 type / state / isOn / isOff / isReplay / isPayRoom / isSecret / roomPayPassword / id / sid / channel / liveChannel / liveId / shortChannel / isBluRay / gameFullName / gameHostName / screenType / startTime / totalCount / cameraOpen / liveCompatibleFlag / bussType / isPlatinum / isAutoBitrate / screenshot / previewUrl / gameId / liveSourceType / privateHost / profileRoom / recommendStatus / popular / gid / introduction / isRedirectHuya / isShowMmsProgramList / adStatus）与 var TT_META_DATA={time: 秒级时间戳}；但非浏览器 UA 抓取时 TT_ROOM_DATA 恒为 state=OFF、id=0（12 个在播房间全部 OFF），说明状态与播放信息由播放器 JS 另行 XHR 获取。
- 已失效的旧做法：m.huya.com/{rid} 已是纯 SPA 外壳（14KB HTML，无 stream JSON）；m.huya.com/api/getLiveInfo、/api/getRoomInfo、/api/liveInfo 全部返回 HTML；www.huya.com/cache.php?m=LiveRoom&do=getRoomInfo / do=getLiveInfo 返回 HTML；live.huya.com/api/getStreamInfo 返回 404。

**弹幕**

- WS 地址：wss://cdnws.api.huya.com:443（历史文档常见 wss://wsapi.huya.com，两域名都记录，优先实测 cdnws）。
- 报文编码：Tars 二进制（不是 JSON，也不是标准 protobuf）。外层统一命令包字段：iCmdType(Int) / vData(ByteArray) / lRequestId(Long) / traceId(String) / iEncryptType(Int) / lTime(Long) / sMD5(String)。
- 操作码：NULL=0 / RegisterReq=1 / RegisterRsp=2 / WupReq=3 / WupRsp=4 / C2S_HeartBeat=5 / S2C_HeartBeatAck=6 / S2C_MsgPushReq=7 / C2S_DeregisterReq=8 / S2C_DeRegisterRsp=9 / C2S_VerifyCookieReq=10 / S2C_VerifyCookieRsp=11 / C2S_VerifyHuyaTokenReq=12 / S2C_VerifyHuyaTokenRsp=13 / C2S_UNVerifyReq=14 / S2C_UNVerifyRsp=15 / C2S_RegisterGroupReq=16 / S2C_RegisterGroupRsp=17 / C2S_UnRegisterGroupReq=18。
- 握手：连上后发两条 WupReq(iCmdType=3)：① servantName=huyaliveui、functionName=getLivingInfo、uniAttribute[tReq]=GetLivingInfoReq(userInfo, lPresenterUid=主播 uid)；② servantName=liveui、functionName=doLaunch、uniAttribute[tReq]=LiveLaunchReq(tId=userInfo, bSupportDomain=true, tLiveUB.eSource=PC_WEB)。userInfo 含 sUA=webh5&{yyMMddHHmm}&websocket、sDeviceInfo=chrome；lUid / sCookie / sGuid 不填即匿名游客，可收弹幕。
- 订阅：收到 WupRsp(4) 后发 RegisterGroupReq(16)，vData=RegisterGroupReq 且 vGroupId=[live:{presenterUid}, chat:{presenterUid}]（live 组推弹幕与礼物，chat 组推聊天区）。
- 心跳：每 60 秒发 C2S_HeartBeat(5) 心跳包（固定字节序列）。
- 推送：服务端 S2C_MsgPushReq(7) 的 vData 解出推送消息，字段 ePushType(Int) / dataBytes(ByteArray) / iProtocolType(Int) / sGroupId(String) / lMsgId(Long) / iMsgTag(Int)；再按消息命令码（lUri）分派 dataBytes。
- 弹幕消息字段：senderInfo / lTid / lSid / sContent(正文) / iShowMode / tFormat / tBulletFormat / iTermType / vDecorationPrefix / vDecorationSuffix / vAtSomeone / lPid / vBullletPrefix / sIconUrl / iType / vBulletSuffix。
- 消息类型（用于自绘弹幕层与状态说明）：MessageNotice(弹幕) / ExpressionEmoticonNotice / NobleNotice / NobleEnterNotice / NobleLevelNotice / SubscribeInfoNotify / VipEnterBanner / VipBarListStatInfo / EnterPushInfo / ViewerListRsp / UserGiftNotice(礼物) / GiftBarRsp / SendItemNoticeWordBroadcastPacket / SendItemSubBroadcastPacket / BadgeInfo / FansInfoNotice / FansBadgeLevelUpNotice / GuardianCountChangedNotice / BeginLiveNotice(开播) / EndLiveNotice(下播) / LiveInfoChangedNotice / StreamSettingNotice / AttendeeCountNotice(在线人数) / ReplayPresenterInLiveNotify / RoomAuditWarningNotice / AuditorEnterLiveNotice / LotteryAnnounce / OnTVPanel / OnTVBarrageNotice / MatchRaffleResultNotice / GameInfoChangeNotice / PresenterLevelNotice 等。
- 官方合规通道（需开发者资质）：dev.huya.com 开放平台，WebSocket 正式域名 ws-apiext.huya.com，连接形态 ws://ws-apiext.huya.com/index.html?do=comm&roomId=&appId=&iat=&exp=&sT...，用 AppId + Secret 签 JWT（Header 描述 JWT 元数据、Payload 放业务数据）。

### 2.4 抖音（live.douyin.com）

**房间解析（两步）**

1. GET https://live.douyin.com/{web_rid}，带 Chrome UA + Referer: https://live.douyin.com/，从 Set-Cookie 取 **ttwid**。
2. GET https://live.douyin.com/webcast/room/web/enter/?aid=6383&app_name=douyin_web&live_id=1&device_platform=web&language=zh-CN&cookie_enabled=true&screen_width=...&web_rid={短号}，需带 ttwid Cookie；响应 JSON 中 **id_str**（15–25 位长号）才是真实 room_id。web_rid 是短号（示例 256438100956），与 room_id 是两套编号。

**播放地址**

- web enter 响应的 data.data[0].stream_url 下有 **flv_pull_url** 与 **hls_pull_url_map**（多清晰度键值），live_core_sdk_data.pull_data.stream_data 为 base64 编码的清晰度结构。
- 请求需 ttwid + 签名；签名算法细节属平台风控，本文不记录实现步骤。

**弹幕**

- WS：wss://webcast3-ws-web-lf.douyin.com/webcast/im/push/v2/?app_name=douyin_web&version_code=180800&webcast_sdk_version=1.3.0&update_version_code=1.3.0&compress=gzip&live_id=1&...（旧文档常见 /webcast/im/fetch/ 形态）。**域名必须含 -ws-web-**，旧的 webcast3-normal-lf 已 NXDOMAIN。
- 请求头：User-Agent(Chrome) + Origin: https://live.douyin.com + Cookie: ttwid=...；连接 URL 需 **signature**（历史参数名 X-Bogus，新版参数名 a_bogus），签名算法细节属风控，不记录；握手返回 101 = 签名通过，返回 200 且 Handshake-Msg: auth failed = 签名错；**每次重连需重新签名**；user_unique_id 为本地随机 19 位数字。
- 包格式（文字描述）：外层 PushFrame（protobuf）：f1=seq_id(varint)、f2=log_id(varint)、f5=headers(repeated)、f8=payload(gzip)。payload 解压后为 Response：f1=messages(repeated Message)、f5=internal_ext(string)、f9=need_ack(bool)。Message：f1=method(string)、f2=payload(bytes)。ChatMessage：f2=user、f3=content；User：f3=nick_name。
- ACK（必须做，否则 cursor 不推进、服务端反复重推状态帧）：收到帧后若 need_ack，回发 PushFrame{f2=收到的 log_id, f7=ack, f8=internal_ext 的 utf8 字节（不 gzip）}。
- 心跳：每 10 秒发空 PushFrame{f8=gzip(空)}。
- method 名（用于自绘弹幕层与状态说明）：WebcastChatMessage(弹幕) / WebcastMemberMessage(进场) / WebcastSocialMessage(关注) / WebcastGiftMessage(礼物) / WebcastLikeMessage(点赞) / WebcastRoomUserSeqMessage(在线人数，total 在 f3)；其余 Banner / Rank / Stats 忽略。

**推荐 / 分区 / 搜索**

- 无稳定公开 JSON 接口，公开资料稀少；均需 a_bogus + ttwid。需自行用 web_search 持续跟踪或做兜底（用房间短号直接进直播间，不提供列表能力）。

**凭据需求**

- ttwid：匿名可从房间页 Set-Cookie 获得，属客户端票据；
- a_bogus / signature：每条请求现算，时效短，随抖音前端版本变动；
- 账号 Cookie：仅在需要关注 / 账号相关能力时，由用户自行提供。

### 2.5 快手（live.kuaishou.com）

**站点与票据**

- 快手 web 凭证分三个站点：主站 www.kuaishou.com、创作者中心 cp、直播站 live.kuaishou.com，三站票据需分别换取（cookie 中含 passToken 时可换取 cp 票据 kuaishou.web.cp.api_st / api_ph 与直播站票据 kuaishou.live.we*）。
- 登录方式：扫码 / 短信 / 手动粘贴 www.kuaishou.com 的 Cookie 头。
- web 端请求带设备指纹相关签名参数 **kwscode / kwssectoken**，有效期约 6 分钟，需每条请求现算（实现细节属风控，不记录）。

**直播接口（live.kuaishou.com 上）**

- live_api/liveroom/livedetail?principalId={主播ID}：房间详情，响应含 liveStreamId、playUrls；
- live_api/home/list：直播列表 / 推荐；
- live_api/category/classify：分区；
- live_api/gift/list：礼物。
- 短视频侧走 www.kuaishou.com/graphql（operationName 形如 visionVideoDetail / commentListQuery / visionBaseEmoticons），直播侧走 live 站的 REST 而非 graphql。

**房间标识坑**

- 主播主页 id 与直播间 id 是两套；直播间链接形如 https://live.kuaishou.com/u/{id}，房间参数用 **principalId**；live get 返回的 host 链接不能当用户参数用。

**弹幕**

- webSocketInfo 类接口（按 liveStreamId 取 wss 地址与 token）；wss 帧为 protobuf / 二进制，事件含弹幕 / 礼物 / 进场。具体字段需实测确认。

**搜索 / 榜单**

- 未公开；第三方实现中 live search / rank 仍为规划中。

**稳定性评价**

- 匿名可读房间详情与 playUrls 的路径存在，但整套 web 直播接口依赖 Cookie + 短时效指纹签名，搜索 / 榜单类未公开。

### 2.6 YouTube

**官方 API 的边界**

- Data API v3：liveChatMessages.list 需要 liveChatId，而 liveChatId 来自 liveBroadcasts.list(mine=true，需 OAuth) → **只能读自己频道的直播聊天**，第三方频道不可用。liveChatMessages.insert 必须 OAuth2（写操作，API Key 无法替代）。
- 官方 search.list?eventType=live 可用于找正在直播的频道，但需要 API Key 且每次调用消耗 100 units 配额。
- 结论：官方 API 不能支撑「看任意直播 + 读弹幕」的产品形态。

**取流（第三方只能走私有端点）**

- player 响应 streamingData.hlsManifestUrl（形如 https://manifest.googlevideo.com/api/manifest/hls_variant/...）与 streamingData.expiresInSeconds（典型值 21540，约 6 小时）。
- manifest URL 路径参数含 expire/{unix} 与 ip/{client-ip}（在签名 sparams 内）→ **绑定客户端 IP 而非 UA**；刷新策略建议 refreshAt = min(expire, now + expiresInSeconds) - 600s。
- 播放中 403：若已过 expire 则用新 URL 重载，否则换 client 重试。playabilityStatus 需为 OK 或 LIVE_STREAM_OFFLINE 且 videoDetails.videoId 匹配。
- 客户端选择（2026 现状）：web / web_safari 已 SABR-only（需 JS + GVS PO Token）；tv / tv_downgraded / web_embedded 需 JS player 解 signatureCipher 与 /n/{x}/ manifest challenge；**android_vr（client 28，1.65.10）是当前最宽松的免鉴权客户端**（无需 JS player、无需 PO Token）；ios（client 5）直播返回 hlsManifestUrl，但 HLS 在开播约 30 秒后需要 PO Token；mweb 需要 PO Token；android 的 https 被标为 SABR Only。
- PO Token（Proof of Origin）是短时效 token，需附加到 GVS 流 URL 或放进 player 请求体；SABR-only 时响应只有 serverAbrStreamingUrl、无 hlsManifestUrl → 视为该客户端不可用。
- yt-dlp 侧：PO Token 已成为部分客户端必需参数；直播格式新增 SABR（Server Adaptive Bit Rate）协议，yt-dlp 以 formats=sabr_live 启用；格式 URL 约 6 小时过期。

**弹幕（聊天）**

- 第三方实现均走 InnerTube 私有端点 /youtubei/v1/live_chat/get_live_chat（从 watch 页取公开 web API key 与 continuation token），属未公开接口。
- 2025-10 起 Chat Replay 分页机制迁移：由 legacy playerOffsetMs 分页改为 dynamic continuation token。

**局限总结**

- 需登录 / 地区限制 / 年龄限制会体现在 playabilityStatus 与 manifest 缺失上；
- 私有端点 + 客户端指纹 + PO Token 三重不稳定因素，需要随上游变化频繁升级；
- 直播 HLS 分片与 manifest 生命周期短，需在播放器侧做周期性重新取流；
- 弹幕只能靠私有端点，且需自行处理 continuation token 失效与限流。

## 3. 风险

### 3.1 接口变动频率

| 平台 | 变动面 | 观测到的证据 | 预计维护强度 |
|---|---|---|---|
| B站 | 低 | 播放地址有 v1/v2 两代接口并存，旧 /room/v1/Room/playUrl 仍在服务；分区列表、分区房间列表、房间详情多年未变 | 低（季度巡检） |
| 斗鱼 | 中 | 首页推荐已从 JSON 接口退化为 HTML 分片（/japi/webHome/* 等 404）；开放 API（open.douyucdn.cn）仍在服务；播放接口参数随客户端版本号 ver 变化 | 中（月度巡检） |
| 虎牙 | 中 | m.huya.com 移动页 JSON 已失效（改为 SPA）；桌面 SSR 页非浏览器 UA 取不到真实状态；播放信息改由 mp.huya.com 微信端接口提供 | 中（月度巡检） |
| 抖音 | 高 | 弹幕 WS 域名整体更换（webcast3-normal-lf → webcast3-ws-web-lf，旧域名 NXDOMAIN）；签名参数名从 X-Bogus 变为 a_bogus | 高（周级跟踪） |
| 快手 | 高 | 三站点票据体系 + 6 分钟级指纹签名；搜索 / 榜单未公开 | 高（周级跟踪） |
| YouTube | 极高 | 客户端指纹、SABR、PO Token、Chat Replay 分页机制 2025-10 迁移 | 极高（跟随上游升级） |

### 3.2 限流与风控表现

- 斗鱼搜索：searchShow / searchUser / searchVideo / overallSearchV8 高频触发 **IP 级**风控，返回 error 8 / error 9；换 did、换 Cookie、加 X-Requested-With、换 Referer 均无效，冷却数分钟以上。表现是「整段 IP 被拒」而非单账号被拒，因此**共享出口 IP（公司网络、VPN、蜂窝切换）会放大影响**。
- B站：search/type 返回 -412 表示搜索被拦截（Cookies / Wbi 签名不足）；/xlive/web-interface/v1/second/getList 与 second/getListByArea 返回 -352（风控），需改用 /room/v1/area/getRoomList。
- 虎牙：列表 / 分区 / 搜索三个接口实测无风控；mp.huya.com 播放接口未见限流，但依赖特定 UA。
- 抖音 / 快手：签名错误直接握手失败或返回空数据，表现为「无声失败」，排查成本高。
- 通用：所有平台都应做客户端侧限速（列表类 ≤1 req/s、房间类按进入次数、弹幕只维持一条长连），并对 4xx/风控码做指数退避 + 平台级熔断。

### 3.3 凭据生命周期与账号风险

- 匿名可用的能力（无需任何账号）：B站房间 / 播放 / 分区 / 推荐（搜索需 buvid3 + Wbi 签名，仍可匿名）；斗鱼房间 / 播放 / 分区 / 弹幕（游客身份）；虎牙分区 / 列表 / 搜索 / 播放（需 iPhone 微信 UA）。
- 需要用户自行提供凭据的能力：B站弹幕完整字段（SESSDATA）、斗鱼关注 / 榜单、抖音与快手的全部能力（ttwid / Cookie / 签名）、YouTube 账号相关。
- 凭据必须由**用户自行获取并提供**，应用只做本地加密存储与按需注入；不实现任何自动登录、抓包提取、绕过风控的流程。
- 账号级风险：带账号 Cookie 的请求一旦触发风控，后果落在用户账号上（限流 / 短期封禁），因此默认关闭账号态，仅在用户显式开启某项能力时启用。

### 3.4 YouTube 专有风险

- 官方 API 不可用于第三方直播（liveChatId 需 OAuth 且限自有频道），只能走私有端点；
- 取流依赖客户端指纹：web / web_safari 已 SABR-only，android_vr 是当前最宽松的免鉴权客户端，但该状态随时可能变；
- manifest URL 绑定客户端 IP（ip 参数在签名内）→ 切换网络（Wi-Fi ↔ 蜂窝）后旧 URL 失效，必须重新取流；
- 格式 URL 约 6 小时过期（expiresInSeconds 典型 21540），需按 refreshAt = min(expire, now + expiresInSeconds) - 600s 预刷新；
- 地区 / 年龄 / 会员限制体现在 playabilityStatus 与 manifest 缺失上，无法通过技术手段规避，只能如实提示「该直播不可观看」；
- 弹幕走 InnerTube live_chat 私有端点，continuation token 分页机制 2025-10 已迁移，需持续跟进；
- 若采用 yt-dlp 作为取流后端：需接受其频繁升级节奏（PO Token、SABR、n challenge），且 yt-dlp 自身是 Unlicense 项目，作为**外部进程 / 库**引入时需单独做许可证与打包评估。

### 3.5 传输安全取舍（斗鱼弹幕）

- wsproxy.douyu.com 在带 SNI 时 TLS 握手失败（SSLV3_ALERT_HANDSHAKE_FAILURE）。第三方实现的通行做法是关闭 SNI + 放宽 cipher（SECLEVEL=0）+ 不校验证书。
- 在 OkHttp 上意味着自定义 SSLSocketFactory / HostnameVerifier，等于**主动降低传输层安全**（失去证书校验与域名绑定）。需用户拍板，见第 7 节。

### 3.6 合规与许可证风险

- PureLive（wzgrx/PureLive，AGPL-3.0）与 liuchuancong/pure_live（AGPL-3.0）**只可参考设计思路**，不得复制任何代码或原文段落；本项目若为非 AGPL 许可，混入其代码会造成许可证污染。
- 平台接口事实（域名、路径、参数名、字段名）属外部可观测事实，可记录；但不得贴第三方项目源码片段。引用第三方代码时只写仓库 URL + 文件路径 + commit hash。
- fixtures 采集必须只含**匿名可获取**的响应，且脱敏（见第 5 节），不得把真实账号 Cookie / token / 用户标识提交进仓库。
- 直播流地址带时效签名，fixtures 中只保留结构与字段名，不保留可用的签名与真实 CDN 地址。

### 3.7 播放器与协议风险

- FLV 直播流在 ExoPlayer 中不可 seek（官方容器表标注 FLV「不可搜索」），因此进度条只能显示「直播中」与相对偏移，不能做时移回看；
- 虎牙 / 斗鱼 / B站 的 FLV 地址均为 http 明文（虎牙 sFlvUrl 为 http://），在 Android 9+ 默认禁止明文流量，需在 Network Security Config 中按域名放行——这是**降低传输安全**的又一取舍，需与斗鱼 TLS 问题一并拍板；
- 断流恢复依赖重新取流，签名过期后旧地址必然 403，播放器必须能区分「网络断」与「地址过期」。

## 4. 分批建议

### 4.1 建议批次

| 批次 | 平台 | 能力范围 | 主要理由 |
|---|---|---|---|
| v1.0.0 Must | B站 | recommend / areas / search / roomDetail / playUrls / danmakuSource 全量 | 接口最规范、无签名、匿名可用；分区与房间列表稳定；弹幕协议公开资料最完整（16 字节头 + JSON 命令）；有 v1/v2 两代播放接口可互为兜底 |
| v1.0.0 Must | 虎牙 | areas / 列表 / search / roomDetail / playUrls / danmakuSource | 分区、列表、搜索三个接口无 Cookie 无签名、结构稳定；播放地址可匿名从 mp.huya.com 取得（含多线路 + 多码率 + FLV/HLS 双协议）；弹幕为 Tars 二进制但协议稳定且匿名可收 |
| v1.0.0 Must | 斗鱼 | areas / 列表（mixList + 开放 API 兜底）/ roomDetail / playUrls / danmakuSource；search 降级 | 房间、播放、弹幕匿名可用且资料完整；推荐需解析 HTML（不做）；搜索有 IP 级风控（做限速 + 兜底链路，或降级为 Should） |
| v1.0.0 Should 或 1.1 | 抖音 | 仅 roomDetail / playUrls / danmakuSource（无列表能力） | 依赖 ttwid + 每请求现算签名、WS 域名已整体更换过、签名参数名变过；列表 / 分区 / 搜索无稳定公开接口，无法满足 Must 的「关注/热门/分区/搜索」 |
| 1.1 | 快手 | roomDetail / playUrls / danmakuSource | 整套 web 直播接口依赖 Cookie + 6 分钟级指纹签名；搜索 / 榜单未公开；票据分三站换取，用户接入成本高 |
| 1.1（或更晚） | YouTube | playUrls（HLS）+ danmakuSource（私有端点） | 官方 API 不可用；取流受客户端指纹 / SABR / PO Token / IP 绑定 / 地区限制影响；需持续跟随上游升级，维护成本与前三家不在一个量级 |

### 4.2 排序理由（稳定性评分）

| 维度 | B站 | 斗鱼 | 虎牙 | 抖音 | 快手 | YouTube |
|---|---|---|---|---|---|---|
| 列表 / 分区匿名可用 | 高 | 中（开放 API 兜底） | 高 | 低 | 低 | 低 |
| 搜索可用性 | 中（需 Wbi 签名） | 低（IP 风控） | 高 | 低 | 低 | 中（官方 API 需 Key + 配额） |
| 播放地址获取难度 | 低 | 中（auth 签名） | 低（需特定 UA） | 高 | 高 | 极高 |
| 弹幕协议复杂度 | 低（JSON + zlib/brotli） | 中（STT 文本 + 二进制帧） | 中高（Tars 二进制） | 中高（protobuf + gzip + ACK） | 高（protobuf，资料少） | 中（JSON + continuation） |
| 变动频率 | 低 | 中 | 中 | 高 | 高 | 极高 |
| 维护成本估计 | 1x | 1.5x | 1.5x | 3x | 3.5x | 5x |

### 4.3 v1.0.0 落地顺序建议

1. 先做 B站全量（含弹幕层），把 LivePlatform 接口、fixtures 契约测试、播放器与弹幕层打磨到位；
2. 再接虎牙（列表 / 搜索最省事，播放与弹幕需要新解析器）；
3. 最后接斗鱼（播放签名与双 socket 弹幕是主要工作量，搜索按风控情况决定是否降级）；
4. 抖音 / 快手 / YouTube 在 v1.0.0 只保留接口占位与 capabilities 声明，不实现。

## 5. 契约测试方案（脱敏 fixtures）

### 5.1 目标

- 用**离线 fixtures** 锁住每个平台的响应结构与字段语义，使接口实现可在无网络环境下回归；
- 平台接口变动时，由 fixtures 契约测试先失败，而不是由用户在 App 里看到白屏；
- 保证仓库内**永远不出现真实账号数据、可用的签名与可播放的真实流地址**。

### 5.2 fixtures 目录结构

建议放在模块测试资源下，按平台 / 能力 / 场景三层组织：

```
src/test/resources/fixtures/live/
  bilibili/
    recommend/getMoreRecList.page1.json
    areas/areaList.json
    areas/roomList.parent4.cate0.page1.json
    search/searchType.live.page1.json
    roomDetail/get_info.live.json
    roomDetail/get_info.offline.json
    roomDetail/get_info.locked.json
    playUrls/getRoomPlayInfo.flv.avc.qn150.json
    playUrls/getRoomPlayInfo.hls.hevc.qn10000.json
    danmaku/getDanmuInfo.anon.json
    danmaku/frames/auth.bin            # 认证包（脱敏 token）
    danmaku/frames/heartbeat.bin
    danmaku/frames/danmu_msg.zlib.bin  # 压缩普通包
    danmaku/frames/interact_word.brotli.bin
    errors/get_info.-400.json
    errors/search.-412.json
  douyu/
    areas/getLeftNav.json
    areas/mixList.0_0.page1.json
    areas/mixList.2_xx.page1.json
    search/searchShow.page1.json
    search/error8.risk.json
    search/error9.risk.json
    roomDetail/betard.live.json
    roomDetail/gateway.wss.json
    playUrls/getH5PlayV1.rate0.json
    playUrls/getH5PlayV1.rate4.json
    playUrls/websec.getEncryption.json
    danmaku/frames/loginreq.bin
    danmaku/frames/chatmsg.bin
    danmaku/frames/uenter.bin
    danmaku/frames/keeplive.bin
    openapi/game.json
    openapi/live.cid.page1.json
    openapi/room.json
  huya/
    areas/getGameList.json
    areas/getLiveListByPage.gid.page1.json
    search/getSearchContent.json
    roomDetail/profileRoom.live.json
    roomDetail/profileRoom.offline.json
    roomDetail/profileRoom.422.json
    playUrls/stream.flv.rateArray.json
    playUrls/stream.hls.ratio2000.json
    danmaku/frames/wup_getLivingInfo.bin
    danmaku/frames/wup_doLaunch.bin
    danmaku/frames/registerGroup.bin
    danmaku/frames/heartbeat.bin
    danmaku/frames/msgPush_messageNotice.bin
    danmaku/frames/msgPush_userGiftNotice.bin
  douyin/
    roomDetail/webEnter.json
    playUrls/stream_url.flv.json
    playUrls/stream_url.hls.json
    danmaku/frames/pushFrame.chat.bin
    danmaku/frames/pushFrame.needAck.bin
    danmaku/frames/heartbeat.bin
  kuaishou/
    roomDetail/livedetail.json
    playUrls/playUrls.json
    danmaku/webSocketInfo.json
  youtube/
    player/hlsManifestUrl.android_vr.json
    player/sabrOnly.web.json
    player/playabilityStatus.loginRequired.json
    player/playabilityStatus.regionBlocked.json
    chat/get_live_chat.page1.json
    chat/continuation.expired.json
  _meta/
    manifest.json          # 每个 fixture 的来源 URL 形态、采集时间、脱敏规则版本、字段断言摘要
    sanitize-rules.json    # 脱敏规则表（键名 → 替换方式）
```

### 5.3 脱敏规则

统一由一个脚本（建议 tools/live-fixtures/sanitize.*）在入库前处理，规则表写在 _meta/sanitize-rules.json，便于审计：

| 类别 | 匹配方式 | 替换为 |
|---|---|---|
| 房间号 / 主播 uid / 短号 | 字段名白名单 + 黑名单（room_id、roomid、rid、uid、short_id、web_rid、principalId、privateHost、id_str、lPresenterUid、yyid） | 固定占位值（如 10000001、20000002），同一 fixture 内保持一致以便交叉引用 |
| 用户标识 | 昵称、头像、签名、粉丝牌、open_id、sec_uid、user_unique_id、mid、username | 昵称 → user_0001；头像 URL → https://example.invalid/avatar/0001.png；open_id / sec_uid → 32 位固定假串 |
| 时间戳 | live_time、startTime、cst、tt、wsTime、expire、iat、exp、time、updateCacheTime、enc_time | 统一偏移到固定基准（如 2026-01-01T00:00:00Z 对应的 epoch），保留**字段类型与相对差值**（例如 wsTime 与 expire 的差值不变） |
| 签名 / 令牌 | wsSecret、wsAuth、auth、enc_data、rand_str、key、token、signature、a_bogus、X-Bogus、kwscode、kwssectoken、sFlvAntiCode、sHlsAntiCode、sP2pAntiCode、ttwid、SESSDATA、buvid3、passToken、api_st、api_ph、PO Token、continuation token | 全部替换为 REDACTED 或固定长度假串（保持长度与字符集，避免解析器因长度变化误判） |
| 流地址 | rtmp_url、rtmp_live、flv_pull_url、hls_pull_url_map、sFlvUrl、sHlsUrl、multiLine[].url、hlsManifestUrl、serverAbrStreamingUrl、p2pMeta.* | 域名 → https://stream.invalid/...；路径保留结构（{roomId}{quality}.flv）；查询串只保留**参数名**，值全部 REDACTED |
| 文本内容 | 标题、简介、弹幕正文、礼物名 | 标题 → title_0001；弹幕 → danmaku_0001；保留长度量级与字符集（含 emoji / 中文各一例，用于验证渲染与宽度计算） |
| 计数 / 热度 | online、totalCount、ol、hot、numFound | 按固定比例缩放或取整到固定值，避免暴露真实房间数据 |
| Cookie / 请求头 | 整个 Cookie 头、Authorization、Referer 中的敏感参数 | 删除或替换为 Cookie: REDACTED |

要点：

1. **保留结构与类型，不保留值**：字段名、嵌套层级、数组长度量级、类型（string/number/bool）、null 出现位置必须原样保留，否则契约测试失去意义；
2. **保持内部一致性**：同一 fixture 内被交叉引用的 id（房间号 ↔ uid ↔ 流地址里的房间号）必须同步替换，避免解析器因不一致而走到异常分支；
3. **保留「错误分支」**：风控码（斗鱼 error 8 / 9、B站 -412 / -352、虎牙 422）、未开播、回放、加密房间、付费房间等场景都要各留一份 fixture；
4. **二进制弹幕帧**：保留完整字节长度与包头字段，只把 payload 中的昵称 / 房间号 / 时间戳 / token 按同样规则替换；若替换会破坏长度前缀，需同步修正长度字段（脚本内做自洽性校验）；
5. **脱敏后必须重跑解析器**：脚本最后一步用目标解析器跑一遍脱敏产物，解析失败即视为脱敏破坏，阻断入库。

### 5.4 如何保证不把真实账号数据提交进仓库

1. **采集只用匿名请求**：fixtures 采集脚本固定不带任何 Cookie / Authorization；需要凭据才能拿到的响应（如 B站完整弹幕字段、抖音 / 快手）**不入库**，或只入库「匿名态」版本并注明字段缺失。
2. **采集产物先落临时目录**：脚本输出到仓库外（如 /tmp 或 build/fixtures-raw/），脱敏脚本读临时目录、写出到 fixtures 目录，**原始文件永不进入工作区**。
3. **.gitignore 兜底**：忽略 build/fixtures-raw/、*.raw.json、*.har、*.cookies、.env、local.properties 中的凭据文件。
4. **pre-commit 钩子**：提交前扫描 staged 文件，命中即拒绝：
   - 关键字段名 + 非占位值：SESSDATA、ttwid、passToken、api_st、api_ph、buvid3、wsSecret、wsAuth、a_bogus、kwscode、kwssectoken、Authorization、Cookie；
   - 真实域名白名单外的流地址：*.douyucdn2.cn、*.flv.huya.com、*.hls.huya.com、manifest.googlevideo.com、*.kuaishou.com 的播放地址；
   - 高熵长串（长度 ≥ 32 的 base64/hex 且不在占位名单内）；
   - 常见 Cookie 文件扩展名与 HAR。
5. **CI 守卫**：独立 job 跑同一套扫描规则（不依赖本地钩子），对 PR diff 与全仓库各跑一次；命中即失败并打印命中文件与行号。
6. **fixtures 元数据留痕**：_meta/manifest.json 记录每个 fixture 的请求 URL 形态（不含凭据）、采集时间、脱敏规则版本、采集脚本版本，便于追溯与重采。
7. **凭据只进本地加密存储**：用户提供的 Cookie / token 存在应用内加密存储（如 EncryptedSharedPreferences 或 Keystore 封装），不写日志、不写崩溃上报、不进备份（allowBackup 需排除）。

### 5.5 契约测试内容

- **结构断言**：对每个 fixture 断言关键字段存在性与类型（用 JSON Schema 或手写断言），字段缺失即失败；
- **解析器单测**：把 fixture 喂给平台的 DTO 映射层，断言领域模型（Room / Area / PlayUrl / DanmakuEvent）取值正确，包括空值与边界；
- **错误分支单测**：风控码 / 未开播 / 房间不存在 / 加密房间 / 付费房间各自映射到明确的领域错误类型，供 UI 做状态说明；
- **弹幕帧单测**：对二进制 fixture 做解包 → 解压 → 反序列化 → 事件映射的完整链路断言（含包头长度自洽、压缩分支、心跳与 ACK 识别）；
- **回归基线**：fixtures 更新必须伴随「字段变更说明」，并在 PR 描述里写明是平台变动还是采集方式变动。

## 6. ExoPlayer（Media3）验证要点

### 6.1 版本与依赖

- Google Maven 上 androidx.media3:media3-exoplayer 最新稳定版为 **1.11.1**（另有 1.11.0、1.10.1；1.12.0-alpha01 / alpha02 / beta01 / rc01 在测）。建议 v1.0.0 锁定 1.11.1，1.12.0 稳定后再评估。
- 需要一并引入：media3-exoplayer（核心）、media3-exoplayer-hls（HLS）、media3-session（MediaSession / MediaSessionService）、media3-ui（PlayerView）或自绘 UI、media3-exoplayer-rtsp（非必需）。
- **不存在独立的 media3-exoplayer-flv artifact**：官方 Progressive 文档的容器支持表已包含 FLV（注释为「不可搜索」），即 FLV 由 ProgressiveMediaSource + 内置 FlvExtractor 处理，无需第三方扩展。落地前需在真机验证一次（见 6.7）。
- compileSdk 37.0 与 Media3 1.11.1 的兼容性需在首次构建时验证（AGP 版本、desugaring、media3 的 compileSdk 要求）。

### 6.2 FLV

- 用 ProgressiveMediaSource + DefaultHttpDataSource；**FLV 直播流不可 seek**，因此进度条不应提供拖动，只能显示「直播中」与相对直播边缘的偏移；
- 虎牙 / 斗鱼 / B站 的 FLV 地址多为 **http 明文**，需在 Network Security Config 中按域名放行 cleartext（仅限这些 CDN 域名，不做全局放行）——属降低传输安全的取舍，见第 7 节；
- FLV 直播流没有索引，播放器无法预知时长，需按「无限时长」处理，避免进度组件异常；
- 多线路切换：切换线路等于换 URL，需重新 prepare，并尽量保持播放位置（直播场景下直接跳到直播边缘即可）。

### 6.3 HLS

- 用 HlsMediaSource；直播 playlist 需处理 `#EXT-X-PLAYLIST-TYPE:EVENT` / 无 ENDLIST 的情况，播放器会持续跟随；
- 低延迟：HLS 直播的延迟主要来自 playlist 刷新周期与分片时长，优先选平台提供的 HLS 地址中分片更短的一路；
- 断流与 playlist 404：主播下播后 playlist 通常直接失效，需与「地址过期」区分（见 6.5）。

### 6.4 低延迟配置（LiveConfiguration）

- 可用参数：targetOffsetMs（目标落后直播边缘的时长）、minOffsetMs / maxOffsetMs（允许的偏移区间）、minPlaybackSpeed / maxPlaybackSpeed（追帧时允许的变速范围）、setLiveOffsetOverrideMs（强制覆盖偏移，社区反馈在 HLS 延迟明显高于播放器内部估算时用它压延迟）。
- 优先级：MediaItem.Builder.setLiveConfiguration > DefaultMediaSourceFactory 的全局默认 > 其它。
- 建议：默认 targetOffsetMs 取平台常见延迟量级（B站 FLV 约 2–5s，HLS 更长），minPlaybackSpeed 1.0、maxPlaybackSpeed 1.05~1.1，避免追帧造成音画抖动；具体数值需实测。
- 直播场景建议关闭「可调速范围过宽」的默认行为，防止播放器在网络抖动时大幅变速。

### 6.5 断流恢复策略

- 必须区分三类失败：
  1. **网络中断**（DNS / 连接失败 / 读超时）→ 保留当前 MediaItem，指数退避重试；
  2. **地址过期或被拒**（HTTP 403 / 404，多为 wsSecret / wsTime / wsAuth / token 过期）→ 立即重新调用 playUrls 取新地址，再 setMediaItem 重新 prepare；
  3. **主播下播 / 房间不可用**（B站 live_status != 1、虎牙 realLiveStatus != ON、斗鱼房间状态异常）→ 停止重试，进入「直播已结束」状态说明。
- B站可利用弹幕命令 **PLAYURL_RELOAD** 作为「需要重新取流」的信号；虎牙 / 斗鱼无此信号，靠播放错误码 + 定时健康检查（每 30–60s 轮询房间状态）。
- 恢复时保持用户所选清晰度与线路；线路故障按 webPriorityRate / cdn 优先级顺序切换（B站 / 虎牙 / 斗鱼均有多线路）。
- 重试上限与熔断：单房间连续失败 N 次后停止自动重试并提示用户手动重试，避免无限请求触发风控。
- 前后台切换：应用退到后台时若未开启后台播放，应暂停并释放；开启后台播放时保持连接，回到前台直接复用同一 Player 实例（不要重建，避免重复缓冲与弹幕重连）。

### 6.6 画中画（PiP）与 MediaSession 组合

- PiP：minSdk 31 即可使用 PictureInPictureParams.Builder 的 setAutoEnterEnabled（API 31+），配合 setSeamlessResizeEnabled 与 setAspectRatio；进入 PiP 前需把自定义控件（清晰度 / 线路 / 弹幕开关）隐藏或改为 RemoteAction。
- MediaSession：推荐 MediaSessionService + MediaSession，通知栏与系统媒体控制统一由 Media3 负责；自定义命令（切换清晰度 / 线路 / 弹幕开关）通过 setCustomLayout 或自定义 CommandButton 下发。
- 组合注意点：
  1. **单一 Player 实例**：Activity / Service / PiP 必须共用同一个 ExoPlayer，避免两个实例同时播放；
  2. **PiP 与通知的可见性互斥**：进入 PiP 后系统通知仍会显示，需保证通知里的播放/暂停与 PiP 控件状态一致（同一 MediaSession 驱动）；
  3. **前后台与 PiP 生命周期**：onUserLeaveHint / onPictureInPictureModeChanged 中不要重复 prepare；PiP 退出（用户关闭或系统回收）后应回到 App 并保持播放状态；
  4. **前台服务类型**：Android 14+ 后台播放需声明 foregroundServiceType="mediaPlayback" 并在 Service 启动后 5 秒内调用 startForeground；
  5. **弹幕层与 PiP**：PiP 窗口内的弹幕层需按窗口尺寸重算字号与轨道数，或在 PiP 中默认关闭弹幕（建议默认关闭，用户可在设置里开启）；
  6. **屏幕方向与尺寸变化**：PiP / 折叠屏 / 分屏会触发 onPictureInPictureModeChanged 与配置变更，弹幕 Canvas 需按新尺寸重建并清空旧轨道；
  7. **音频焦点**：后台播放需处理音频焦点丢失（暂停）与耳机拔出（暂停）。
- 已知问题：androidx/media issue #1937（直播流 + IMA 广告时 AdsMediaSource 报 UnrecognizedInputFormatException）——本项目不接入广告，可作为「直播流不要与非直播 MediaSource 混用」的参考。

### 6.7 落地前必须实测的清单

1. Media3 1.11.1 + compileSdk 37.0 首次构建是否通过；
2. B站 FLV / HLS、斗鱼 FLV、虎牙 FLV / HLS 各取一路，在真机（Android 12 / 14 / 16 各一台）验证：起播时间、延迟、卡顿率、长时间（≥30 分钟）稳定性；
3. FLV 是否确实由内置 FlvExtractor 处理（不引入第三方扩展）；
4. http 明文流是否需 Network Security Config 放行，放行域名清单是否最小化；
5. 地址过期后重新取流 + setMediaItem 的恢复路径是否无感（不闪退、不黑屏过久）；
6. 断网 / 切网 / 飞行模式下的错误文案是否可读；
7. PiP 进入 / 退出 / 关闭、通知栏控制、锁屏控制的组合行为；
8. 后台播放 30 分钟后的内存与耗电，以及进程被回收后的恢复；
9. 多线路 / 多清晰度切换时的音画连续性；
10. 弹幕层在 PiP、分屏、折叠屏下的重排与性能（Canvas 帧率、同时在线弹幕条数上限）。

## 7. 待确认问题（请拍板）

> 每题给出选项与本文建议；未拍板前按「建议」实现，但涉及安全取舍与范围的两题（Q1、Q2、Q3）必须先确认。

**Q1. 斗鱼弹幕的 TLS 降级是否接受？**（安全取舍）

- 背景：wsproxy.douyu.com 带 SNI 时握手失败，第三方实现普遍关闭 SNI + 放宽 cipher（SECLEVEL=0）+ 不校验证书。
- A. 接受，仅对该域名生效，并在设置里提供开关（默认开）——建议；
- B. 不接受，斗鱼弹幕降级为 Should 或不做，v1.0.0 只做 B站 / 虎牙弹幕；
- C. 先实测是否有不降级的可行组合（如换端口 / 换网关域名），实测后再定。

**Q2. http 明文直播流是否允许放行？**（安全取舍）

- 背景：虎牙 sFlvUrl / sHlsUrl 为 http://，斗鱼 / B站部分线路也是明文；Android 9+ 默认禁止明文流量。
- A. 允许，仅在 Network Security Config 中按 CDN 域名白名单放行（不做全局 cleartext）——建议；
- B. 只用 https 线路（若平台提供），不可用时提示「该线路不支持加密」；
- C. 不接受，放弃明文流平台（会直接影响虎牙 / 斗鱼可用性）。

**Q3. v1.0.0 平台范围确认**

- 建议：B站 + 虎牙 + 斗鱼 为 Must；抖音 / 快手 放 Should 或 1.1；YouTube 推 1.1。
- 需要确认：抖音是否必须在 v1.0.0 出现（若必须，则只能提供「房间详情 + 播放 + 弹幕」，无法满足 Must 的关注 / 热门 / 分区 / 搜索）。

**Q4. 斗鱼搜索是否降级？**

- 背景：searchShow 等接口高频触发 IP 级风控（error 8 / 9），冷却数分钟。
- A. 降级为 Should，用 getSearchRec → cid → 分区房间列表 → 标题本地过滤兜底——建议；
- B. 保留 searchShow，但严格限速（≥2s/次）+ 熔断 + 明确错误文案；
- C. v1.0.0 不做斗鱼搜索。

**Q5. B站搜索是否纳入 Must？**

- 背景：/x/web-interface/wbi/search/type 需要 Wbi 签名 + buvid3 Cookie，签名实现与维护有成本，且 -412 拦截常见。
- A. 纳入 Must，实现 Wbi 签名 + 匿名 buvid3——建议（否则 B站缺搜索，与计划书 Must 不符）；
- B. 放 Should，v1.0.0 只做分区 + 推荐 + 房间。

**Q6. 账号登录（Should）v1.0.0 是否做？**

- 建议：v1.0.0 只定义 CredentialProvider 接口与本地加密存储，不做登录 UI 与账号能力；B站弹幕在未登录时字段受限（mid=0、用户名打码）需在 UI 上说明。
- 需要确认：是否接受 v1.0.0 的 B站弹幕为「匿名态」；抖音 / 快手若进 v1.0.0 则必须依赖用户提供的 Cookie，是否接受。

**Q7. 清晰度与线路策略**

- 默认清晰度：最高档（用户可改）？还是按网络类型自动（蜂窝降一档）？——建议默认最高档 + 记住用户选择；
- 线路：自动故障切换（按平台优先级）+ 允许手动选择？——建议自动 + 手动入口；
- 斗鱼「原画可能别名到蓝光」需在 UI 上如实显示实际档位（以 actual_rate 为准）。

**Q8. 弹幕层范围**

- v1.0.0 是否只做「弹幕文本 + 进场 / 礼物 / SC 提示」，不做礼物特效与粉丝牌样式？——建议只做文本 + 轻量提示；
- 同时在线弹幕条数上限、滚动速度（按时间计速）、屏蔽规则（关键词 / 等级 / 重复合并）是否 v1.0.0 做；
- PiP 中是否显示弹幕（建议默认关）。

**Q9. Should 项的取舍**

- 小窗（应用内悬浮窗）与系统 PiP 是否都做？——建议 v1.0.0 只做系统 PiP；
- 分段录制：涉及存储权限、后台服务、文件管理，建议推 1.1；
- 开播提醒：建议推 1.1（需评估轮询频率与耗电，倾向 WorkManager 周期任务 + 关注列表缓存）。

**Q10. fixtures 采集与更新方式**

- 建议：本地手动采集（脚本在 tools/ 下，匿名请求，原始产物落仓库外）→ 脱敏 → 提交；CI 只跑离线契约测试，不发真实请求；
- 需要确认：是否允许 CI 定时重采（会持续打平台接口并可能触发风控）——建议不允许。

**Q11. 真实请求冒烟（nightly）**

- 建议：仅手动触发、低频（每周一次）、严格限速、单房间单次，不作为 CI 门禁；
- 需要确认是否需要，以及由谁在什么网络环境执行（避免污染出口 IP 风控记录）。

**Q12. Media3 版本锁定**

- 建议锁定 1.11.1（最新稳定），1.12.0 稳定后再评估；
- 需要确认：是否接受在 v1.0.0 期间不升级 Media3 小版本（安全补丁除外）。

**Q13. 「热门 / 推荐」的统一语义**

- B站有 getMoreRecList、斗鱼有 mixList/0_0（全站最热）、虎牙无独立推荐接口（只有分区列表 + recommendStatus 字段）。
- 建议：LivePlatform.recommend 允许各平台返回「平台原生推荐位」，首页展示按平台分区聚合，不强行统一为同一算法。

**Q14. 虎牙弹幕域名与匿名收弹幕**

- cdnws.api.huya.com 与 wsapi.huya.com 两个域名都需实测确认（本文两者都记录）；
- 匿名游客（不填 lUid / sCookie / sGuid）即可收弹幕，是否接受 v1.0.0 不做虎牙登录？——建议接受。

**Q15. YouTube 方案**

- A. 推 1.1，走私有端点（InnerTube）自实现取流 + 弹幕，接受持续维护成本——建议；
- B. 推 1.1，但取流依赖 yt-dlp（需单独评估其许可证与打包方式，以及后台进程常驻的稳定性）；
- C. 不做 YouTube（官方 API 无法支撑第三方直播）。

## 附录 A. 来源清单

> 只记录仓库 URL + 文件路径 + commit hash，不含任何第三方源码片段。

**接口事实（可引用）**

- bilibili-API-collect（镜像）：https://github.com/pskdje/bilibili-API-collect ，commit 271b123a083698bf576101c21f534b3418768a43（main，2026-12 读取）；文件 docs/live/info.md、docs/live/live_stream.md、docs/live/danmaku.md、docs/live/recommend.md、docs/live/live_area.md、docs/live/message_stream.md、docs/search/search_request.md、docs/search/search_response.md、docs/search/hot.md、docs/search/suggest.md。
- 斗鱼接口逆向文档：https://gitcode.com/dz56dz/douyu-api ，文件 README.md（2026-10 实测可用；该仓库未固定 commit，引用时建议补 commit hash）。
- stream-rec（MIT）：https://github.com/stream-rec/stream-rec ，commit 55dc6a1c3da485985d1f411496cdbe37de698b9b；文件 platforms/src/main/kotlin/github/hua0512/plugins/huya/download/HuyaExtractorV2.kt、.../HuyaExtractor.kt、.../huya/danmu/HuyaDanmu.kt、.../huya/danmu/HuyaSocketCommand.kt、.../huya/danmu/HuyaCmds.kt、.../huya/msg/HuyaPushMessage.kt（虎牙播放地址与弹幕协议事实）。
- cv-cat/catbus（MIT）：https://github.com/cv-cat/catbus ，commit e637cb43078cbe776313ac3500cf0646c2a7b843（读取 docs/platforms/kuaishou.md 时）；当前 master 为 3577fae19dc9f52c484c4c16a562006a7d761001；另参考 PR https://github.com/cv-cat/catbus/pull/85 。
- SoraYjy/DanmuFree（MIT）：https://github.com/SoraYjy/DanmuFree ，commit e475d6afea8147c96cd0f2d8444f7f8de51d593b（main，2026-12 读取）；文件 DOUYIN_PLAN.md（抖音房间解析、WS 域名、包格式事实）。
- amagi（docs.rs，未核对许可证，仅用于读取端点事实）：https://docs.rs/amagi/latest/src/amagi/platforms/kuaishou/api/builder.rs.html 。
- pc035860/YCS：https://github.com/pc035860/YCS ，commit a4802d037307464fefa48b4591bd4b5c30d111b9（Chat Replay 分页迁移说明）；当前 master 为 2e5c1f5b3f3f9ea586183c7a0b8f56664f663923。
- milika/SmartTubeIOS：https://github.com/milika/SmartTubeIOS ，commit 6bd85d39ab9458b3dc2582597dc7ed10c2fd8dce；文件 docs/research/yt-dlp.md（YouTube 客户端 / PO Token / SABR 事实）。
- christosk92/WaveeMusic：https://github.com/christosk92/WaveeMusic ，commit 95fce468d6e4bd568792f8989e937560058b5bd8；文件 docs/guide/playback-modules.md（manifest 过期与刷新策略事实）。
- yt-dlp PO Token 说明：https://forgejo.it/fenix/yt-dlp/wiki/PO-Token-Guide ；SABR 直播格式：yt-dlp PR #13515。

**播放器与系统文档**

- Media3 Progressive（含 FLV 容器支持表，最后更新 2026-12-04）：https://developer.android.com/media/media3/exoplayer/progressive
- Media3 直播（LiveConfiguration）：https://developer.android.com/media/media3/exoplayer/live-streaming
- Media3 版本：https://dl.google.com/dl/android/maven2/androidx/media3/media3-exoplayer/maven-metadata.xml （最新稳定 1.11.1）
- 已知问题：https://github.com/androidx/media/issues/1937

**仅作行为事实交叉核对、禁止引用其文字与代码（AGPL-3.0）**

- https://github.com/wzgrx/PureLive （AGPL-3.0）
- https://github.com/liuchuancong/pure_live （AGPL-3.0）

**本机实测记录**

- 2026-12-08 在本机用 curl 实测：B站分区列表 / 分区房间列表 / 房间详情 / getRoomPlayInfo / getDanmuInfo；斗鱼 getLeftNav / mixList / betard / gateway / 开放 API；虎牙 getGameList / getLiveListByPage / getSearchContent / mp.huya.com profileRoom；抖音 live.douyin.com 房间页与 web enter。
- 失效接口实测记录：斗鱼 /japi/webHome/* 等 404；B站 second/getList 与 second/getListByArea 返回 -352；虎牙 m.huya.com/api/* 返回 HTML、live.huya.com/api/getStreamInfo 返回 404、桌面 SSR 页非浏览器 UA 下 TT_ROOM_DATA 恒为 OFF。