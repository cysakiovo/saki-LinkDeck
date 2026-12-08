# Chaquopy V1 spike 构建报告（CI 自动生成）

- 生成时间（UTC）: 2026-12-08 04:37:10
- 工具链: AGP 9.4.1 / Gradle 9.7.1 / Kotlin 2.4.20 / JDK 21 / compileSdk 37.0 / minSdk 31
- Chaquopy 17.2.0 + Python 3.13 + pip: yt-dlp==2026.12.06, yt-dlp-ejs==0.9.0

## 1. 构建结果
- Gradle 结论: BUILD SUCCESSFUL

### 构建日志中 Chaquopy / pip / yt-dlp 相关行（前 13 条）
```
> Task :app:installDebugPythonRequirements
Chaquopy: Installing for arm64-v8a
Looking in indexes: https://pypi.org/simple, https://chaquo.com/pypi-13.1
Collecting yt-dlp==2026.12.06
  Downloading yt_dlp-2026.12.6-py3-none-any.whl.metadata (183 kB)
Collecting yt-dlp-ejs==0.9.0
  Downloading yt_dlp_ejs-0.9.0-py3-none-any.whl.metadata (5.9 kB)
Downloading yt_dlp-2026.12.6-py3-none-any.whl (3.2 MB)
Downloading yt_dlp_ejs-0.9.0-py3-none-any.whl (48 kB)
Installing collected packages: yt-dlp-ejs, yt-dlp
Successfully installed yt-dlp-2026.12.6 yt-dlp-ejs-0.9.0
> Task :app:generateDebugPythonRequirementsAssets
Unable to strip the following libraries, packaging them as they are: libchaquopy_java.so, libcrypto_chaquopy.so, libcrypto_python.so, libpython3.13.so, libpython3.so, libsqlite3_chaquopy.so, libsqlite3_python.so, libssl_chaquopy.so, libssl_python.so. Run with --info option to learn more.
```

## 2. 产物体积
- spike APK: app/build/outputs/apk/debug/KernelSUStyleUIKit_v0.1.2_102-debug.apk，总大小 41702635 bytes（39.77 MB）
- 基线 APK（probe/kit-toolchain，无 Chaquopy、未过滤 ABI）: /tmp/baseline/KernelSUStyleUIKit_v0.1.2_102-debug.apk，总大小 23863836 bytes（22.76 MB）
- 原始差值: +17838799 bytes（17.01 MB）
- 仅 spike 存在的条目合计（压缩后）: 17821564 bytes（17.00 MB）
- 仅基线存在的条目合计（压缩后，多为 abiFilters 过滤掉的其他 ABI）: 0 bytes（0.00 MB）
- **估算 Chaquopy 净增量 ≈ 原始差值 + 被过滤 ABI 体积 = 17838799 bytes（17.01 MB）**

仅 spike 存在的前 12 个条目（压缩后字节）:
```
     5713049  assets/chaquopy/requirements-common.imy
     4334436  assets/chaquopy/stdlib-common.imy
     1889254  lib/arm64-v8a/libpython3.13.so
     1814215  lib/arm64-v8a/libcrypto_python.so
     1440117  assets/chaquopy/stdlib-arm64-v8a.imy
      672346  lib/arm64-v8a/libsqlite3_python.so
      604329  assets/chaquopy/bootstrap.imy
      438535  lib/arm64-v8a/libssl_python.so
      350623  assets/chaquopy/bootstrap-native/arm64-v8a/java/chaquopy.so
      137047  assets/chaquopy/cacert.pem
       96994  assets/chaquopy/bootstrap-native/arm64-v8a/_lzma.cpython-313-aarch64-linux-android.so
       73338  assets/chaquopy/bootstrap-native/arm64-v8a/_ctypes.cpython-313-aarch64-linux-android.so
```
仅基线存在的前 8 个条目:
```
```

## 3. ABI 与 16 KB 页对齐
- lib/ 下 ABI: arm64-v8a
- 检查 .so 数量（含嵌套 zip/imy 内的 .so）: 67
- 全部 .so 的 PT_LOAD p_align >= 0x4000（16 KB 就绪）

## 4. Chaquopy 打包内容
- Chaquopy 相关条目（assets/chaquopy/**、lib/*/libpython3.x.so、libchaquopy_java.so、libc++_shared.so、libcrypto_python.so、libssl_python.so、libsqlite3_python.so）: 25 个，压缩后 17816549 bytes（16.99 MB），未压缩 26328213 bytes（25.11 MB）
```
     5713049       5713049  assets/chaquopy/requirements-common.imy
     4334436       4334436  assets/chaquopy/stdlib-common.imy
     1889254       5419800  lib/arm64-v8a/libpython3.13.so
     1814215       4544368  lib/arm64-v8a/libcrypto_python.so
     1440117       1440117  assets/chaquopy/stdlib-arm64-v8a.imy
      672346       1217120  lib/arm64-v8a/libsqlite3_python.so
      604329        604329  assets/chaquopy/bootstrap.imy
      438535        963112  lib/arm64-v8a/libssl_python.so
      350623        780904  assets/chaquopy/bootstrap-native/arm64-v8a/java/chaquopy.so
      137047        235863  assets/chaquopy/cacert.pem
       96994        243048  assets/chaquopy/bootstrap-native/arm64-v8a/_lzma.cpython-313-aarch64-linux-android.so
       73338        229024  assets/chaquopy/bootstrap-native/arm64-v8a/_ctypes.cpython-313-aarch64-linux-android.so
       66653        156744  lib/arm64-v8a/libchaquopy_java.so
       46774        115360  assets/chaquopy/bootstrap-native/arm64-v8a/_datetime.cpython-313-aarch64-linux-android.so
       42033         83648  assets/chaquopy/bootstrap-native/arm64-v8a/_bz2.cpython-313-aarch64-linux-android.so
```
- APK 内 yt-dlp（dist-info）: 版本 2026.12.06（成员 assets/chaquopy/requirements-common.imy!yt_dlp-2026.12.6.dist-info/METADATA）
- APK 内 yt_dlp/version.py(c): 成员 assets/chaquopy/requirements-common.imy!yt_dlp/version.pyc，__version__ = 未解析到
- APK 内 yt-dlp-ejs（dist-info）: 版本 0.9.0（成员 assets/chaquopy/requirements-common.imy!yt_dlp_ejs-0.9.0.dist-info/METADATA）

### 容器明细（.imy / assets 下的 .zip）
- assets/chaquopy/app.imy: 成员 1，.py 0，.pyc 1，含 yt_dlp 的成员 0，含 spike_probe: 是
  - 顶层目录（共 0，显示前 0）: 
- assets/chaquopy/bootstrap.imy: 成员 129，.py 0，.pyc 96，含 yt_dlp 的成员 0，含 spike_probe: 否
  - 顶层目录（共 3，显示前 3）: java, pkg_resources, setuptools-68.2.2.dist-info
- assets/chaquopy/requirements-arm64-v8a.imy: 成员 0，.py 0，.pyc 0，含 yt_dlp 的成员 0，含 spike_probe: 否
  - 顶层目录（共 0，显示前 0）: 
- assets/chaquopy/requirements-common.imy: 成员 1085，.py 0，.pyc 1048，含 yt_dlp 的成员 1085，含 spike_probe: 否
  - 顶层目录（共 4，显示前 4）: yt_dlp, yt_dlp-2026.12.6.dist-info, yt_dlp_ejs, yt_dlp_ejs-0.9.0.dist-info
  - yt_dlp 成员样例: yt_dlp/, yt_dlp/YoutubeDL.pyc, yt_dlp/__init__.pyc, yt_dlp/__main__.pyc, yt_dlp/aes.pyc, yt_dlp/cache.pyc
- assets/chaquopy/stdlib-arm64-v8a.imy: 成员 46，.py 0，.pyc 0，含 yt_dlp 的成员 0，含 spike_probe: 否
  - 顶层目录（共 0，显示前 0）: 
- assets/chaquopy/stdlib-common.imy: 成员 529，.py 0，.pyc 529，含 yt_dlp 的成员 0，含 spike_probe: 否
  - 顶层目录（共 30，显示前 30）: __phello__, _pyrepl, asyncio, collections, concurrent, config-3.13-aarch64-linux-android, config-3.13-x86_64-linux-android, ctypes, dbm, email, encodings, html, http, importlib, json, logging, multiprocessing, pathlib, re, sqlite3, sysconfig, tomllib, unittest, urllib, venv, wsgiref, xml, xmlrpc, zipfile, zoneinfo

## 5. 说明
- 本报告只覆盖构建与打包；运行时 import（Python.start + yt_dlp）需真机/模拟器验证，CI 无设备。
