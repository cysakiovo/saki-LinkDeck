# 公告数据格式

公告数据放在仓库根目录的 `announcements.json`，App 通过两个源拉取：

1. `https://raw.githubusercontent.com/cysakiovo/saki-LinkDeck/main/announcements.json`
2. `https://cdn.jsdelivr.net/gh/cysakiovo/saki-LinkDeck@main/announcements.json`（jsDelivr 镜像）

任一源成功即可；都失败时使用本机缓存的上一次结果；从未成功过时显示「暂无公告」。

## 结构

```json
{
  "schemaVersion": 1,
  "updatedAt": "2026-12-08",
  "announcements": [
    {
      "id": "2026-12-08-hello",
      "date": "2026-12-08",
      "title": "标题",
      "body": "正文，支持 Markdown",
      "important": false,
      "minVersion": "1.0.0",
      "maxVersion": "1.0.99",
      "url": "https://example.com"
    }
  ]
}
```

## 字段

| 字段 | 必填 | 说明 |
|---|---|---|
| `id` | 是 | 全局唯一字符串，已读状态按它记录；改了 `id` 会被当成新公告重新提示 |
| `date` | 是 | 发布日期（ISO 8601），列表按它倒序 |
| `title` | 是 | 标题，纯文本 |
| `body` | 是 | 正文，Markdown |
| `important` | 否 | `true` 时启动后弹出一次；普通公告只在「我的 → 公告」里显示，未读时在入口旁显示红点 |
| `minVersion` / `maxVersion` | 否 | 只对落在该区间内的 App 版本显示；省略表示不限 |
| `url` | 否 | 外部链接（更新地址、说明文档等） |

## 规则

- `schemaVersion` 目前为 1；App 遇到不认识的版本号时忽略整个文件并使用缓存。
- 已读状态存在本机 DataStore（`readAnnouncementIds`），不随账号同步。
- 公告内容属于公开信息，**不得**放入任何账号、Cookie、房间号等私人数据。
- 旧公告不要删除 `id`，否则已读记录会失效并重新提示；不需要显示的公告用 `maxVersion` 收口。
