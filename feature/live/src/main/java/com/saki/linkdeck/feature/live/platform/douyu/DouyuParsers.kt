// Modified by saki-LinkDeck, 2026-12-08: 新增斗鱼直播解析器
package com.saki.linkdeck.feature.live.platform.douyu

import com.saki.linkdeck.feature.live.json.JsonValue
import com.saki.linkdeck.feature.live.json.arr
import com.saki.linkdeck.feature.live.json.asObject
import com.saki.linkdeck.feature.live.json.bool
import com.saki.linkdeck.feature.live.json.long
import com.saki.linkdeck.feature.live.json.obj
import com.saki.linkdeck.feature.live.json.str
import com.saki.linkdeck.feature.live.platform.LiveArea
import com.saki.linkdeck.feature.live.platform.LiveException
import com.saki.linkdeck.feature.live.platform.LiveRoom
import com.saki.linkdeck.feature.live.platform.LiveRoomDetail
import com.saki.linkdeck.feature.live.platform.RoomStatus

/** 斗鱼响应解析：全部是纯函数，供契约测试直接喂 fixtures。 */
internal object DouyuParsers {

    const val PLATFORM_ID: String = "douyu"

    fun areasFromNav(root: JsonValue.Obj): List<LiveArea> {
        val data = root.obj("data") ?: throw LiveException.Parse("斗鱼分区缺少 data 字段")
        return data.arr("cateList").orEmpty().mapNotNull { node ->
            val obj = node.asObject() ?: return@mapNotNull null
            val id = obj.long("id")?.toString() ?: return@mapNotNull null
            val children = obj.arr("list").orEmpty().mapNotNull { child ->
                val childObj = child.asObject() ?: return@mapNotNull null
                val cid2 = childObj.long("cid2")?.toString() ?: return@mapNotNull null
                LiveArea(id = cid2, parentId = id, name = childObj.str("cn2").orEmpty())
            }
            LiveArea(id = id, parentId = null, name = obj.str("cn1").orEmpty(), children = children)
        }
    }

    fun roomFromMixItem(item: JsonValue.Obj): LiveRoom? {
        val id = item.long("rid")?.toString() ?: return null
        return LiveRoom(
            platformId = PLATFORM_ID,
            id = id,
            extraId = null,
            title = item.str("rn").orEmpty(),
            ownerName = item.str("nn").orEmpty(),
            ownerAvatar = item.str("av"),
            cover = item.str("rs16") ?: item.str("rs1"),
            online = item.long("ol"),
            areaName = item.str("c2name"),
        )
    }

    fun roomsFromMixList(root: JsonValue.Obj): List<LiveRoom> {
        val code = root.long("code")
        if (code != null && code != 0L) {
            throw LiveException.Parse("斗鱼列表返回 $code：${root.str("msg").orEmpty()}")
        }
        val data = root.obj("data") ?: throw LiveException.Parse("斗鱼列表缺少 data 字段")
        return data.arr("rl").orEmpty().mapNotNull { it.asObject()?.let(::roomFromMixItem) }
    }

    fun roomsFromOpenApi(root: JsonValue.Obj): List<LiveRoom> {
        val error = root.long("error")
        if (error != null && error != 0L) throw LiveException.Parse("斗鱼开放 API 返回 $error")
        return root.arr("data").orEmpty().mapNotNull { node ->
            val item = node.asObject() ?: return@mapNotNull null
            val id = item.long("room_id")?.toString() ?: return@mapNotNull null
            LiveRoom(
                platformId = PLATFORM_ID,
                id = id,
                extraId = null,
                title = item.str("room_name").orEmpty(),
                ownerName = item.str("nickname").orEmpty(),
                ownerAvatar = null,
                cover = item.str("room_src"),
                online = item.long("online"),
                areaName = null,
            )
        }
    }

    fun roomDetail(root: JsonValue.Obj, requestedId: String): LiveRoomDetail {
        val room = root.obj("room") ?: throw LiveException.Parse("斗鱼详情缺少 room 字段")
        val id = room.long("room_id")?.toString() ?: requestedId
        val liveRoom = LiveRoom(
            platformId = PLATFORM_ID,
            id = id,
            extraId = null,
            title = room.str("room_name").orEmpty(),
            ownerName = room.str("nickname").orEmpty(),
            ownerAvatar = room.str("avatar"),
            cover = room.str("room_src"),
            online = root.obj("room_gg")?.long("online"),
            areaName = root.obj("game")?.str("tag_name"),
        )
        val status = when {
            room.bool("pwd") == true -> RoomStatus.ENCRYPTED_OR_PAID
            room.long("show_status") == 1L -> RoomStatus.LIVE
            else -> RoomStatus.OFFLINE
        }
        val note = when (status) {
            RoomStatus.ENCRYPTED_OR_PAID -> "房间需要密码或为付费房，当前版本不提供解锁"
            RoomStatus.OFFLINE -> "主播未开播"
            else -> null
        }
        return LiveRoomDetail(room = liveRoom, status = status, statusNote = note, startedAtEpochMs = null)
    }
}
