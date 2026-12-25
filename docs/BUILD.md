# 从源码构建

仓库不使用 Gradle，`build.sh` 直接用 build-tools 走完整链路：`aapt2 compile` → `aapt2 link` → `javac` → `d8` → `zipalign` → `apksigner`。全程一条命令。

## 环境要求

| 项 | 版本 / 位置 |
|---|---|
| JDK | 17（`JAVA_HOME` 指向它） |
| Android build-tools | 34，目录内容需有 `aapt2` / `d8` / `zipalign` / `apksigner` |
| Android platform | android-34 的 `android.jar` |
| 环境变量 | `KS_PASS`（签名口令，必填）、`ANDROID_SDK_ROOT`；脚本自动识别两种 SDK 布局：本机缓存式（`$SDK/bt/android-14`、`$SDK/plat/android-34/android.jar`）与标准式（`$SDK/build-tools/<版本>`、`$SDK/platforms/android-34/android.jar`），都找不到时取版本号最大的一个 |

`ANDROID_SDK_ROOT` 不设时脚本会回退到作者机器上的 `/home/user/.cache/android-build/sdk`，别人构建请显式传入。

## 构建

```bash
export ANDROID_SDK_ROOT=/path/to/sdk   # 需含 bt/android-14 与 plat/android-34
KS_PASS=你的口令 bash build.sh
```

可用环境变量覆盖默认值：`KS`（密钥库路径，默认 `./keystore.jks`）、`KS_ALIAS`（默认 `toolbox`）、`OUT`（产物路径，默认仓库上一级的 `Dhizuku工具箱.apk`）。

产物固定输出到仓库上一级目录的 `Dhizuku工具箱.apk`（`OUT="$ROOT/../Dhizuku工具箱.apk"`）。脚本最后会打印签名证书摘要与 `badging` 前三行，用来确认包名、版本号、签名没跑偏。

## 签名

- 签名用仓库外的 `keystore.jks`，`.gitignore` 已排除，不随仓库分发。口令只从环境变量 `KS_PASS` 读取，脚本里不再落明文；没有 keystore 时脚本直接报错退出，不会自动生成，避免有人拿一次性密钥签了发布包。
- 已发布版本签名证书 SHA-256：`178ea3117d32f3bb003a8ffc63f9e3ec8a2c10fec250c508de613a7aeb4879cc`。换签名会导致无法覆盖安装，用户必须先卸载。
- 升级规则：**同名同签名，`versionCode` 只增不减**。`versionName` 固定 4.0，`versionCode` 由 CI 每次自动重算（见下节），本地构建时才会用 manifest 里写死的值（33），所以本地测试包不参与发版编号。

## 目录

```
app/AndroidManifest.xml   版本号、权限、两个 provider 声明
app/src/                  MainActivity（UI 与全部逻辑）、InstallReceiver、ApkProvider
app/res/                  图标与布局资源
app/assets/               四个组件的原始 APK，构建时用 aapt2 -A 打进包里
libs/{api,provider,aidl,shared}/classes.jar   Shizuku AIDL 依赖
build.sh                  构建脚本
```

`libs/*.aar` 被 `.gitignore` 排除，只提交解包出来的 `classes.jar`，避免仓库里同时存在两种形态。

## Shizuku 依赖的来历

`dev.rikka.shizuku:api` 只是接口壳，AIDL 的接口体在 `:aidl` 与 `:shared` 两个坐标里。手工构建时四个 jar 都要进 `javac -classpath` 和 `d8`，漏掉后两个能编译通过，但运行到 shell 相关代码会崩在 `NoClassDefFoundError: moe/shizuku/server/IShizukuApplication$Stub`。

需要重新取依赖时，从 Maven Central 拉 aar 再解包：

```bash
for a in api provider aidl shared; do
  curl -LO "https://repo1.maven.org/maven2/dev/rikka/shizuku/$a/13.1.5/$a-13.1.5.aar"
  unzip -o -j "$a-13.1.5.aar" classes.jar -d "libs/$a/"
done
```

`libs/` 下不要放 aar，`d8` 只吃 jar；混放会让 `find` 出来的输入重复。

注意 jar 版本与随包的 Shizuku APK 版本是两回事：APK 是 13.6.0，接口 jar 不一定同号。上面的 13.1.5 只是示例坐标，仓库里提交的是当前实测可用的那份，升级以「能编过、运行不崩」为准，不必强行对齐。

## 用 GitHub Actions 构建与发布

`.github/workflows/build.yml`（`Android CI`）与 yournote 的 `android-build.yml` 同一套骨架：**推当前主线分支就构建并发版**，分支名即版本名。

| 项 | 规则 |
|---|---|
| 触发 | push 到 `4.0`（改 README / docs 不触发）、手动 Run workflow |
| Release 名 / tag | 分支名 `4.0` → tag `v4.0`、标题 `Dhizuku 工具箱 4.0` |
| 发版方式 | tag 已存在就 `gh release upload --clobber` 上传**新的资产名**（不覆盖历史包），不存在则 `gh release create` |
| versionCode | **CI 自动递增**：遍历同 tag 全部 apk 资产、逐个读 versionCode 取最大值 `PREV`，再算 `max(manifest, PREV+1)` 写进 `AndroidManifest.xml` 后构建（详见下节） |
| 并发 | 同一 ref 连续推送取消上一轮，只留最新 |

仓库需配置两个 Secret：

| Secret | 内容 |
|---|---|
| `KS_B64` | `keystore.jks` 的 base64：`base64 -w0 keystore.jks`（macOS 用 `base64 -i keystore.jks`） |
| `KS_PASS` | 密钥库口令 |

构建后有一道「能不能覆盖安装」的合闸（`Verify installs over the previous build`），任一不过都不会发版：

1. 包名必须还是 `com.toolbox.dhizuku`；
2. `apksigner --print-certs` 的证书 SHA-256 必须等于 `178ea311…4879cc`；
3. `v3` 签名方案必须为 `true`；`minSdk < 28` 时还要求 `v2`（`minSdk ≥ 28` 时 apksigner 只出 v3，v3 自 Android 9 起支持，属正常结果）；
4. `versionCode` 不能小于同名 Release 里的包。自动递增之后这条恒成立，留着当保险：万一前一步没读到旧包，会在这里拦住。

发完 Release 还要更新 Pages / R2 的 `latest.json`（yournote 仓库的 `r2-put.yml`、`pages-deploy.yml`），以及 README 的下载链接与版本号。SHA-256 只出现在 Release 说明和 `latest.json` 里，README 不写死——构建不可复现，写进文档每次都得改。

### versionCode 与产物文件名

分支名和 `versionName` 都固定成 `4.0`，每次发布只能靠 `versionCode` 区分。计算在 `Bump versionCode` 步骤里，四步：

1. 读 `app/AndroidManifest.xml` 的 `android:versionCode`（仓库里写死 33）→ 下限 `MANIFEST_VC`；
2. 列出 Release `v4.0` 下所有 `.apk` 资产的 URL；
3. 逐个下载、`aapt2 dump badging` 读出各自 versionCode，取最大值 `PREV`；
4. `PREV >= MANIFEST_VC` 时 `VC = PREV + 1`，否则 `VC = MANIFEST_VC`，随后 `sed` 写回 manifest 再构建。

manifest 里那个 33 只是兜底：Release 为空或资产全都比 33 旧时才会用上。

产物文件名一律带 versionCode：GitHub 资产 `DhizukuToolbox-v4.0-vc71.apk`、Pages 同路径、R2 对象 `dhizuku-toolbox-4.0-vc71.apk`。所以同一个 tag 下会累积多个包，**不要**用 `head -1`、`sort`、文件名排序去挑「最新那个」——文件名里的 `4.0.apk` 和 `4.0-vc71.apk` 字典序关系会骗人，只能读包里的 versionCode 比较。曾经因为 `head -1` 只读到最早的 vc69，算出的新号撞上已存在的 vc70，导致同名资产被覆盖、版本号停在同一数字。

App 侧下载只认 `latest.json` 的 `url`（Pages），R2 只作兜底：先试带 `-vc<code>` 的对象名，再回退旧的不带 vc 的对象。

### Cloudflare 镜像（可选）

`Publish to Cloudflare (R2 + Pages)` 这一步只用**本仓库自己的** `CF_API_TOKEN`，不再跨仓库派发 yournote 的工作流：

| 项 | 说明 |
|---|---|
| Secret 名 | `CF_API_TOKEN`（仓库级） |
| Token 权限 | Account → R2 Storage:Edit、Cloudflare Pages:Edit（Cloudflare 的 token 本身是账号级的，一把能用遍所有仓库） |
| 缺失时 | 整步跳过，只留 warning，GitHub Release 照常发布 |
| 做什么 | 上传 `dhizuku-toolbox-<版本>.apk` 与 `dhizuku-toolbox-latest.json` 到 R2 桶 `yournote-apk`，再把 `docs/site/index.html` 填值后连同 APK、`latest.json` 一起 `wrangler pages deploy` |
| 账号 ID | 不另存，运行时用 token 查 `/accounts` 得到 |

GitHub 个人账号**没有**「用户级 Actions Secrets」（只有 Codespaces 有 user secrets），能跨仓库共享的只有 **Organization secret**。所以「一把钥匙所有仓库都能用」的现实做法是：Cloudflare 侧那一把 token 通用，各仓库各存一份同名 `CF_API_TOKEN`。真要集中管理，得把仓库放进自己创建的组织，改用 org secret。

## 分支约定

- 默认分支即主线（现在是 `4.0`），版本号与分支名对齐：分支 `4.0` 对应 `versionName 4.0`。
- 分支只在你明确要求时才建：分支名取下一个版本号（`versionName` / `versionCode` 各 +1），建完设为默认分支，并把 `build.yml` 里的 `branches` 列表换成新分支。
- 发版后同步 Pages / R2 清单与 README 的下载链接、版本号（哈希不上 README）。

## 常见失败

| 现象 | 原因 |
|---|---|
| 运行时 `NoClassDefFoundError: moe/shizuku/...` | `d8` 少传 `aidl` 或 `shared` 的 `classes.jar` |
| 生成的 APK 装不上、提示与已安装版本冲突 | 签名不是同一套 keystore，或 `versionCode` 没递增 |
| 构建直接退出并提示「请先设置签名口令」 | 没传 `KS_PASS` |
| `aapt2 link` 报找不到资源 | `build/res/res.zip` 没先生成，或 `app/res` 路径写错 |
| 安装界面不弹（改代码后调试） | 这是应用内逻辑问题，不是构建问题，见 README「实现要点」里 `STATUS_PENDING_USER_ACTION` 一条 |