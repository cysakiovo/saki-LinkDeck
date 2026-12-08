# 发布与签名（saki-LinkDeck v1.0.0）

本文说明如何产出可安装的 Release APK，以及 CI 签名所需的密钥库与仓库 secrets。

## 1. CI 工作流

| 工作流 | 文件 | 触发 | 产物 |
| --- | --- | --- | --- |
| Build APK | `.github/workflows/build.yml` | 所有分支 push、`v*` 标签、pull_request、workflow_dispatch | Debug APK（未签名） |
| Release APK | `.github/workflows/release.yml` | `v*` 标签、`release-verify` 分支 push、workflow_dispatch | Release APK（配置密钥后签名）+ SHA256SUMS |

两个工作流都会先跑：

1. `bash scripts/check-license-headers.sh` —— 根 LICENSE、THIRD_PARTY_NOTICES.md、docs/PROVENANCE.md 存在性，以及 core/ui 下 5 个 kit Apache-2.0 文件头检查。
2. `python3 scripts/check-provenance.py` —— 第三方来源台账反向检查（当前作用于 feature/photo 复制文件）。

构建环境：JDK 21（temurin）、Android SDK platform 37 / build-tools 37.0.0、Python 3.13（Chaquopy 需要 `buildPython("python3.13")`）、按需 NDK 与 CMake（存在 `app/src/main/cpp/CMakeLists.txt`、`app/build.gradle.kts` 含 externalNativeBuild、或 `native/enhance/src/main/cpp/CMakeLists.txt` 时安装）。

## 2. 签名密钥库

### 2.1 生成（一次性，妥善保管）

```bash
keytool -genkeypair -v \
  -keystore linkdeck-release.jks \
  -alias linkdeck \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storetype PKCS12
```

请把 `linkdeck-release.jks` 和口令离线备份；**丢失密钥库将无法为已发布版本提供覆盖升级**。

### 2.2 配置仓库 secrets

在 GitHub 仓库 Settings → Secrets and variables → Actions 添加 4 个：

| Secret | 内容 |
| --- | --- |
| `LINKDECK_KEYSTORE_BASE64` | `base64 -w0 linkdeck-release.jks` 的输出 |
| `LINKDECK_KEYSTORE_PASSWORD` | 密钥库口令 |
| `LINKDECK_KEY_ALIAS` | 密钥别名（上例为 `linkdeck`） |
| `LINKDECK_KEY_PASSWORD` | 密钥口令 |

工作流会把 base64 解到 `$RUNNER_TEMP/linkdeck-release.jks`，并通过环境变量交给 Gradle：`LINKDECK_KEYSTORE_PATH` / `LINKDECK_KEYSTORE_PASSWORD` / `LINKDECK_KEY_ALIAS` / `LINKDECK_KEY_PASSWORD`。`app/build.gradle.kts` 仅在 `LINKDECK_KEYSTORE_PATH` 非空时把 `release` signingConfig 挂到 release buildType。

### 2.3 未配置密钥时

- `release-verify` 分支与 workflow_dispatch：照常构建，产物**未签名**，日志输出 `signed=false`，`apksigner verify` 跳过。用于验证 R8 / 资源压缩 / Chaquopy / 原生库在 release 配置下能构建通过。
- `v*` 标签：照常构建并上传未签名 artifact，给 warning，**不创建 Release**；按第 6 节在本地签名后手动上传。

## 3. 发布流程

```bash
git checkout integration/v1.0.0
git pull
git tag -a v1.0.0 -m "saki LinkDeck v1.0.0"
git push origin v1.0.0
```

标签推送后 Release APK 工作流会：

1. 构建 `./gradlew :app:assembleRelease --stacktrace`（`isMinifyEnabled = true`、`isShrinkResources = true`）。
2. 签名时执行 `apksigner verify`。
3. 汇总到 `out/release/saki-LinkDeck_<标签>_release.apk` 与 `SHA256SUMS`，上传为 Actions artifact。
4. 标签触发且已配置签名时，用 `gh release create` 创建 GitHub Release 并附上 APK 与校验和；未配置签名时跳过这一步，改按第 6 节本地签名后手动上传。

## 4. 校验

```bash
sha256sum -c SHA256SUMS
apksigner verify --print-certs saki-LinkDeck_v1.0.0_release.apk
```

## 5. 常见失败

| 现象 | 原因与处理 |
| --- | --- |
| Chaquopy 找不到解释器 | 工作流缺少 `actions/setup-python` 的 3.13 步骤 |
| 标签未自动创建 Release | 4 个 secrets 未配置（现在只给 warning，不再失败）：按第 6 节本地签名后手动上传 |
| CI 签名校验失败 | `LINKDECK_KEYSTORE_BASE64` 换行损坏（需 `base64 -w0`） |
| NDK 未安装导致原生任务失败 | 探测条件未命中，检查 `native/enhance/src/main/cpp/CMakeLists.txt` 是否存在 |
| release 构建报缺失类 | R8 keep 规则不足，补充 `app/proguard-rules.pro` |

## 6. 本地签名（v1.0.0 采用）

仓库未配置签名 secrets 时，可在本地用维护者密钥库给 CI 产出的未签名 Release APK 签名：

```bash
# 1. 取 CI 的未签名 Release APK（release-verify 分支或 workflow_dispatch 的产物）
# 2. 签名：口令用环境变量传入，不写进命令行
export KS_PASS='<storePassword>'
export KS_KEY_PASS='<keyPassword>'
/opt/android-sdk/build-tools/37.0.0/apksigner sign \
  --ks /root/work/_apps/_keystore/saki-release.jks --ks-key-alias saki \
  --ks-pass env:KS_PASS --key-pass env:KS_KEY_PASS \
  --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
  --out out/signed-v1.0.0/saki-LinkDeck_v1.0.0_1_release-signed.apk \
  out/release-tag-v1.0.0/saki-LinkDeck_v1.0.0_release.apk
# 3. 校验
apksigner verify --print-certs out/signed-v1.0.0/saki-LinkDeck_v1.0.0_1_release-signed.apk
zipalign -c -P 16 4 out/signed-v1.0.0/saki-LinkDeck_v1.0.0_1_release-signed.apk
(cd out/signed-v1.0.0 && sha256sum saki-LinkDeck_v1.0.0_1_release-signed.apk > SHA256SUMS && cp SHA256SUMS saki-LinkDeck_v1.0.0_1_release-signed.apk.sha256)
```

- 密钥库：`/root/work/_apps/_keystore/saki-release.jks`（别名 `saki`），口令见同目录 `saki-release.txt`；不要提交进仓库。
- 证书：DN `CN=saki-VideoCut, OU=Personal, O=Personal, L=NA, ST=NA, C=CN`，RSA 2048，SHA-256 `68e1e1e7bd2d2cb075bd1cba7b2f6e67ca277b443a658195414ea2f56952004f`（与旧版 saki-VideoCut 同一密钥库，可覆盖安装）。
- **v1.0.0 正式发布产物**（标签 `v1.0.0` → `8a7e039`，Release APK run 48026696106，未签名源 32,834,838 B / sha256 `fe6e42a7d4e43a80ff87b50df02b4cdf9342e02c4d5c5fa558d3921a99e75178`）：`out/signed-v1.0.0/saki-LinkDeck_v1.0.0_1_release-signed.apk` = 32,838,174 B，sha256 `3d515046a3749046c9baa46090ac2910405cadd46a36791f7e6b71f4306c90f5`；同目录 `SHA256SUMS` 与 `saki-LinkDeck_v1.0.0_1_release-signed.apk.sha256`。
- 已发布到 <https://github.com/cysakiovo/saki-LinkDeck/releases/tag/v1.0.0>（release id 473489762，2026-12-08T09:24:40Z），三个资产：APK、同名 `.sha256`（应用内「检查更新」按 `<apk 名>.sha256` 查找摘要，见 `core/data/.../update/UpdateChecker.kt`）、`SHA256SUMS`。
- 预备产物（integration/v1.0.0 `d15b432`，Release APK run 48024000421，未签名源 sha256 `57fadf41bc429e16f379bb07d89fc637976b18019133531cd062b20a042b2a70`）：32,838,174 B，sha256 `3d6329fb4fedf8c0981b529b3241261e47e25c710d87076a8a96cd6384b6267b`；与标签版同源码但字节不同（构建时间戳），已归档到 `out/signed-stale-156f2fc/`。
- 历史产物（156f2fc 状态，已归档到 `out/signed-stale-156f2fc/`）：32,817,694 B，sha256 `6d1189890ec91db2cd738eb572a99e874e4abf2068219a91ca2a0f18d2033cba`。
- 注意：`zipalign` 的 `-P 16` 不能与 `-p` 同用；Release 产物本身已对齐，无需再 `zipalign`。
- 签名后用 GitHub Releases 手动上传该 APK 与 `SHA256SUMS`（标签触发时若未配置 secrets，CI 只给 warning，不创建 Release）。
