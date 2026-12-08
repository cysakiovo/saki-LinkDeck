# Chaquopy V1 spike 构建报告（CI 自动生成）

- 生成时间（UTC）: 2026-12-08 04:26:04
- 工具链: AGP 9.4.1 / Gradle 9.7.1 / Kotlin 2.4.20 / JDK 21 / compileSdk 37.0 / minSdk 31
- Chaquopy 17.2.0 + Python 3.13 + pip: yt-dlp==2026.12.06, yt-dlp-ejs==0.9.0

## 1. 构建结果
- Gradle 结论: BUILD SUCCESSFUL

## 2. 产物体积
- spike APK: app/build/outputs/apk/debug/KernelSUStyleUIKit_v0.1.2_102-debug.apk，总大小 41702627 bytes（39.77 MB）
- 基线 APK（probe/kit-toolchain，无 Chaquopy、未过滤 ABI）: /tmp/baseline/KernelSUStyleUIKit_v0.1.2_102-debug.apk，总大小 23863836 bytes（22.76 MB）
- 原始差值: +17838791 bytes（17.01 MB）
- 仅 spike 存在的条目合计（压缩后）: 17821556 bytes（17.00 MB）
- 仅基线存在的条目合计（压缩后，多为 abiFilters 过滤掉的其他 ABI）: 0 bytes（0.00 MB）
- **估算 Chaquopy 净增量 ≈ 原始差值 + 被过滤 ABI 体积 = 17838791 bytes（17.01 MB）**

仅 spike 存在的前 12 个条目（压缩后字节）:
```
     5713042  assets/chaquopy/requirements-common.imy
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
- Chaquopy 相关条目（assets/chaquopy/**、lib/*/libpython3.x.so、libchaquopy_java.so、libc++_shared.so）: 22 个，压缩后 14891445 bytes（14.20 MB），未压缩 19603606 bytes（18.70 MB）
```
     5713042       5713042  assets/chaquopy/requirements-common.imy
     4334436       4334436  assets/chaquopy/stdlib-common.imy
     1889254       5419800  lib/arm64-v8a/libpython3.13.so
     1440117       1440117  assets/chaquopy/stdlib-arm64-v8a.imy
      604329        604329  assets/chaquopy/bootstrap.imy
      350623        780904  assets/chaquopy/bootstrap-native/arm64-v8a/java/chaquopy.so
      137047        235863  assets/chaquopy/cacert.pem
       96994        243048  assets/chaquopy/bootstrap-native/arm64-v8a/_lzma.cpython-313-aarch64-linux-android.so
       73338        229024  assets/chaquopy/bootstrap-native/arm64-v8a/_ctypes.cpython-313-aarch64-linux-android.so
       66653        156744  lib/arm64-v8a/libchaquopy_java.so
       46774        115360  assets/chaquopy/bootstrap-native/arm64-v8a/_datetime.cpython-313-aarch64-linux-android.so
       42033         83648  assets/chaquopy/bootstrap-native/arm64-v8a/_bz2.cpython-313-aarch64-linux-android.so
       27755         66024  assets/chaquopy/bootstrap-native/arm64-v8a/math.cpython-313-aarch64-linux-android.so
       17193         44176  assets/chaquopy/bootstrap-native/arm64-v8a/zlib.cpython-313-aarch64-linux-android.so
       16228         48800  assets/chaquopy/bootstrap-native/arm64-v8a/_struct.cpython-313-aarch64-linux-android.so
```
- APK 内未找到 yt_dlp/version.py
- APK 内 yt-dlp-ejs: 成员 assets/chaquopy/requirements-common.imy!yt_dlp_ejs/，版本 未解析到

## 5. 说明
- 本报告只覆盖构建与打包；运行时 import（Python.start + yt_dlp）需真机/模拟器验证，CI 无设备。
