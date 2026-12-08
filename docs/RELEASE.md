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
- `v*` 标签：**直接失败**（门禁），避免发布未签名安装包。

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
4. 标签触发时用 `gh release create` 创建 GitHub Release 并附上 APK 与校验和。

## 4. 校验

```bash
sha256sum -c SHA256SUMS
apksigner verify --print-certs saki-LinkDeck_v1.0.0_release.apk
```

## 5. 常见失败

| 现象 | 原因与处理 |
| --- | --- |
| Chaquopy 找不到解释器 | 工作流缺少 `actions/setup-python` 的 3.13 步骤 |
| 标签发布在签名门禁处失败 | 4 个 secrets 未配置，或 `LINKDECK_KEYSTORE_BASE64` 换行损坏（需 `base64 -w0`） |
| NDK 未安装导致原生任务失败 | 探测条件未命中，检查 `native/enhance/src/main/cpp/CMakeLists.txt` 是否存在 |
| release 构建报缺失类 | R8 keep 规则不足，补充 `app/proguard-rules.pro` |
