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
- 升级规则：**同名同签名，`versionCode` 只增不减**。`versionName` 固定 4.0，`versionCode` 由 CI 在每次推送时自增：取「上一次 Release 说明里的 versionCode」与仓库 `version.txt` 的较大者再 +1，构建期只改写 runner 上的那份文件、不回写仓库。所以 `version.txt` 是下限基线，不再需要手动 +1；本地构建仍按它的当前值出包。

## 目录

```
app/AndroidManifest.xml   版本号、权限、一个 receiver 与两个 provider 声明
app/src/                  MainActivity、Installer、InstallReceiver、ApkProvider、
                          ComponentCheck、UpdateManager、ShellRunner、
                          LogFile、LogActivity、Diagnostics、CrashGuard、Text
app/res/                  图标与 resources（values / values-en）
app/assets/               三个组件的原始 APK（Shizuku / Dhizuku / TelemetryCleaner），构建时用 aapt2 -A 打进包里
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
| 发版方式 | tag 已存在就 `gh release upload --clobber` 用**同名资产**覆盖（不累积历史包），不存在则 `gh release create`；上传后按白名单清掉其余资产，Release 里只留当前这一个 APK |
| versionCode | **由 CI 自增**：取上一次 Release 说明里的 versionCode 与仓库根 `version.txt` 的较大者再 +1；推送后无需改文件。本地构建按 `version.txt` 当前值出包，`scripts/check-version.sh` 在本地构建与 CI 里统一校验格式、`versionName`、递增和包内注入（详见下节） |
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
4. `versionCode` 由 `Read version` 步骤自增并校验（见下节），这里只回显。

`latest.json` 由 Pages Function 实时读 Release 生成（见「站点发布」一节），R2 镜像由独立的发版流程发布。SHA-256 只出现在 Release 说明和 `latest.json` 里，README 不写死——构建不可复现，写进文档每次都得改。

### versionCode 与产物文件名

分支名和 `versionName` 都固定成 `4.0`，每次发布只能靠 `versionCode` 区分。它由 CI 自增，仓库里的 `version.txt` 退化为下限基线：

- 位置：仓库根的 `version.txt`，就一行数字（如 `90`）；
- 规矩：**推送即自增，不用改文件**。CI 取「上一次 Release 说明里的 `versionCode N`」与 `version.txt` 的较大者再 +1，写进 runner 上的临时文件，不回写仓库——所以连续推送不会重复号，也不会产生 CI 反推提交；
- `version.txt` 什么时候要动：想让下一次发版跳到一个更大的号时手写成该值即可（会被取 max 后 +1）；改这里不是发版必要步骤。
- 怎么打进去：`build.sh` 读 `version.txt`，通过 `aapt2 link --version-code <n> --replace-version` 写进 APK；`--version-code` 只在 manifest 缺这个字段时注入，必须配 `--replace-version` 才会覆盖，`app/AndroidManifest.xml` 里的 `versionCode="33"` 只是兜底，正常构建用不到；
- 一处脚本管四处校验：`scripts/check-version.sh`。本地 `build.sh` 每次构建都先跑它，CI 也调它，规则只有一套：① `version.txt` 必须是纯数字正整数（写 `86 # 下次` 会直接报错——以前 `tr -dc 0-9` 会把它悄悄读成 86）；② `versionName` 必须等于分支名；③ 传了 `--prev` 时必须大于上一次发布的号；④ 传了 `--apk` 时包内 `versionCode` / `versionName` 必须与期望一致。
- CI 里的三处调用：`Read version` 先从 `gh release view --json body` 取上次的 `versionCode N`（说明由本工作流生成，格式 `**Dhizuku 工具箱 4.0（versionCode N）**`），算出本次号并写回工作区 `version.txt`，再跑 `--name --prev` 自检；`Build signed APK` 用这个号出包；`Verify installs over the previous build` 跑 `--apk`，确认号真的注入了包内。说明被手改过、取不到上一次的号时 `PREV=0`，则退化为 `version.txt + 1`。
- 推送前想本地先知道会不会被 CI 拦（需要 `gh` 已登录）：
  ```bash
  bash scripts/check-version.sh --prev "$(gh release view v4.0 --json body -q .body \
    | grep -oE 'versionCode [0-9]+' | grep -oE '[0-9]+' | head -1)"
  ```

产物文件名固定，不带 versionCode：GitHub 资产与 Pages 路径都是 `DhizukuToolbox-v4.0.apk`，R2 对象是 `dhizuku-toolbox-4.0.apk`。每次发版覆盖同名文件，好处是外部索引站（如 shizuku-modules 的目录页，release 信息有 7 天缓存）和用户收藏的直链永远指向当前包；代价是覆盖走「删旧传新」，Release 的下载计数每次归零，且替换过程中有几十秒无资产的空窗。`latest.json` 的 `url` 带 `?v=<versionCode>`，用来绕开 CDN 对同名文件的缓存。

历史上资产名带过 `-vcNN`，同一个 tag 下累积多个包，结果目录站缓存里的链接长期指向已删除的旧包，才改成现在这样。

本地构建读同一个 `version.txt`，所以本地测试包和正式包里号一致；装了测试包之后 App 内「检查更新」不会提示同号的正式包，这是预期行为。

### 站点上的两个组件接口

`docs/site/functions/` 下是 Pages Functions，随手部署一起上线，不需要单独配置：

| 路径 | 返回 | 谁在用 |
|---|---|---|
| `/components.json` | `{"仓库": "版本"}`，扁平结构，不从 GitHub 直连 | 老版本 App 的「检查更新」只认这个形状 |
| `/components-update.json` | `{"仓库": {"tag","name","url","upstream"}}`，抓 release 页拿正式 APK（跳过 testkey/debug 变体），缓存 30 分钟 | 新版本的组件在线更新 |
| `/components-dl/<owner>/<repo>/<tag>/<file>.apk` | 组件包本体，边缘拉取上游后流式回传，按 URL 缓存 24 小时；白名单三仓、只收 `.apk` | App 下载组件包（`upstream` 是直连兜底） |

分成两个路径是因为改 `components.json` 的形状会把已发布版本的「检查更新」整块弄挂；老 App 只读第一个，永远不会碰到新结构。取数据刻意不碰 `api.github.com`：未认证限流是每 IP 60 次/小时，Workers 共享出口常被整段打满，第一版就是这么在线上返回空对象的。改抓 `github.com/<repo>/releases/latest` 的 302 拿 tag、`/releases/expanded_assets/<tag>` 拿资产列表，不消耗 API 额度；解析失败就返回空对象，App 只会回落到内置包。

在线更新不返回 sha256，也不信它：App 下载后自己核对包名、记录过的签名证书（`APK_CERT_SHA`）、versionCode 是否高于已装、minSdk 是否适配，四项全过才进安装会话，任何一项不过就删包并回落内置包。也就是说上游即使被换包，签名对不上就装不进去。

### 站点与更新清单

`build.yml` 只出 APK 和 GitHub Release，不碰 Cloudflare：公开仓库里不存任何 Cloudflare 凭据。也正因为凭据只在本仓库，**公开仓库的流水线没法反过来触发部署**——跨仓库触发要一个能操作本仓库的 token，那是另一种形式的凭据外置。

`latest.json` 因此不再由部署生成，改成一个 Pages Function（`docs/site/functions/latest.json.js`）：每次请求实时读本仓库最新的 Release，从说明里解析 `versionCode` 与 `APK SHA-256`，从资产列表取文件名，返回与旧清单同形状的 JSON。结果是**推送即生效**，不需要任何部署动作，也不需要定时任务。

| 路径 | 做什么 |
|---|---|
| `/latest.json` | 实时读 Release 拼清单；抓不到上游就退回上一次成功的结果，一次都没成功过才返回 502 |
| `/apk/<文件名>.apk` | 把 `releases/latest/download/<文件名>` 从边缘中转出去，按含 `?v=<versionCode>` 的完整 URL 缓存 24 小时 |
| R2 镜像 | `/latest.json` 生成清单时顺带写 R2：包的 `customMetadata.sha256` 变了才重写包，清单的 `sha256` 变了才重写清单。发版后第一次被请求即同步，不依赖任何 CI 触发 |
| `/components-dl/...` | 第三方组件包的中转（白名单三个仓库） |

两者都不碰 `api.github.com`（未认证 60 次/小时，Workers 出口常被整段打满），走 `releases/latest` 的 302 与页面 HTML。

`index.html` 与 `components-fallback.json` 仍由 `deploy-toolbox` 发布，只在改模板时手动跑一次：

| 项 | 说明 |
|---|---|
| 触发 | 手动 Run workflow（不再有定时任务） |
| 输入 | 公开仓库 `4.0` 的 `docs/site`，加最新 Release 里的 APK |
| 幂等 | 比对线上 `latest.json` 的 sha256，一致就跳过 |
| 强制刷新 | `force=true`：改站点模板或 `functions/` 时必须用，否则 sha 相同会被跳过 |
| 做什么 | 只在第一次或改模板时用：给项目挂 R2 binding、`wrangler pages deploy` 到 `dhizuku-toolbox`，顺带把包与清单传一份到桶 `yournote-apk`，最后回读校验清单可解析、`/apk` 中转可下载 |
| 为什么不用它刷新清单 | 清单由 Function 实时生成，发版不需要部署；这条链路只负责「站点模板/函数代码变了要上线」 |
| 凭据 | 该仓库的 `CF_API`，权限 Account → R2 Storage:Edit、Cloudflare Pages:Edit |

改完 `docs/site/functions/` 必须跑一次部署，否则新函数不在线上。发版本身不需要任何部署：清单实时读 Release，顺带把 R2 也刷成同一份，两条线路不会再出现号不一致。

## 分支约定

- 默认分支即主线（现在是 `4.0`），版本号与分支名对齐：分支 `4.0` 对应 `versionName 4.0`。
- 分支只在你明确要求时才建：分支名取下一个版本号（`versionName` / `versionCode` 各 +1），建完设为默认分支，并把 `build.yml` 里的 `branches` 列表换成新分支。
- 发版后 README 的下载链接因为是固定名不用改；只有换 tag（如 `v5.0`）时才需要更新 README 里的文件名与版本号（哈希不上 README）。

## 常见失败

| 现象 | 原因 |
|---|---|
| 运行时 `NoClassDefFoundError: moe/shizuku/...` | `d8` 少传 `aidl` 或 `shared` 的 `classes.jar` |
| 生成的 APK 装不上、提示与已安装版本冲突 | 签名不是同一套 keystore，或 `versionCode` 没递增 |
| 构建直接退出并提示「请先设置签名口令」 | 没传 `KS_PASS` |
| `aapt2 link` 报找不到资源 | `build/res/res.zip` 没先生成，或 `app/res` 路径写错 |
| 安装界面不弹（改代码后调试） | 这是应用内逻辑问题，不是构建问题，见 README「实现要点」里 `STATUS_PENDING_USER_ACTION` 一条 |