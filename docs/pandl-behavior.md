# PanDL / link-downloader 行为调研（M3 文件 Tab 前期调研）

- 调研日期：2026-12-08
- 调研对象：
  - PanDL（cloud-drive-link-parsing）https://github.com/MoyerZhang-Claude/cloud-drive-link-parsing ，版本 0.6.1
  - link-downloader https://github.com/MoyerZhang-Claude/link-downloader ，README 471 行
- 调研方式：读两个仓库的 README，并对 PanDL 做只读浏览，只记录**行为与外部可观测事实**（支持的网盘、链接形态、公开接口的域名/路径/关键参数与字段名、流程步骤、限制与风控表现）。
- 许可证红线执行情况：**本文档不包含任何来自这两个仓库的源码片段、函数或类结构**。凡是需要读源码才能确定的实现细节，一律写「需自行实现，行为参考：xxx」。
- 许可证事实：
  - **PanDL 仓库根目录没有 LICENSE 文件**（无许可证 = 默认保留所有权利，不能复用其代码）。
  - link-downloader 仓库有 LICENSE，为 **GNU GPL-3.0**（Copyright (C) 2026 MoyerZhang-Claude），其 README 明确写「网盘部分来自 PanDL」。

---

## 1. 结论摘要

1. **形态**：PanDL 不是库也不是 SaaS，而是 Go 写的**桌面应用**（Wails v3 + WebView2），另有安卓版，并可通过编译标签编出 server 模式（默认 8080，端口可用环境变量改）。它的核心是三层：网盘 Provider（各家接口适配）+ 下载引擎（多连接/续传/校验）+ 任务队列（含临时转存清理）。
2. **支持的网盘**：百度网盘、夸克网盘、123 云盘、Mega，外加普通 http/https 直链。
3. **「无需登录」不成立（对网盘部分）**：link-downloader README「网盘分享」一节明确写「百度网盘、夸克网盘、123云盘需要登录才能下载（Mega 不用）」。实际情况是：
   - **只有 Mega 真正免登录**（文件链接与文件夹链接都能直接下）。
   - 百度 / 夸克 / 123 的**分享解析与文件列表可以匿名**（PanDL 用空 cookie 或不带 token 请求），但**取下载直链必须登录**。
   - **夸克还必须临时转存**：夸克只允许下载自己网盘里的文件，别人的分享要先转存到自己网盘再下载。
4. **「无需会员」基本成立**：软件本身免费、不要求付费会员。但下载速度受账号权益影响——百度按账号会员等级决定连接数（SVIP 多连接实测跑满 100M 宽带，非会员只用 1 条连接以避免风控）；123 有「分享者提取流量包」规则（下载别人的分享消耗分享者的流量包）。
5. **必须登录 / 必须转存一览**：
   - 百度：必须登录；不需转存（PanDL 未实现转存回退）；有图片验证码风险。
   - 夸克：必须登录；**必须临时转存**（自己的分享除外）。
   - 123：必须登录；正常不转存，仅在分享者提取流量包不足时自动转存。
   - Mega：免登录、免转存。

---

## 2. 支持的网盘清单

| 网盘 | 分享链接形态 | 是否需登录 | 是否需临时转存 | 会员 / 限速限制 | 直链可用性 | 备注 |
| --- | --- | --- | --- | --- | --- | --- |
| 百度网盘 | `https://pan.baidu.com/s/1XXXX`；或 `https://(pan\|yun).baidu.com/(share\|wap)/init?surl=XXXX`；提取码 4-8 位（`?pwd=` 或文案「提取码：xxxx」） | 列表可匿名；**下载必须登录**（App 扫码，备用粘贴 BDUSS/STOKEN） | 不需要（PanDL 明确未实现转存回退） | 有：按账号会员等级决定连接数，SVIP 多连接、非会员 1 条连接 | `dlink` 直链，带签名与有效期，需登录态 + bdstoken + sign/timestamp 才能取 | 提取码校验阶段与下载阶段都可能弹图片验证码；提取码试错过多会被要求验证码 |
| 夸克网盘 | `https://pan.quark.cn/s/ID`；提取码可选 | 列表可匿名（换 stoken 不带 cookie）；**下载必须登录**（App 扫码，备用粘贴完整 cookie） | **必须**（只允许下载自己网盘里的文件）：转存到「PanDL临时转存（可删除）」文件夹 → 下载 → 自动删除；转存前检查剩余空间；自己的分享直接下原文件不转存 | 未见明确限速记录；空间不足时转存失败 | `download_url` 直链；必须用**电脑客户端 UA** 取（网页 UA 下载大文件被拒，错误码 23018）；下载服务器校验 `__puus` cookie，缺失返回 412/403 | 下载后按下载服务器（阿里云 OSS）响应头里的 CRC64 校验 |
| 123 云盘 | `https://(www.)?(123pan.com\|123pan.cn\|123684.com\|123865.com\|123912.com\|123592.com)/s/ID`；或 `https://<数字>.share.123pan.cn/123pan/ID`；提取码可选 | 列表可匿名；**下载必须登录**（App/微信扫码，备用粘贴网页版 authorToken） | 正常不转存；**分享者提取流量包不足（错误码 5113）时自动转存**到自己网盘再下载 | 有：下载别人的分享会消耗**分享者**的提取流量包；分享的是自己网盘里的文件时改走「下载自己的文件」，不消耗分享流量 | `redirect_url` 直链，需 Bearer token；下载时要带 Referer（直链的 scheme://host/） | 按 123 记录的 Etag（MD5）校验下载结果 |
| Mega | `https://mega.(nz\|co.nz\|io)/(file\|folder)/8位ID#key`；旧式 `https://mega.nz/#F!ID!key` | **不需要** | 不需要 | 有：账号流量配额（接口错误码 -17 表示配额用完）；但匿名链接不涉及登录 | 官方 API 返回 `g` 直链 + `e` 过期秒数；文件内容需用链接 # 后的密钥边下边解密 | 文件夹链接也能直接下载；下载后按 MAC 做完整性校验 |
| 普通直链 | 任意 http/https 链接 | 不需要 | 不需要 | 取决于源站 | 直接用；先探测大小、是否支持 Range、文件名 | 不支持 Range 时退化为单连接；401/403 时尝试补 Referer |

---

## 3. 聚合提取流程（行为级）

### 3.1 通用六步

1. **链接识别**：粘贴整段分享文案，自动找出百度/夸克/123/Mega 的链接，并从文案里提取提取码（关键词：提取码、访问码、密码、passcode、pwd、code；4-8 位字母数字）或 Mega 密钥（关键词：密钥、key；22-43 位字符）。可一次粘贴多个链接。
2. **打开分享**：缺提取码或提取码错误时弹窗让用户输入；向对应网盘换取「分享访问凭据」（百度 randsk、夸克 stoken、123 直接带 SharePwd）。
3. **列目录**：拿到分享根目录文件树；大文件夹并发读取子目录（PanDL 并发 3 个）并显示进度，可中途停止。
4. **选文件**：可勾选单个文件或整个文件夹，按分享里的目录结构保存。
5. **解析直链**：这一步才需要登录；必要时先临时转存；取到的直链带有效期，任务里持久化临时文件 ID 以便地址过期时复用（不重复转存）。
6. **下载与收尾**：多连接分段下载、断点续传、失败重试、地址过期自动刷新、下载后校验（MD5 / CRC32 / CRC64 / Mega MAC）、删除临时转存文件并清理。

### 3.2 百度网盘（网页端私有接口，无公开文档）

- 域名：`https://pan.baidu.com`（登录相关 `https://passport.baidu.com`）
- 打开分享：用**独立空 cookie jar**（即匿名），先 `GET /s/{surlFull}` 拿基础 cookie。
- 提取码校验：`POST /share/verify?surl={surl}&t={毫秒时间戳}&channel=chunlei&web=1&app_id=250528&clienttype=0`，Referer `/share/init?surl={surl}`，表单 `pwd`、`vcode`、`vcode_str`；响应字段 `errno`、`randsk`（randsk 后续作为 sekey 放进下载请求的 extra）。
- 图片验证码：`GET /api/getcaptcha?channel=chunlei&clienttype=0&web=1&app_id=250528&prod=...`，响应字段 `vcode_img`、`vcode_str`；图片地址来自 `pan.baidu.com/genimage?...` 或 `wappass.baidu.com/genimage?...`；最多重试 3 次。
- 根目录列表：`GET /share/list?web=5&app_id=250528&desc=1&showempty=0&page={n}&num=100&order=time&shorturl={surl}&root=1&view_mode=1&channel=chunlei&clienttype=0`，Referer `/s/{surlFull}`；响应 `errno`、`title`、`share_id`、`uk`、`list[{fs_id, isdir, size, server_filename, path, server_mtime, category}]`；每页 100。
- 子目录列表：`GET /share/list?web=1&page={n}&num=100&dir={serverPath}&channel=chunlei&app_id=250528&clienttype=0`。
- **下载（必须登录）**三步：
  1. `GET /api/loginStatus?clienttype=0&app_id=250528&web=1&channel=chunlei` → `login_info.bdstoken`
  2. `GET /share/tplconfig?surl={surl}&fields=sign,timestamp&channel=chunlei&web=1&app_id=250528&clienttype=0` → `data.sign`、`data.timestamp`
  3. `POST /api/sharedownload?app_id=250528&channel=chunlei&clienttype=0&web=1&sign=&timestamp=&bdstoken=`，表单 `encrypt=0`、`extra={"sekey":...}`、`fid_list=[fs_id]`、`primaryid=share_id`、`uk`、`product=share`、`type=nolimit`；响应 `errno`、`show_msg`、`errmsg`、`list[{dlink, size}]`，`dlink` 即直链。
- 会员权益查询：`GET /rest/2.0/membership/user?clienttype=0&app_id=250528&web=1&channel=chunlei&method=query`，字段 `vip_level`、`vip_type`、`current_level`、`current_product`、`product_infos`、`level_info`、`detail_cluster`（用于决定连接数）。
- 登录：`passport.baidu.com` 的 `/v3/login/api/auth/?return_type=5&tpl=netdisk&u=...` 与 `/v3/login/main/qrbdusslogin?channel_id=&gid=&tt=&_=`（二维码轮询）；备用方式：粘贴 BDUSS / STOKEN。
- 错误码：`0` 成功；`-9` 提取码错误；`-62`/`-63` 提取码试错太多需验证码；`-12` 校验阶段要验证码；`-20` 下载阶段要验证码；`-6` 登录过期；`2`/`105`/`115`/`117`/`140`/`145`/`-21` 分享不存在或失效；缺 bdstoken 时分享下载接口返回 `9019`（need verify）。

### 3.3 夸克网盘（网页端私有接口）

- 域名：接口 `https://drive-pc.quark.cn/1/clouddrive`；页面 `https://pan.quark.cn`；登录 `https://uop.quark.cn`
- 公共查询参数：`pr=ucpro&fr=pc&uc_param_str=`；请求头 Referer/Origin 为 `https://pan.quark.cn`；统一响应 `{status, code, message, data, metadata._total}`。
- 提取码换分享令牌（可无 cookie）：`POST /share/sharepage/token?pr=ucpro&fr=pc`，JSON `pwd_id`、`passcode` → `data.stoken`。错误码：`41006` 或 HTTP 404 = 分享失效；`41007`/`41008` 或 message 含「提取码/密码」= 提取码错误。
- 分享目录列表（可无 cookie）：`GET /share/sharepage/detail?pr=ucpro&fr=pc&pwd_id=&stoken=&pdir_fid=&force=0&_page=&_size=100&_fetch_banner=0&_fetch_share=0&_fetch_total=1&_sort=file_type:asc,file_name:asc` → `data.list[{fid, file_name, dir, size, share_fid_token, updated_at}]`。
- 登录后先刷新 cookie：`GET /member?pr=ucpro&fr=pc&uc_param_str=&fetch_subscribe=true&_ch=home&fetch_identity=true`（顺带拿会员与容量信息）。`__puus` 由网盘接口下发并定期更换，**下载服务器必须校验它**，缺失返回 412/403。
- 临时转存：`POST /share/sharepage/save?pr=ucpro&fr=pc&uc_param_str=&__dt=&__t=`，JSON `fid_list`、`fid_token_list`、`to_pdir_fid`、`pwd_id`、`stoken`、`pdir_fid`、`scene=link` → `data.task_id`；返回码 `41017` 表示「自己的分享」，此时不转存、直接下网盘里的原文件。
- 转存任务轮询：`GET /task?pr=ucpro&fr=pc&uc_param_str=&task_id=&retry_index=` → `data.save_as.save_as_top_fids`（转存后自己网盘里的新文件 ID）。
- 自己网盘目录：`GET /file/sort?pr=ucpro&fr=pc&uc_param_str=&pdir_fid=&_page=&_size=100&_fetch_total=1&_fetch_sub_dirs=0&_sort=file_type:asc,updated_at:desc` → `data.list`；新建临时文件夹 `POST /file?`（`pdir_fid=0`、`file_name`、`dir_path`、`dir_init_lock`）→ `data.fid`。
- **取直链**：`POST /file/download?pr=ucpro&fr=pc&uc_param_str=&sys=win32&ve=2.5.56`，JSON `fids:[fid]`，**User-Agent 必须是夸克电脑客户端 UA**（含 `quark-cloud-drive/2.5.56`、Electron 版本串）→ `data.download_url`。用网页 UA 下载大文件会被拒（错误码 `23018`）。
- 删除临时文件：`POST /file/delete?pr=ucpro&fr=pc&uc_param_str=`，JSON `action_type=2`、`filelist`、`exclude_fids`。
- 登录：`uop.quark.cn/cas/ajax/getTokenForQrcodeLogin?client_id=532&v=1.2&request_id=` → `uop.quark.cn/cas/ajax/getServiceTicketByQrcodeToken?client_id=532&v=1.2&request_id=&token=`（拿 `service_ticket`）→ 用票据访问网盘换取登录 cookie（`__pus`、`__puus`）；账号信息 `/account/info?fr=pc&platform=pc` 与 `/account/info?st=`（字段 `nickname`、`member_type`、`total_capacity`、`use_capacity`）。扫码这一步拿不到 `__puus`，必须再调一次网盘接口才会下发。备用方式：粘贴完整 cookie（形如 `__pus=…; __puus=…`）。
- 登录失效判定：HTTP 401、code `31001`、或 message 含 login / 登录。
- 校验：下载服务器（阿里云 OSS）在响应头给出整个文件的 CRC64（`X-Oss-Hash-Crc64ecma`），下完按它校验。

### 3.4 123 云盘（接口风格规整，但同样无公开文档）

- 域名：接口 `https://www.123pan.cn/b/api`；登录 `https://login.123pan.com/api`；Referer `https://www.123pan.com/`
- 固定请求头：`platform: web`、`App-Version: 3`、浏览器 UA；登录后 `Authorization: Bearer <token>`；统一响应 `{code, message, data}`。
- 分享目录列表（**匿名**，不带 token）：`GET /share/get?limit=100&next=1&orderBy=file_name&orderDirection=asc&shareKey=&SharePwd=&ParentFileId=&Page={n}&event=homeListFile&operateType=1` → `{Next, Expired, InfoList[{FileId, FileName, Type, Size, Etag, S3KeyFlag, UpdateAt}]}`。
- 分享文件直链（**必须登录**）：`POST /share/download/info`，JSON `shareKey`、`SharePwd`、`etag`、`fileId`、`s3keyFlag`、`size` → `data`（可能再包一层参数）→ `redirect_url`；下载时带 Referer 为直链的 `scheme://host/`。
- 自己网盘文件直链：`POST /file/download_info`，JSON `driveId:0`、`etag`、`fileId`、`fileName`、`s3keyFlag`、`size`、`type:0`。判断方式：从 `S3KeyFlag` 解析出文件 owner UID，与登录账号 UID 一致就走这条（不消耗分享提取流量）。
- 错误码：`0` 成功；`401` 登录过期；`5113` 分享者的提取流量包不足 → 自动改走临时转存（消耗自己的下载流量）。
- 临时转存：`POST /restful/goapi/v1/file/copy/save`（返回 `taskID`）→ `GET /restful/goapi/v1/file/copy/save/get?taskID=`（轮询）；列自己目录 `GET /file/list/new?`；删除 `POST /file/trash`；流程中还会用到 `/file/upload_request`。临时文件字段（临时文件 ID、临时 S3KeyFlag）随任务持久化，地址过期时复用不重复转存。
- 登录：`login.123pan.com/api` 的 `/user/qr-code/generate`（返回 `url`、`uniID`）→ `/user/qr-code/wx_code`（轮询，字段 `wxCode`、`loginStatus`、`scanPlatform`、`login_type`）→ `/user/sign_in`（换 token）；校验用 `GET /b/api/user/info`；备用方式：粘贴网页版 authorToken。
- 校验：`Etag` 形如 MD5 时按 MD5 校验下载结果。

### 3.5 Mega（官方 API，唯一真正免登录）

- 接口：`POST https://g.api.mega.co.nz/cs?id={递增序号}`，文件夹请求再加 `&n={folderID}`；请求体是**单元素 JSON 数组**。
- 文件信息：`{"a":"g","p":fileID,"ssm":1}` → `s`（大小）等。
- 文件夹节点：`{"a":"f","c":1,"ca":1,"r":1}`（带 `n=folderID`）→ `f[{p, t, a, k, s}]`（`t` 区分文件/文件夹，`a` 为加密属性，`k` 为节点密钥，`s` 为大小）。
- 下载地址：`{"a":"g","g":1,"ssl":2,"p":fileID}` 或 `{"a":"g","g":1,"ssl":2,"n":nodeID}` → `g`（直链）、`s`、`at`、`e`（过期秒数）。
- 错误码：`-3` 服务器繁忙、`-9` 文件不存在或已删除、`-17` 流量配额已用完；可重试：`-3`/`-4`/`-6`/`-18`；永久错误：`-2`/`-8`/`-9`/`-11`/`-14`/`-16`；请求失败按指数退避最多重试 6 次。
- 密钥来自链接 `#` 之后；文件名等属性需要解密后才能读；下载后按 MAC 做完整性校验。
- **需自行实现**：Mega 的密钥派生、属性解密、CTR 解密与 MAC 校验（行为参考：PanDL 的 mega provider；也可参考公开的 MEGA SDK / megatools 文档，需自行评估其许可证）。

### 3.6 普通直链

- 先探测 `Content-Length`、`Accept-Ranges`、`Content-Disposition`（文件名）；不支持 Range 时退化为单连接。
- 401/403 时尝试补 Referer 重试；`429`/`503`/`509` 视为限流，按可重试处理；其他 4xx 视为永久失败。

---

## 4. 与 link-downloader 的关系

| 维度 | PanDL | link-downloader |
| --- | --- | --- |
| 定位 | 专注**网盘**下载：Provider 适配、提取码、登录、临时转存、校验、任务队列 | 全能下载器：**视频 / 图文帖 / 磁力种子 / Telegram 频道** + 网盘 |
| 技术栈 | Go（Wails v3 桌面 + 安卓 + 可选 server 模式） | Python 桌面应用（PySide6/Qt）+ 安卓版；视频解析主要靠 yt-dlp，抖音/快手/B站为自研解析，磁力用 anacrolix/torrent |
| 网盘部分 | 本体 | `pan/` 目录**内含 PanDL 的 Go 源码副本**，编译成 `pan-engine.exe` 后台运行；README 明写「网盘部分来自 PanDL」 |
| 关系 | 上游 | 下游：2.0 起由「视频解析下载器」与「PanDL 网盘下载器」合并改名 |
| 账号 | 凭证用 Windows DPAPI 存在 `%APPDATA%\PanDL\accounts.dat`，安卓用 Keystore | 网盘登录信息用 DPAPI 存在 `%APPDATA%\VideoDownloader\pan`；用过 PanDL 会自动复制账号；网站登录 cookies 存数据目录 `cookies\` |
| 许可证 | **无 LICENSE 文件** | **GPL-3.0**（README 写明：分发修改版必须同样以 GPL-3.0 公开完整源码并保留署名） |

对我们的意义：网盘行为的唯一参考来源就是 PanDL；**只学行为、不复制代码**。PanDL 无许可证意味着它的代码默认不可复用（即便 link-downloader 以 GPL 分发了包含它的那份）。

---

## 5. 风险与限制（事实记录）

1. **接口稳定性**：百度 / 夸克 / 123 用的都是网页端或客户端的私有接口，没有公开文档与稳定性承诺，字段与错误码随时可能变。PanDL 自身也在持续修补（0.5.0 → 0.6.1 期间就新增了 123 转存回退、百度验证码等）。
2. **风控表现**：
   - 百度：提取码试错过多会要求图片验证码（`-62`/`-63`），校验阶段（`-12`）与下载阶段（`-20`）都可能弹验证码；PanDL 为避免风控，非会员账号只开 1 条连接。
   - 夸克：网页 UA 下载大文件被拒（`23018`），需伪装电脑客户端 UA；下载服务器校验 `__puus`，缺失返回 412/403，且该 cookie 会定期更换。
   - 123：下载别人的分享消耗**分享者**的提取流量包，包不足时返回 `5113`，只能改走转存。
   - Mega：匿名有流量配额（`-17`）。
3. **直链有效期**：百度 `dlink`、123 `redirect_url`、夸克 `download_url`、Mega `g` 都是带有效期的临时地址，需要「过期自动刷新」；PanDL 的做法是把临时文件 ID 写进任务，地址过期时复用而不重复转存。
4. **临时转存会动用户网盘**：
   - 夸克**必然**写入「PanDL临时转存（可删除）」文件夹，下载完再删除；转存前检查剩余空间。
   - 123 在 `5113` 时转存。
   - 清理失败会留下残留。PanDL 的兜底：清理失败记入「待清理」队列，启动时与每 10 分钟重试；启动时扫描临时文件夹，删除无任务引用且超过 2 小时的残留；删除任务前先记录清理意图；123 同一实例转存串行、只认领本次新增的文件 ID（避免误删）。
5. **账号凭证安全**：三家网盘都要长期保存登录态（BDUSS/STOKEN、Bearer token、cookie）。PanDL 桌面用 DPAPI、安卓用 Keystore 加密保存。
6. **与平台条款可能的冲突（仅记录事实）**：这些接口是各网盘网页/客户端的私有接口；自动化批量调用、伪装客户端 UA（夸克）、为规避风控而限制连接数（百度非会员）、以及「临时转存再删除」这类写入用户网盘的操作，都可能与各平台的服务条款或使用规范冲突。是否上线由用户决定。
7. **未核实的第三方线索**：有第三方项目称夸克 / UC 的分享直链在未登录时也能下载（夸克约 50MB 以内）。这与 PanDL 的「必须登录 + 必须转存」不一致，**未核实，不作为设计依据**。
8. **本次未覆盖**：PanDL 下载引擎的内部限速算法、分片策略与队列调度的实现细节（只从 README 得知其外部行为），如需要请另行调研。

---

## 6. 给 Kotlin 实现的建议

### 6.1 首批 2 家

- **若严格「免登录」**：只能是 **Mega + 普通直链**。百度 / 夸克 / 123 的直链都要求登录，做不到免登录。
- **若可接受登录（推荐）**：**Mega + 123**。
  - Mega：唯一真正免登录、官方 API、免转存；难点是自研加解密（行为参考 PanDL mega provider 或公开 MEGA SDK 文档）。
  - 123：接口最规整（统一 `{code,message,data}`、Bearer token）、列表匿名、登录后可直接下分享文件，且有明确的转存回退路径（`5113`）与 MD5 校验。
- 夸克放最后（必然转存 + 客户端 UA + `__puus` 刷新 + 清理兜底）；百度次后（验证码 + 会员连接数 + 三步取直链）。

### 6.2 Provider 接口需要的能力

| 接口 | 需要的能力 |
| --- | --- |
| `parseShare(link, pwd?)` | 链接识别（多链接、提取码/密钥从文案提取）；换分享凭据（百度 randsk、夸克 stoken、123 SharePwd、Mega 无需）；错误分类（提取码错 / 分享失效 / 需验证码）；**验证码回调**（百度：拉图、用户输入、换图、超时、取消） |
| `listDir(session, dirId, page)` | 分页（每页 100）、递归并发读子目录（PanDL 并发 3）、进度与中途取消、目录结构还原；夸克/123/百度匿名即可，Mega 需解析节点树 |
| `resolveDownload(session, item)` | 登录态注入与刷新（夸克 `__puus`、百度 bdstoken、123 Bearer）；会员查询决定连接数（百度）；直链 + 必需请求头（夸克客户端 UA、123 Referer）；直链过期时间与自动刷新；是否需要转存（夸克必然、123 条件）；校验信息（MD5 / CRC64 / Mega MAC） |
| `login(method)` | 扫码（百度 / 123 / 夸克各自的二维码接口 + 轮询）；备用粘贴凭证（BDUSS/STOKEN、authorToken、完整 cookie）；凭证加密存储（Android Keystore）；过期判定与重新登录提示；安卓端二维码需截屏后用网盘 App 扫相册 |
| `cleanupTemp(tempRef)` | 删除转存文件（夸克 `/file/delete`、123 `/file/trash`）；失败入「待清理」队列 + 定时重试；启动时扫描残留；转存前检查剩余空间；只认领本次新增的文件 ID，避免误删用户原文件 |

### 6.3 可先用通用 HTTP 方案覆盖的能力

- 直链探测（HEAD / Range / Content-Disposition）
- 多连接分段下载、动态拆分、收尾接管慢连接、暂停/继续、断点续传
- 失败自动重试与退避（429 / 503 / 509 视为限流）、下载地址过期自动刷新
- 全局限速、同时下载数、重名改名、完成前用临时文件
- 校验框架（MD5 / CRC32 / CRC64 / 自定义 MAC）
- 任务队列与持久化、实时速度 / 剩余时间 / 连接数展示
- 剪贴板监听自动弹解析窗口（桌面）

**必须按家实现**（无法通用化）：链接识别规则、提取码校验、分享凭据、验证码、登录与凭证刷新、临时转存与清理、会员连接数策略。

### 6.4 建议的分阶段落地

1. M3 先做 **Mega + 直链**：免登录即可演示「粘贴 → 文件树 → 下载 → 校验」全链路。
2. 再加 **123**：引入登录、token 持久化、`5113` 转存回退与清理。
3. 然后 **百度**：三步取直链 + 会员连接数 + 验证码弹窗。
4. 最后 **夸克**：必然转存 + 客户端 UA + `__puus` 刷新 + 清理兜底。
5. 未登录时必须明确提示「该网盘需要登录才能下载」，不要让用户以为是 bug。

---

## 7. 待确认问题（请用户拍板）

1. v1.0.0 是否接受「需要登录」的网盘（百度 / 夸克 / 123）？若只做免登录，则网盘部分只有 Mega + 直链。
2. 是否接受「临时转存」这一行为（会往用户网盘写入文件、下载完再删除）？夸克必须，123 在分享者流量不足时触发。
3. 首批 2 家定为 **Mega + 123**（推荐），还是 **Mega + 直链**（严格免登录）？
4. 账号凭证存哪里？是否需要做扫码登录 UI（安卓端二维码要截屏后用网盘 App 扫相册）？是否需要「粘贴 cookie/token」的备用入口？
5. 百度图片验证码是否做（弹窗输入 + 换图 + 超时 + 取消）？
6. 百度是否按账号会员等级限制连接数（非会员只开 1 条以避免风控）？
7. 是否需要与 PanDL 一致的桌面行为：剪贴板监听自动弹解析窗口、托盘、单实例？M3 是文件 Tab，是否只需「粘贴解析」？
8. Mega 的加解密是自研（AES/CTR + MAC）还是引入公开 SDK？若引入需先评估其许可证。
9. 确认我们不引用 link-downloader（GPL-3.0）与 PanDL（无许可证）的任何代码与 UI 资源（图标、各平台 logo 需自制）。
