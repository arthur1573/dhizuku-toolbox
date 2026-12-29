# Dhizuku 工具箱

[English](README.en.md)　·　中文

`com.toolbox.dhizuku` · versionName 4.0 · versionCode 见 `version.txt`

vivo / OriginOS 上的免 root Dhizuku 部署器。APK 内置 Shizuku 13.6.0、Dhizuku 2.13.1、TelemetryCleaner 1.7 三个上游原版包，在应用内安装、引导清掉阻塞项、把 Dhizuku 设为设备所有者，再用同一套权限清理厂商遥测组件。

> 设备所有者为系统级身份，只能手动撤销，带该身份时应用无法卸载。发布签名必须与下述证书一致，否则老用户需先卸载才能升级。

## 下载

手机打开 **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)**，下载安装。首次需要允许「安装未知应用」；新版本直接覆盖，不用卸载。

文件名固定为 `DhizukuToolbox-v4.0.apk`（R2 上为 `dhizuku-toolbox-4.0.apk`），每次发版覆盖同名文件，收藏的直链长期有效。

| 线路 | 地址 |
|---|---|
| Cloudflare Pages | <https://dhizuku-toolbox.pages.dev/> |
| Cloudflare R2 | <https://pub-a307354ef46d491a977537361a335951.r2.dev/> |
| GitHub Release | <https://github.com/arthur1573/dhizuku-toolbox/releases/latest> |

## 环境

| 项 | 要求 |
|---|---|
| 系统 | Android 9（API 28）以上，targetSdk 34 |
| Shizuku 配对 | 无线调试需 Android 11 以上 |
| 前置 | 无 root、无电脑；权限全部来自 Shizuku 的 shell（UID 2000） |
| 权限 | `REQUEST_INSTALL_PACKAGES`、`INTERNET`、`ACCESS_NETWORK_STATE`、`QUERY_ALL_PACKAGES`、`moe.shizuku.manager.permission.API_V23` |

四个包各自的 minSdk（取自各自 APK 的 manifest，整体取最高者，所以本应用要求 Android 9）：

| 包 | 版本 | minSdk | 最低系统 |
|---|---|---|---|
| Dhizuku 工具箱 | 4.0 | 28 | Android 9 |
| Shizuku | 13.6.0 | 24 | Android 7.0 |
| Dhizuku | 2.13.1 | 23 | Android 6.0 |
| 遥测组件清理 | 1.7 | 28 | Android 9 |

## 使用方法

第一次用按顺序点，别跳步；vivo 之外换对应系统入口。

1. **安装组件**：点「安装全部」，允许安装未知应用，三行都变「已安装」。点「检查更新」后，上游有比内置包新的版本时，点该组件行或再点「安装全部」会直接下载并安装（下载包按记录的签名证书校验，不过就丢弃）。
2. **Shizuku 设置**：点「配对 Shizuku」（没有开发者选项时它先带你去「关于手机 → 软件版本号」连点 7 次），开「无线调试」，点「启动 Shizuku」，在 Shizuku 里点「通过无线调试启动」；6 位码在通知栏里，输完点「配对」，本页 Shizuku 那行变「已运行」。
3. **Dhizuku 设置**：这区会列出挡路项，先按「3.1 删除账户」「3.2 重置原子隐私系统」「3.3 卸载豆包」逐个点开照指引手动清掉；再点「3.4 用 Shizuku 激活 Dhizuku」，自检通过后它打开 Dhizuku，在那边点「激活（通过 Shizuku）」，本页那行变「已激活运行中」即成功。
4. **清理遥测**：点「打开遥测组件清理」，它的「设置」里开「增强版」，再按它界面清。
5. **完成**：要撤销激活，点「取消激活」，按提示手动确认。

## 实现要点

- **组件安装**：三份上游 APK 放在 `app/assets/`，走 `PackageInstaller` 会话，`STATUS_PENDING_USER_ACTION` 时拉起系统确认界面，不静默安装。
- **权限链路**：只用 Shizuku 的 Binder 代理（`libs/{api,provider,aidl,shared}/classes.jar`），不请求 root。shell 权限被 ROM 拦截的组件，交由上游 TelemetryCleaner 的 `app_process` 通道处理，本应用不代做。
- **设备所有者的硬前置**：`DevicePolicyManager` 要求设备上没有额外用户、没有 AccountManager 账号、且已无 device owner，三者缺一即被系统拒绝：
    - 额外 Android 用户（vivo 原子隐私系统会占一个）→ `pm list users` 多于机主就失败；
    - 系统账号（豆包注册在 AccountManager 的账号在「用户与账号」里删不掉）→ `dpm` 报 `already has accounts`；
    - 已有 device owner → 先撤销再激活。

    点「用 Shizuku 激活 Dhizuku」会先跑一遍预检，结果按阻塞项拼成黄字提示；通过后打开 Dhizuku，由用户点它界面的「激活（通过 Shizuku）」。

- **不可逆操作不代执行**：卸载、禁用、清理一律跳到系统界面或上游应用里由人确认，本应用不静默做。
- **组件版本**：`ComponentCheck.REMOTE` 存内置版本；线上最新版本由 Pages Function `docs/site/functions/components.json.js` 聚合上游 Releases，应用读 `https://dhizuku-toolbox.pages.dev/components.json`，不直连 GitHub。
- **双语文案**：`Text.T(zh, en)` 承载全部界面文案，`Text.MODE` 取 AUTO/ZH/EN（prefs 键 `lang`）；切换走 `recreate()` 并恢复 `scrollView` 位置，`strings.xml` / `values-en` 只放应用名与日志页标题。API 33+ 通过 `LocaleManager.setApplicationLocales` 同步给系统，桌面图标名随之变化。
- **日志与诊断**：`LogFile` 写 `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log`（超 512 KB 转存 `.1`）；`CrashGuard` 记录上次异常退出，首屏挂提示条；`Diagnostics` 汇总机型、系统、组件状态、账号与用户列表、日志尾部 60 行并复制到剪贴板。

## 目录

| 路径 | 内容 |
|---|---|
| `app/AndroidManifest.xml` | 版本、权限、一个 receiver 与两个 provider |
| `app/src/com/toolbox/dhizuku/` | `MainActivity`、`Installer`、`InstallReceiver`、`ApkProvider`、`ComponentCheck`、`UpdateManager`、`ShellRunner`、`LogFile`、`LogActivity`、`Diagnostics`、`CrashGuard`、`Text` |
| `app/res/` | 图标、`values` / `values-en` |
| `app/assets/` | 三个上游组件 APK，`aapt2 -A` 打进包 |
| `libs/{api,provider,aidl,shared}/classes.jar` | Shizuku AIDL 依赖 |
| `build.sh` | 无 Gradle 构建：`aapt2` → `javac` → `d8` → `zipalign` → `apksigner` |
| `version.txt` | versionCode |
| `docs/BUILD.md` | 构建、签名、CI、Cloudflare 镜像细则 |
| `docs/site/` | Pages 站点与 Functions |

## 构建

```bash
export ANDROID_SDK_ROOT=/path/to/sdk   # 需含 build-tools 34 与 platforms/android-34
KS_PASS=你的口令 bash build.sh
```

可覆盖 `KS`（密钥库路径）、`KS_ALIAS`、`OUT`（产物路径）。签名、SDK 布局、`d8` 依赖与 CI 守门规则见 [docs/BUILD.md](docs/BUILD.md)。

## 发布契约

| 项 | 值 |
|---|---|
| 签名证书 SHA-256 | `178eaa3117d32f3bb003a8fffc63f9e3ec8a2c10fec250c508de613a7aeb4879cc` |
| versionName | `4.0`，与分支名一致 |
| versionCode | `version.txt`，改代码时手动 +1；`scripts/check-version.sh` 校验格式、递增与包内一致 |
| Release 资产名 | `DhizukuToolbox-v4.0.apk`，固定名同名覆盖 |
| 更新清单 | `https://dhizuku-toolbox.pages.dev/latest.json` |

## 排错

| 现象 | 处理 |
|---|---|
| 激活按钮报额外用户 / 系统账号 | 按「删除账户」「重置原子隐私系统」「卸载豆包」三步清掉阻塞项后重试，`pm list users` 与 `dumpsys account` 可在页内 Shell 区自查 |
| Shizuku 未运行或未授权 | 先「启动 Shizuku」完成无线调试配对，再在激活区允许授权 |
| 应用内更新下载后校验失败 | 换线路重试：R2 固定名 → 历史 `-vcNN` 兜底；末尾 `?v=<versionCode>` 用于绕开 CDN 缓存 |
| 崩溃后无法复现 | 首屏红条进日志页看堆栈，或点「生成诊断信息」把快照贴出来 |

## 第三方组件

三个组件为上游原版未修改，版权归各自作者，许可证与完整声明见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

| 组件 | 内置版本 | 上游 |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　版本历史 [docs/CHANGELOG.md](docs/CHANGELOG.md)
