# Dhizuku 工具箱

[English](README.en.md)　·　中文

`com.toolbox.dhizuku` · versionName 4.0 · versionCode 由 CI 在每次推送时自增

vivo / OriginOS 上的免 root Dhizuku 部署器。APK 内置 Shizuku 13.6.0、Dhizuku 2.13.1、TelemetryCleaner 1.7 三个上游原版包，在应用内安装、引导清掉阻塞项、把 Dhizuku 设为设备所有者，再用同一套权限清理厂商遥测组件。

> 设备所有者为系统级身份，只能手动撤销，带该身份时应用无法卸载。发布签名必须与下述证书一致，否则老用户需先卸载才能升级。

## 下载

手机打开 **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** 下载安装。首次需允许「安装未知应用」，之后直接覆盖。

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
| 前置 | 无 root、无电脑；权限来自 Shizuku 的 shell（UID 2000） |
| 权限 | `REQUEST_INSTALL_PACKAGES`、`INTERNET`、`ACCESS_NETWORK_STATE`、`QUERY_ALL_PACKAGES`、`moe.shizuku.manager.permission.API_V23` |

三个组件的 minSdk 取自各自 manifest，取最高者，故整体要求 Android 9：

| 包 | 版本 | minSdk | 最低系统 |
|---|---|---|---|
| Dhizuku 工具箱 | 4.0 | 28 | Android 9 |
| Shizuku | 13.6.0 | 24 | Android 7.0 |
| Dhizuku | 2.13.1 | 23 | Android 6.0 |
| 遥测组件清理 | 1.7 | 28 | Android 9 |

## 使用方法

按顺序点，vivo 之外换对应系统入口。

1. **安装组件**：点「安装全部」，允许安装未知应用，三行都变「已安装」。点「检查更新」后，上游比内置包新时该行显示可升级，点它就下载安装。
2. **Shizuku 设置**：点「配对 Shizuku」（没有开发者选项时先带你去「关于手机 → 软件版本号」连点 7 次），开「无线调试」，点「启动 Shizuku」，在 Shizuku 里点「通过无线调试启动」；6 位码在通知栏，输完点「配对」，本页 Shizuku 那行变「已运行」。
3. **Dhizuku 设置**：这区列出挡路项，按「3.1 删除账户」「3.2 重置原子隐私系统」「3.3 卸载豆包」逐个手动清掉；再点「3.4 用 Shizuku 激活 Dhizuku」，自检通过后打开 Dhizuku，在那边点「激活（通过 Shizuku）」，本页那行变「已激活运行中」。
4. **清理遥测**：点「打开遥测组件清理」，其「设置」里开「增强版」，再按它界面清。
5. **完成**：撤销激活点「取消激活」，按提示手动确认。

## 实现要点

- **组件安装**：三份上游 APK 在 `app/assets/`，走 `PackageInstaller` 会话；`STATUS_PENDING_USER_ACTION` 拉起系统确认，会话被拒再转系统安装器，不静默安装。
- **组件在线更新**：清单 `components-update.json`（Pages Function）抓上游 release 页取正式包，跳过 testkey/debug 变体；包体经 `/components-dl/` 中转，边缘拉取后缓存 24 小时，中转失败回直连 GitHub。下载包核对包名、签名证书、versionCode 递增、minSdk 四项，任一不符即丢弃并回落内置包。
- **权限链路**：只用 Shizuku 的 Binder 代理（`libs/{api,provider,aidl,shared}/classes.jar`），不请求 root。shell 被 ROM 拦下的组件交给上游 TelemetryCleaner 的 `app_process` 通道。
- **设备所有者的硬前置**：`DevicePolicyManager` 要求无额外用户、无 AccountManager 账号、无现存 device owner，缺一即被拒——`pm list users` 多于机主、`dpm` 报 `already has accounts`、已有 owner 需先撤销。激活区的三项预检按阻塞项拼成黄字。
- **不可逆操作不代执行**：卸载、禁用、清理一律跳到系统界面或上游应用里由人确认。
- **双语文案**：`Text.T(zh, en)` 承载界面文案，`Text.MODE` 取 AUTO/ZH/EN（prefs 键 `lang`），切换走 `recreate()` 并恢复滚动位置；API 33+ 经 `LocaleManager.setApplicationLocales` 同步系统，桌面图标名随之变化。
- **日志与诊断**：`LogFile` 写 `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log`（超 512 KB 转存 `.1`）；`CrashGuard` 记上次异常退出并在首屏挂提示条；`Diagnostics` 汇总机型、组件状态、账号与用户、日志尾部 60 行并复制到剪贴板。

## 目录

| 路径 | 内容 |
|---|---|
| `app/AndroidManifest.xml` | 版本、权限、一个 receiver 与两个 provider |
| `app/src/com/toolbox/dhizuku/` | `MainActivity`、`Installer`、`InstallReceiver`、`ApkProvider`、`ComponentCheck`、`UpdateManager`、`ShellRunner`、`LogFile`、`LogActivity`、`Diagnostics`、`CrashGuard`、`Text` |
| `app/res/` | 图标、`values` / `values-en` |
| `app/assets/` | 三个上游组件 APK，`aapt2 -A` 打进包 |
| `libs/{api,provider,aidl,shared}/classes.jar` | Shizuku AIDL 依赖 |
| `build.sh` | 无 Gradle 构建：`aapt2` → `javac` → `d8` → `zipalign` → `apksigner` |
| `version.txt` | versionCode 下限基线，发版时由 CI 自增 |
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
| 签名证书 SHA-256 | `178ea3117d32f3bb003a8ffc63f9e3ec8a2c10fec250c508de613a7aeb4879cc` |
| versionName | `4.0`，与分支名一致 |
| versionCode | 每次推送由 CI 自增（上次发布值 +1），`version.txt` 只作下限基线；`scripts/check-version.sh` 校验格式、递增与包内一致 |
| Release 资产名 | `DhizukuToolbox-v4.0.apk`，固定名同名覆盖 |
| 更新清单 | `https://dhizuku-toolbox.pages.dev/latest.json`，由 Pages Function 实时读 Release 生成 |

## 排错

| 现象 | 处理 |
|---|---|
| 激活按钮报额外用户 / 系统账号 | 按「删除账户」「重置原子隐私系统」「卸载豆包」清掉阻塞项后重试，`pm list users` 与 `dumpsys account` 可在页内 Shell 区自查 |
| Shizuku 未运行或未授权 | 先「启动 Shizuku」完成无线调试配对，再在激活区允许授权 |
| 应用内更新下载后校验失败 | 换线路重试；`?v=<versionCode>` 用来绕开 CDN 缓存 |
| 组件在线更新下载不动 | 中转不通会自动转直连 GitHub；仍失败就装内置包，等本应用跟版 |
| 崩溃后无法复现 | 首屏红条进日志页看堆栈，或点「生成诊断信息」把快照贴出来 |

## 第三方组件

三个组件为上游原版未修改，版权归各自作者，许可证与完整声明见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

| 组件 | 内置版本 | 上游 |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

## 系统更新之后

免 root 卸载只删当前用户空间的安装记录，系统分区里的原始 APK 不动。OTA 更新了这些系统应用后，旧记录随之作废，组件会被重新装回；OTA 同时会让 Shizuku 停止。

更新完先重做「使用方法」第 2 步把 Shizuku 拉起来，再在遥测组件清理里复查重清一遍。这是系统行为，不是清理失败。

---

MIT © arthur1573　·　版本历史 [docs/CHANGELOG.md](docs/CHANGELOG.md)
