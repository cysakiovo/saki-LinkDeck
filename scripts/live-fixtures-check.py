#!/usr/bin/env python3
# Modified by saki-LinkDeck, 2026-12-08: 新增直播 fixtures 脱敏自检脚本
"""直播 fixtures 脱敏自检（docs/live-feasibility.md §5.3 / §5.4）。

用法（在仓库根目录或任意目录执行）：
    python3 scripts/live-fixtures-check.py

检查项：
  1. 每个 .json fixture 都是合法 JSON；
  2. 只出现白名单字段（字段名取自可行性文档记录的响应结构）；
  3. 不含 Cookie / Authorization 头字段，敏感键（令牌、签名、Cookie）取值必须是 REDACTED；
  4. URL 查询串里的敏感参数取值必须是 REDACTED，其余参数不得是高熵长串；
  5. 域名只能是占位域名（*.invalid），不得出现真实播放 CDN 域名；
  6. 房间号 / uid / 昵称 / 标题 / 弹幕文本等必须是固定占位；
  7. 没有高熵长串（>=32 位的 base64/hex 形态字符串）；
  8. 每个平台的必需字段齐全（按 fixture 逐个断言）；
  9. _meta/manifest.json 与磁盘文件一一对应；.bin 弹幕帧长度自洽。

退出码：0 = 全部通过；1 = 有违规。
"""

from __future__ import annotations

import json
import os
import re
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FIXTURES = ROOT / "feature" / "live" / "src" / "test" / "resources" / "fixtures" / "live"

# ---------------------------------------------------------------- 占位与禁止项

ALLOWED_HOSTS = {"stream.invalid", "stream2.invalid", "example.invalid", "danmaku.invalid"}

FORBIDDEN_HEADER_KEYS = {"cookie", "authorization", "set-cookie", "set-cookie2", "x-csrf-token"}

# 敏感键：取值必须是 REDACTED（或仅由 REDACTED 参数组成的查询串）
SENSITIVE_KEYS = {
    "token", "key", "auth", "enc_data", "rand_str", "signature", "sign", "a_bogus", "x_bogus",
    "kwscode", "kwssectoken", "ttwid", "sessdata", "buvid3", "buvid4", "passtoken", "api_st",
    "api_ph", "wssecret", "wsauth", "sflvanticoce", "shlsanticoce", "sp2panticoce",
    "newcflvanticoce", "cpp", "secret", "access_token", "refresh_token",
}

# 敏感查询参数：取值必须是 REDACTED
SENSITIVE_PARAMS = {
    "wssecret", "wsauth", "auth", "enc_data", "rand_str", "key", "token", "signature", "sign",
    "a_bogus", "x_bogus", "kwscode", "kwssectoken", "ttwid", "sessdata", "buvid3", "buvid4",
    "passtoken", "api_st", "api_ph", "upsig", "oi", "site", "fm", "sv", "appid", "secret",
}

# 真实播放 CDN 域名标记：任何文件（含 _meta）都不得出现
REAL_CDN_MARKERS = (
    "bilivideo.com", "bilivideo.cn", "douyucdn2.cn", "douyucdn.cn", "flv.huya.com",
    "hls.huya.com", "huos1a.", "wsproxy.douyu.com", "danmuproxy.douyu.com",
    "broadcastlv.chat.bilibili.com",
)

# 原始文本里绝对不允许出现的片段（.json 与 .bin 都扫）
FORBIDDEN_TEXT = (
    "SESSDATA", "buvid3", "buvid4", "passToken", "api_st", "api_ph", "ttwid", "a_bogus",
    "X-Bogus", "kwscode", "kwssectoken", "wsAuth", "Authorization", "Cookie",
)

ROOM_IDS = {"10000001", "10000002"}
UIDS = {"20000002"}
HOST_IDS = {"30000003"}
ROOM_KEYS = {"roomid", "room_id", "rid", "cid", "profileroom", "web_rid", "id_str", "principalid"}
UID_KEYS = {"uid", "owner_uid", "lpresenteruid"}
HOST_ID_KEYS = {"privatehost", "yyid"}

TITLE_KEYS = {"title", "roomname", "rn", "room_name", "video_title", "live_intro"}
NICK_KEYS = {"uname", "nick", "nn", "nickname", "game_nick", "gamehostname", "game_nick_name"}
PLACEHOLDER_TEXT = re.compile(r"^(title|user|area|area_parent|cate|game|host|intro|danmaku)_\d{4}$")
REPLAY_PREFIX = "【回放】"

HIGH_ENTROPY = re.compile(r"^[A-Za-z0-9+/=_-]{32,}$")
PARAM_NAME = re.compile(r"^[A-Za-z_][A-Za-z0-9_.\-]*$")
URL_HOST = re.compile(r"https?://([^/\"?\\\s]+)")

# ---------------------------------------------------------------- 字段白名单

BILIBILI_KEYS = set("""accept_qn accept_quality act_id all_special_types allow_change_area_time
allow_upload_cover_time area_id area_name area_pendants area_type area_v2_id area_v2_name
area_v2_parent_id area_v2_parent_name attention attr_desc attr_name audio_codecs background
base_url battle_id broadcast_type business_id cid code codec codec_name conf_json cover
current_qn current_quality data degraded_playurl desc description dolby_qn dolby_type drm
drm_key_systems durl encrypted eotf expected_quality extra face flag format format_name
g_qn_desc group group_id hdr_desc hdr_metadata_degrade_desc hdr_qn hdr_type head_box
head_box_type hidden_till host host_list hot hot_status hot_words hot_words_status id
is_anchor is_auto_play is_hidden is_locked is_portrait is_pushing is_strict_room keyframe length
link list live_status live_time lock_status lock_till master_url max_delay media_base_desc
media_info message multi_screen_info name new_pendants official_room_id official_type
old_area_id online order p2p_data p2p_type parent_area_id parent_area_name parent_id parent_name
pendant_Info pendants pic pk_id pk_status playurl playurl_info port protocol_name
pure_control_function pwd_verified qn qn_desc_more_ab quality_description recommend_room_list
refresh_rate refresh_row_factor relay_room_id risk_with_delay room_id room_shield
room_silent_level room_silent_second room_silent_type roomid session session_id short_id
show_cover stream stream_resource_req stream_ttl stream_type studio_info subtitle_cfg
system_cover tags title token top_room_id ttl uid uname up_session url url_info user_cover
user_cover_flag verify video_codecs video_color_info web_pendent ws_port wss_port""".split())

DOUYU_KEYS = set("""VoddUploadUrl av avatar bgimg_src bid black c2name c2name_display c2url
c2url_display cache_time can_send_gift cate1_id cate2_id cate3_id cateList cate_id cate_name
chat_age_limit chat_cd_factor chat_group chat_level child_id cid1 cid2 cid2_display cid3
client_sys cn1 cn2 code cq ct data did dot e_url edot end_time error faceList fans_bn game
game_icon game_name game_src game_url gldid hn home_ad_info icdata icon_end_time icon_id
icon_start_time id isCate1 is_diy is_multibit is_newbie is_vr iv launch_remind list live_url
matchList msg near_show_time nickname nn oaid ol online owner_uid page_url pgcnt pic pwd
qqLotterySwitch relId rid rl rn room room_gg room_gift room_id room_name room_src room_status
rpos rs1 rs16 rs16_avif rs_ext rst share_swf_url short_name show_details show_id show_status
show_time status stn1 stn2 subrt swf_url tag_id tag_introduce tag_name tags topid type uid url
utag ver video_links video_title wmt""".split())

HUYA_KEYS = set("""QTime activityCount aid aliveNum attribute avatar180 baseSteamInfoList bitRate
bitRateInfo bluRayMBitRate boxDataInfo bussType bussTypeGameList cdnType chTopId channel
codecType data datas docs flv gameFullName gameHostName gameId gameList gameLiveOn
game_activityCount game_avatarUrl180 game_avatarUrl52 game_channel game_id game_level
game_liveLink game_longChannel game_name game_nick game_profileLink game_recommendStatus
game_subChannel gid hls iBitRate iCodecType iCompatibleFlag iHEVCBitRate iIsHEVCSupport
iIsMaster iIsMultiStream iIsP2PSupport iLineIndex iMobilePriorityRate iPCPriorityRate
iWebPriorityRate introduction isAutoBitrate isBluRay isRoomPay isSecret isWatchTogetherVip
lChannelId lFreeFlag lPresenterUid lSubChannelId lTimespan lineIndex liveChannel
liveCompatibleFlag liveData liveId liveSourceType liveStatus live_intro mStreamRatioWeb message
mpExtArgs multiLine multiStreamFlag newCFlvAntiCode nick numFound page pageSize popular
privateHost profileInfo profileNum profileRoom rateArray realLiveStatus rec_game_name
rec_live_time recommendStatus recommendTagName recommended_text response responseHeader
roomLimit roomName roomPay roomPayStatus roomPayTag room_id sCdnType sDisplayName
sFlvAntiCode sFlvUrl sFlvUrlSuffix sHlsAntiCode sHlsUrl sHlsUrlSuffix sP2pAntiCode sP2pUrl
sP2pUrlSuffix sStreamName sTagName screenType screen_type screenshot shortChannel start
startTime status stream streamsInfo subChId time total totalCount totalPage uid
updateCacheTime url userCount vFlvIPList vP2pIPList webPriorityRate welcomeText yyid""".split())

# 虎牙的动态键：搜索分组键（纯数字）与 CDN 线路键
HUYA_DYNAMIC_KEY = re.compile(r"^(\d+|AL|AL13|TX|TX15|HS|HS24)$")

ALLOWED_KEYS = {"bilibili": BILIBILI_KEYS, "douyu": DOUYU_KEYS, "huya": HUYA_KEYS}

# ---------------------------------------------------------------- 必需字段

# 每个 fixture 必须具备的字段路径；[] 表示数组的每个元素
REQUIRED = {
    "bilibili/recommend/getMoreRecList.page1.json": [
        "code", "data.top_room_id", "data.recommend_room_list[].roomid",
        "data.recommend_room_list[].title", "data.recommend_room_list[].uname",
        "data.recommend_room_list[].face", "data.recommend_room_list[].online",
        "data.recommend_room_list[].area_v2_name", "data.recommend_room_list[].cover",
    ],
    "bilibili/areas/areaList.json": [
        "code", "data[].id", "data[].name", "data[].list[].id", "data[].list[].name",
        "data[].list[].parent_id",
    ],
    "bilibili/areas/roomList.parent9.cate0.page1.json": [
        "code", "data[].roomid", "data[].title", "data[].uname", "data[].online",
        "data[].area_name", "data[].user_cover", "data[].face",
    ],
    "bilibili/roomDetail/get_info.live.json": [
        "code", "data.room_id", "data.uid", "data.title", "data.live_status", "data.area_name",
        "data.online", "data.live_time",
    ],
    "bilibili/roomDetail/get_info.offline.json": [
        "code", "data.room_id", "data.uid", "data.title", "data.live_status", "data.area_name",
        "data.online",
    ],
    "bilibili/roomDetail/getRoomPlayInfo.live.json": [
        "code", "data.room_id", "data.live_status", "data.encrypted", "data.pwd_verified",
        "data.is_hidden", "data.is_locked", "data.playurl_info.playurl.cid",
    ],
    "bilibili/roomDetail/getRoomPlayInfo.locked.json": [
        "code", "data.room_id", "data.live_status", "data.encrypted", "data.pwd_verified",
        "data.is_hidden", "data.is_locked",
    ],
    "bilibili/playUrls/getRoomPlayInfo.flv.avc.qn250.json": [
        "code", "data.playurl_info.playurl.cid", "data.playurl_info.playurl.g_qn_desc[].qn",
        "data.playurl_info.playurl.g_qn_desc[].desc",
        "data.playurl_info.playurl.stream[].protocol_name",
        "data.playurl_info.playurl.stream[].format[].format_name",
        "data.playurl_info.playurl.stream[].format[].codec[].codec_name",
        "data.playurl_info.playurl.stream[].format[].codec[].current_qn",
        "data.playurl_info.playurl.stream[].format[].codec[].accept_qn[]",
        "data.playurl_info.playurl.stream[].format[].codec[].base_url",
        "data.playurl_info.playurl.stream[].format[].codec[].url_info[].host",
        "data.playurl_info.playurl.stream[].format[].codec[].url_info[].extra",
        "data.playurl_info.playurl.stream[].format[].codec[].url_info[].stream_ttl",
    ],
    "bilibili/playUrls/getRoomPlayInfo.hls.hevc.qn10000.json": [
        "code", "data.playurl_info.playurl.cid", "data.playurl_info.playurl.g_qn_desc[].qn",
        "data.playurl_info.playurl.stream[].protocol_name",
        "data.playurl_info.playurl.stream[].format[].format_name",
        "data.playurl_info.playurl.stream[].format[].codec[].codec_name",
        "data.playurl_info.playurl.stream[].format[].codec[].base_url",
        "data.playurl_info.playurl.stream[].format[].codec[].url_info[].host",
        "data.playurl_info.playurl.stream[].format[].codec[].url_info[].extra",
        "data.playurl_info.playurl.stream[].format[].codec[].url_info[].stream_ttl",
    ],
    "bilibili/playUrls/playUrl.v1.json": [
        "code", "data.current_quality", "data.accept_quality[]", "data.current_qn",
        "data.quality_description[].qn", "data.quality_description[].desc", "data.durl[].url",
    ],
    "bilibili/danmaku/getDanmuInfo.anon.json": [
        "code", "data.token", "data.host_list[].host", "data.host_list[].wss_port",
        "data.host_list[].port",
    ],
    "bilibili/errors/search.-412.json": ["code", "message"],
    "bilibili/errors/playUrl.-400.json": ["code", "message"],
    "bilibili/errors/get_info.19002003.json": ["code", "message"],
    "huya/areas/getGameList.json": [
        "status", "gameList[].gid", "gameList[].gameFullName", "gameList[].totalCount",
    ],
    "huya/areas/getLiveListByPage.gid1663.page1.json": [
        "status", "data.page", "data.pageSize", "data.totalPage", "data.datas[].privateHost",
        "data.datas[].profileRoom", "data.datas[].uid", "data.datas[].nick",
        "data.datas[].roomName", "data.datas[].totalCount", "data.datas[].gameFullName",
        "data.datas[].screenshot", "data.datas[].avatar180",
    ],
    "huya/search/getSearchContent.json": [
        "response.1.numFound", "response.1.docs[].room_id", "response.1.docs[].game_nick",
        "response.1.docs[].gameLiveOn", "response.1.docs[].live_intro",
        "response.1.docs[].game_avatarUrl180",
    ],
    "huya/roomDetail/profileRoom.live.json": [
        "status", "data.liveStatus", "data.realLiveStatus", "data.liveData.uid",
        "data.liveData.nick", "data.liveData.roomName", "data.liveData.profileRoom",
        "data.liveData.privateHost", "data.liveData.introduction", "data.liveData.totalCount",
        "data.stream",
    ],
    "huya/roomDetail/profileRoom.offline.json": [
        "status", "data.liveStatus", "data.realLiveStatus", "data.liveData.uid",
        "data.liveData.nick", "data.liveData.roomName", "data.liveData.profileRoom",
        "data.liveData.introduction",
    ],
    "huya/roomDetail/profileRoom.replay.json": [
        "status", "data.liveStatus", "data.realLiveStatus", "data.liveData.introduction",
        "data.liveData.roomName",
    ],
    "huya/roomDetail/profileRoom.paid.json": [
        "status", "data.isRoomPay", "data.liveData.isRoomPay", "data.liveData.roomName",
    ],
    "huya/roomDetail/profileRoom.422.json": ["status", "message"],
    "huya/playUrls/stream.flv.rateArray.json": [
        "status", "data.stream.flv.multiLine[].url", "data.stream.flv.multiLine[].cdnType",
        "data.stream.flv.multiLine[].webPriorityRate", "data.stream.flv.multiLine[].lineIndex",
        "data.stream.flv.rateArray[].sDisplayName", "data.stream.flv.rateArray[].iBitRate",
    ],
    "huya/playUrls/stream.hls.ratio2000.json": [
        "status", "data.stream.hls.multiLine[].url", "data.stream.hls.rateArray[].iBitRate",
    ],
    "huya/errors/liveList.status500.json": ["status", "message"],
    "douyu/areas/getLeftNav.json": [
        "data.cateList[].id", "data.cateList[].cn1", "data.cateList[].list[].cid2",
        "data.cateList[].list[].cn2",
    ],
    "douyu/areas/mixList.0_0.page1.json": [
        "code", "data.pgcnt", "data.rl[].rid", "data.rl[].rn", "data.rl[].nn", "data.rl[].av",
        "data.rl[].ol", "data.rl[].c2name",
    ],
    "douyu/areas/mixList.2_1.page1.json": [
        "code", "data.pgcnt", "data.rl[].rid", "data.rl[].rn", "data.rl[].nn", "data.rl[].av",
        "data.rl[].ol", "data.rl[].c2name",
    ],
    "douyu/roomDetail/betard.live.json": [
        "room.room_id", "room.room_name", "room.nickname", "room.show_status", "room.status",
        "room.pwd", "room.owner_uid", "room.avatar", "room.cate2_id", "room.room_src",
    ],
    "douyu/roomDetail/betard.offline.json": [
        "room.room_id", "room.room_name", "room.nickname", "room.show_status", "room.status",
        "room.pwd",
    ],
    "douyu/roomDetail/betard.paid.json": [
        "room.room_id", "room.room_name", "room.nickname", "room.show_status", "room.pwd",
    ],
    "douyu/openapi/game.json": [
        "error", "data[].cate_id", "data[].game_name", "data[].short_name",
    ],
    "douyu/openapi/live.cid1.page1.json": [
        "error", "data[].room_id", "data[].room_name", "data[].nickname", "data[].room_src",
        "data[].online", "data[].owner_uid", "data[].url",
    ],
    "douyu/openapi/room.json": [
        "error", "data.room_id", "data.room_name", "data.owner_uid", "data.nickname",
        "data.online", "data.room_src",
    ],
    "douyu/errors/mixList.error.json": ["code", "msg"],
}

# ---------------------------------------------------------------- 检查实现

errors: list[str] = []
warnings: list[str] = []


def fail(rel: str, message: str) -> None:
    errors.append(f"{rel}: {message}")


def scan_string(rel: str, where: str, key: str, value: str, platform: str) -> None:
    lowered_key = key.lower()

    for host in URL_HOST.findall(value):
        host = host.split("@")[-1]
        if host not in ALLOWED_HOSTS:
            fail(rel, f"{where}: 出现非占位域名 {host}")

    if HIGH_ENTROPY.match(value) and not value.startswith("REDACTED"):
        fail(rel, f"{where}: 疑似高熵长串（长度 {len(value)}）")

    if lowered_key in SENSITIVE_KEYS:
        if value != "REDACTED" and "REDACTED" not in value:
            fail(rel, f"{where}: 敏感键 {key} 的取值未脱敏")

    if key in TITLE_KEYS or key in NICK_KEYS:
        stripped = value[len(REPLAY_PREFIX):] if value.startswith(REPLAY_PREFIX) else value
        if not PLACEHOLDER_TEXT.match(stripped):
            fail(rel, f"{where}: 文本字段 {key} 不是占位值：{value[:24]}")

    for part in value.split("&"):
        if "=" not in part:
            continue
        name, raw = part.split("=", 1)
        name = name.strip()
        if not PARAM_NAME.match(name):
            continue
        if name.lower() in SENSITIVE_PARAMS and raw != "REDACTED":
            fail(rel, f"{where}: 敏感参数 {name} 的取值未脱敏")
        elif HIGH_ENTROPY.match(raw) and not raw.startswith("REDACTED"):
            fail(rel, f"{where}: 参数 {name} 疑似高熵长串")


def scan_node(rel: str, platform: str, node, where: str = "$") -> None:
    if isinstance(node, dict):
        allowed = ALLOWED_KEYS.get(platform)
        for key, value in node.items():
            path = f"{where}.{key}"
            lowered = key.lower()
            if lowered in FORBIDDEN_HEADER_KEYS:
                fail(rel, f"{path}: 出现禁止的头字段 {key}")
            if allowed is not None:
                dynamic = platform == "huya" and HUYA_DYNAMIC_KEY.match(key)
                if key not in allowed and not dynamic:
                    fail(rel, f"{path}: 字段不在白名单内")
            if key in ROOM_KEYS and not isinstance(value, (dict, list)):
                if str(value) not in ROOM_IDS and str(value) != "0":
                    fail(rel, f"{path}: 房间号不是占位值：{value}")
            if key in UID_KEYS and not isinstance(value, (dict, list)):
                if str(value) not in UIDS:
                    fail(rel, f"{path}: uid 不是占位值：{value}")
            if key in HOST_ID_KEYS and not isinstance(value, (dict, list)):
                if str(value) not in HOST_IDS:
                    fail(rel, f"{path}: 房号/yyid 不是占位值：{value}")
            scan_node(rel, platform, value, path)
    elif isinstance(node, list):
        for index, item in enumerate(node):
            scan_node(rel, platform, item, f"{where}[{index}]")
    elif isinstance(node, str):
        scan_string(rel, where, where.rsplit(".", 1)[-1], node, platform)


def _children(node, segment: str):
    if segment.endswith("[]"):
        key = segment[:-2]
        array = node.get(key) if isinstance(node, dict) else None
        if not isinstance(array, list):
            return None
        return list(array)
    if isinstance(node, dict) and segment in node:
        return [node[segment]]
    return None


def check_path(node, path: str) -> bool:
    current = [node]
    for segment in path.split("."):
        nxt = []
        for item in current:
            found = _children(item, segment)
            if found is None:
                return False
            nxt.extend(found)
        if not nxt:
            return False
        current = nxt
    return True


def scan_raw_text(rel: str, text: str) -> None:
    for marker in FORBIDDEN_TEXT:
        if marker in text:
            fail(rel, f"文本含禁止片段 {marker}")
    for marker in REAL_CDN_MARKERS:
        if marker in text:
            fail(rel, f"文本含真实播放域名片段 {marker}")


def check_bin(rel: str, data: bytes) -> None:
    text = data.decode("latin-1")
    scan_raw_text(rel, text)
    if rel.startswith("bilibili/"):
        if len(data) < 16:
            fail(rel, "B站弹幕帧短于 16 字节包头")
            return
        total, header_len, version, op, _seq = struct.unpack(">IHHII", data[:16])
        if header_len != 16:
            fail(rel, f"包头长度字段应为 16，实为 {header_len}")
        if total != len(data):
            fail(rel, f"包头总长 {total} 与文件长度 {len(data)} 不一致")
        if op not in (2, 3, 5, 7, 8):
            fail(rel, f"未知操作码 {op}")
        if version not in (0, 1, 2, 3):
            fail(rel, f"未知协议版本 {version}")
    else:
        if not data:
            fail(rel, "虎牙弹幕帧为空")
        elif len(data) > 4096:
            fail(rel, f"虎牙弹幕帧过大（{len(data)} 字节）")


def main() -> int:
    if not FIXTURES.is_dir():
        print(f"找不到 fixtures 目录：{FIXTURES}")
        return 1

    manifest_path = FIXTURES / "_meta" / "manifest.json"
    rules_path = FIXTURES / "_meta" / "sanitize-rules.json"
    for path in (manifest_path, rules_path):
        if not path.is_file():
            print(f"缺少元数据文件：{path}")
            return 1
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    json.loads(rules_path.read_text(encoding="utf-8"))

    on_disk = sorted(
        str(path.relative_to(FIXTURES)).replace(os.sep, "/")
        for path in FIXTURES.rglob("*")
        if path.is_file() and "_meta" not in path.parts
    )
    listed = sorted(entry["path"] for entry in manifest.get("fixtures", []))
    for rel in on_disk:
        if rel not in listed:
            fail("_meta/manifest.json", f"磁盘上的 {rel} 未登记")
    for rel in listed:
        if rel not in on_disk:
            fail("_meta/manifest.json", f"登记的 {rel} 在磁盘上不存在")

    platform_status: dict[str, dict[str, str]] = {}
    json_count = 0
    bin_count = 0

    for rel in on_disk:
        path = FIXTURES / rel
        platform = rel.split("/")[0]
        status = platform_status.setdefault(platform, {})
        if rel.endswith(".json"):
            json_count += 1
            raw = path.read_text(encoding="utf-8")
            scan_raw_text(rel, raw)
            try:
                node = json.loads(raw)
            except json.JSONDecodeError as error:
                fail(rel, f"不是合法 JSON：{error}")
                continue
            scan_node(rel, platform, node)
            required = REQUIRED.get(rel)
            if required is None:
                warnings.append(f"{rel}: 未在 REQUIRED 表中登记必需字段")
                status[rel] = "未登记"
            else:
                missing = [item for item in required if not check_path(node, item)]
                if missing:
                    fail(rel, "缺少必需字段：" + ", ".join(missing))
                    status[rel] = "缺字段"
                else:
                    status[rel] = "齐全"
        elif rel.endswith(".bin"):
            bin_count += 1
            check_bin(rel, path.read_bytes())
            status[rel] = "帧长度自洽"
        else:
            warnings.append(f"{rel}: 未知文件类型")

    print("== 直播 fixtures 脱敏自检 ==")
    print(f"目录：{FIXTURES}")
    print(f"JSON fixture：{json_count} 个；弹幕帧：{bin_count} 个；manifest 登记：{len(listed)} 条")
    print()
    print("== 各平台必需字段 ==")
    for platform in sorted(platform_status):
        entries = platform_status[platform]
        ok = sum(1 for value in entries.values() if value in ("齐全", "帧长度自洽"))
        print(f"[{platform}] {ok}/{len(entries)} 个 fixture 通过")
        for rel in sorted(entries):
            mark = "OK " if entries[rel] in ("齐全", "帧长度自洽") else "!! "
            print(f"  {mark}{rel} -> {entries[rel]}")
    print()

    if warnings:
        print("== 提示 ==")
        for item in warnings:
            print("  - " + item)
        print()

    if errors:
        print(f"== 违规 {len(errors)} 项 ==")
        for item in errors:
            print("  - " + item)
        return 1

    print("全部通过：JSON 合法、字段在白名单内、无令牌/Cookie/签名/真实域名/高熵串、必需字段齐全。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
