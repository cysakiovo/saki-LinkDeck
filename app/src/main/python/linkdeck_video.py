# Modified by saki-LinkDeck, 2026-12-08: 新增（M2 视频下载内核，yt-dlp 封装）
"""yt-dlp 封装层：probe 输出稳定 JSON，download 用 yt-dlp 自带下载器 + progress hook。

约定：
- 所有对外函数都返回 JSON 字符串，Android 侧用 org.json 解析。
- 出错时返回 {"ok": false, "error": {"kind": ..., "message": ...}}。
- 不读取、不写入任何账号或 Cookie；logger 静默，报错信息里的 URL 查询串会被抹掉，避免打印令牌。
- 合并（音视频分离、HLS 转 MP4）不在这里做，交给 Android 侧 Media3 Transformer。
"""

import json
import os
import re
import sys
import threading

import yt_dlp

try:
    from yt_dlp.utils import DownloadCancelled
except ImportError:  # 极少数版本没有这个异常，退化成普通异常 + 取消标志位兜底
    class DownloadCancelled(Exception):
        pass

_CANCEL_LOCK = threading.Lock()
_CANCELLED = set()
_URL_RE = re.compile(r"https?://[^\s'\"]+")


class _QuietLogger:
    """静默 logger：不让 yt-dlp 把带令牌的 URL 打进 logcat。"""

    def debug(self, msg):
        pass

    def info(self, msg):
        pass

    def warning(self, msg):
        pass

    def error(self, msg):
        pass


def _redact(text):
    def _mask(match):
        url = match.group(0)
        head = url.split("?", 1)[0]
        return head + "?…" if "?" in url else head

    return _URL_RE.sub(_mask, str(text))[:400]


def _error(kind, message):
    return json.dumps(
        {"ok": False, "error": {"kind": kind, "message": _redact(message)}},
        ensure_ascii=False,
    )


def _classify(exc):
    name = type(exc).__name__
    msg = str(exc).lower()
    if name == "DownloadCancelled":
        return "cancelled"
    if name == "UnsupportedError" or "unsupported url" in msg:
        return "unsupported_site"
    if name == "DRMError" or "drm" in msg:
        return "drm"
    if any(
        key in msg
        for key in (
            "name or service not known",
            "failed to resolve",
            "network is unreachable",
            "connection refused",
            "temporary failure in name resolution",
            "no address associated",
            "timed out",
            "socket.timeout",
        )
    ):
        return "no_network"
    if any(key in msg for key in ("sign in", "login required", "cookies", "account")):
        return "login_required"
    return "parse_failed"


def _is_cancelled(task_id):
    with _CANCEL_LOCK:
        return task_id in _CANCELLED


def _base_opts():
    return {
        "quiet": True,
        "no_warnings": True,
        "noprogress": True,
        "no_color": True,
        "noplaylist": True,
        "socket_timeout": 30,
        "retries": 5,
        "fragment_retries": 5,
        "concurrent_fragment_downloads": 3,
        "continuedl": True,
        "nopart": False,
        "cachedir": False,
        "logger": _QuietLogger(),
    }


def _format_dict(fmt):
    format_id = fmt.get("format_id") or ""
    if not format_id:
        return None
    if fmt.get("has_drm"):
        return "drm"
    ext = fmt.get("ext") or ""
    if ext == "mhtml" or (fmt.get("format_note") or "").lower() == "storyboard":
        return None
    vcodec = fmt.get("vcodec") or "none"
    acodec = fmt.get("acodec") or "none"
    protocol = fmt.get("protocol") or ""
    return {
        "format_id": format_id,
        "ext": ext,
        "format_note": fmt.get("format_note") or "",
        "width": fmt.get("width"),
        "height": fmt.get("height"),
        "fps": fmt.get("fps"),
        "vcodec": vcodec,
        "acodec": acodec,
        "tbr": fmt.get("tbr"),
        "filesize": fmt.get("filesize"),
        "filesize_approx": fmt.get("filesize") or fmt.get("filesize_approx"),
        "protocol": protocol,
        "language": fmt.get("language") or "",
        "is_video_only": vcodec != "none" and acodec == "none",
        "is_audio_only": vcodec == "none" and acodec != "none",
        "is_progressive": vcodec != "none" and acodec != "none",
        "is_hls": protocol.startswith("m3u8"),
        "dynamic_range": fmt.get("dynamic_range") or "",
    }


def probe(url):
    """解析链接，返回标题/时长/缩略图/格式列表的稳定 JSON。"""
    url = (url or "").strip()
    if not url:
        return _error("invalid_url", "empty url")
    opts = _base_opts()
    opts["skip_download"] = True
    opts["playlistend"] = 1
    try:
        with yt_dlp.YoutubeDL(opts) as ydl:
            info = ydl.extract_info(url, download=False)
    except Exception as exc:  # noqa: BLE001
        return _error(_classify(exc), exc)
    if not info:
        return _error("parse_failed", "extractor returned no info")

    playlist_count = 0
    if "entries" in info:
        entries = [entry for entry in (info.get("entries") or []) if entry]
        playlist_count = len(entries)
        if not entries:
            return _error("parse_failed", "playlist has no entries")
        info = entries[0]

    formats = []
    drm_count = 0
    for fmt in info.get("formats") or []:
        item = _format_dict(fmt)
        if item == "drm":
            drm_count += 1
        elif item is not None:
            formats.append(item)
    if not formats:
        if drm_count:
            return _error("drm", "all formats are DRM protected")
        return _error("parse_failed", "no downloadable formats")

    payload = {
        "ok": True,
        "info": {
            "id": info.get("id") or "",
            "url": url,
            "title": info.get("title") or "",
            "duration": info.get("duration"),
            "thumbnail": info.get("thumbnail") or "",
            "uploader": info.get("uploader") or "",
            "extractor": info.get("extractor_key") or info.get("extractor") or "",
            "playlist_count": playlist_count,
            "formats": formats,
        },
    }
    return json.dumps(payload, ensure_ascii=False)


def _emit(sink, payload):
    if sink is None:
        return
    try:
        sink.onProgress(json.dumps(payload))
    except Exception:  # noqa: BLE001 回调失败不能打断下载
        pass


def _make_hook(task_id, index, total, sink):
    def hook(status):
        if _is_cancelled(task_id):
            raise DownloadCancelled("cancelled by user")
        state = status.get("status")
        if state == "downloading":
            _emit(
                sink,
                {
                    "stage": "downloading",
                    "index": index,
                    "total": total,
                    "downloaded_bytes": status.get("downloaded_bytes") or 0,
                    "total_bytes": status.get("total_bytes")
                    or status.get("total_bytes_estimate"),
                    "speed": status.get("speed"),
                    "eta": status.get("eta"),
                },
            )
        elif state == "finished":
            size = status.get("total_bytes") or status.get("downloaded_bytes") or 0
            _emit(
                sink,
                {
                    "stage": "part_finished",
                    "index": index,
                    "total": total,
                    "downloaded_bytes": size,
                    "total_bytes": size,
                    "speed": None,
                    "eta": None,
                },
            )

    return hook


def _resolve_path(ydl, info):
    candidates = []
    for requested in info.get("requested_downloads") or []:
        for key in ("filepath", "_filename", "filename"):
            value = requested.get(key)
            if value:
                candidates.append(value)
    for key in ("_filename", "filename"):
        value = info.get(key)
        if value:
            candidates.append(value)
    try:
        candidates.append(ydl.prepare_filename(info))
    except Exception:  # noqa: BLE001
        pass
    for path in candidates:
        if path and os.path.exists(path):
            return path
    return None


def download(task_id, url, format_ids, out_dir, sink):
    """逐个下载选中的 format id（不触发 ffmpeg 合并），返回每个分片的路径信息。"""
    task_id = str(task_id or "")
    url = (url or "").strip()
    with _CANCEL_LOCK:
        _CANCELLED.discard(task_id)
    if not url:
        return _error("invalid_url", "empty url")
    if isinstance(format_ids, str):  # Android 侧传 JSON 字符串，避免数组转换歧义
        try:
            format_ids = json.loads(format_ids)
        except ValueError:
            return _error("parse_failed", "invalid format ids")
    try:
        format_ids = [str(item) for item in format_ids]
    except TypeError:
        return _error("parse_failed", "invalid format ids")
    if not format_ids:
        return _error("parse_failed", "no format selected")
    try:
        os.makedirs(out_dir, exist_ok=True)
    except OSError as exc:
        return _error("io", exc)

    total = len(format_ids)
    parts = []
    for index, format_id in enumerate(format_ids):
        if _is_cancelled(task_id):
            return _error("cancelled", "cancelled")
        opts = _base_opts()
        opts["format"] = str(format_id)
        opts["outtmpl"] = "%(title).80B [%(id)s] %(format_id)s.%(ext)s"
        opts["paths"] = {"home": out_dir}
        opts["progress_hooks"] = [_make_hook(task_id, index, total, sink)]
        try:
            with yt_dlp.YoutubeDL(opts) as ydl:
                info = ydl.extract_info(url, download=True)
                path = _resolve_path(ydl, info) if info else None
        except Exception as exc:  # noqa: BLE001
            if _is_cancelled(task_id):
                return _error("cancelled", "cancelled")
            return _error(_classify(exc), exc)
        if not info:
            return _error("parse_failed", "extractor returned no info")
        if not path:
            return _error("io", "downloaded file not found for format %s" % format_id)
        parts.append(
            {
                "path": path,
                "format_id": str(format_id),
                "ext": info.get("ext") or os.path.splitext(path)[1].lstrip("."),
                "vcodec": info.get("vcodec") or "none",
                "acodec": info.get("acodec") or "none",
                "protocol": info.get("protocol") or "",
            }
        )
    return json.dumps({"ok": True, "files": parts}, ensure_ascii=False)


def cancel(task_id):
    """置取消标志；下一次 progress hook 触发时抛 DownloadCancelled 中断下载。"""
    with _CANCEL_LOCK:
        _CANCELLED.add(str(task_id or ""))
    return True


def selfcheck():
    """返回内核自检信息，供真机验证清单逐项核对（不联网）。"""
    deps = {}
    for name in (
        "certifi",
        "brotli",
        "mutagen",
        "Cryptodome",
        "urllib3",
        "websockets",
        "curl_cffi",
    ):
        try:
            __import__(name)
            deps[name] = True
        except Exception:  # noqa: BLE001
            deps[name] = False
    return json.dumps(
        {
            "ok": True,
            "python": sys.version.split()[0],
            "yt_dlp": getattr(yt_dlp.version, "__version__", ""),
            "deps": deps,
        },
        ensure_ascii=False,
    )
