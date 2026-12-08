"""spike V1 最小 Python 入口：验证 Chaquopy 运行时与 yt-dlp 是否可用。

由 ChaquopySpike.kt 通过 Python.getInstance().getModule("spike_probe").callAttr("probe") 调用。
返回一个人类可读的字符串（避免 PyObject 映射差异）。
"""
import platform
import sys


def probe():
    parts = ["python=" + sys.version.split()[0], "platform=" + platform.platform()]

    try:
        from yt_dlp.version import __version__ as yt_dlp_version
        parts.append("yt_dlp=" + yt_dlp_version)
    except Exception as exc:  # noqa: BLE001
        parts.append("yt_dlp=ERROR(%s: %s)" % (type(exc).__name__, exc))

    for mod in (
        "yt_dlp_ejs",
        "certifi",
        "brotli",
        "mutagen",
        "Cryptodome",
        "websockets",
        "urllib3",
        "idna",
        "charset_normalizer",
    ):
        try:
            __import__(mod)
            parts.append(mod + "=ok")
        except Exception as exc:  # noqa: BLE001
            parts.append(mod + "=MISSING(%s)" % type(exc).__name__)

    return "; ".join(parts)
