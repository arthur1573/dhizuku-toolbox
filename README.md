# Dhizuku 工具箱

[English](README.en.md)　·　**简体中文**

把 **Shizuku / Dhizuku / X Labs 幻实验室 / 遥测组件清理** 四个组件打成一个安装器：一键安装、一键下发设备所有者、清理阻塞项、随时撤销。无需 Root，Android 9.0+（幻实验室 5.0 需 Android 10，见下表）。

> **仅适配 vivo（OriginOS / Funtouch OS）**：清障步骤按 vivo 的原子隐私系统与账号结构设计，其它品牌请换用自己的入口。

<p align="center">
  <img src="docs/images/ui-1.png" width="248">
  <img src="docs/images/ui-2.png" width="248">
  <img src="docs/images/ui-3.png" width="248">
</p>

<p align="center"><sub>界面示意（按 v3.9 布局绘制）：安装区 / 激活与清障 / 遥测清理与停用</sub></p>

## 下载

**推荐打开网页下载页：[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** —— 版本、体积、SHA-256 都在页面上，手机上点一下直接装。

三条线路指向同一个包，哪条通走哪条：

| 线路 | 地址 |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v3.9.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-3.9.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v3.9/DhizukuToolbox-v3.9.apk |

体积 11.0 MB。SHA-256 不写进本文档（每次构建都会变），以 [`v3.9` Release](https://github.com/arthur1573/dhizuku-toolbox/releases/tag/v3.9) 的说明或 `latest.json` 为准。

需允许「安装未知应用」；同签名升级，可直接覆盖旧版，不必卸载。**3.9 起最低 Android 9**，还在 8.x 的机器请留在 3.8。装好后也能在应用内点「检查更新」自行升级：它先读 `https://dhizuku-toolbox.pages.dev/latest.json`（读不到再读 R2 的同名清单），比版本、下包、校验 SHA-256，全程不依赖 GitHub。

## 系统要求

工具箱本体要求 **Android 9.0（API 28）及以上**。四个组件各自的最低系统不同，最高的一项要 Android 10：

| 项 | 最低系统 | 说明 |
|---|---|---|
| 工具箱本体 | **Android 9.0**（API 28） | 3.9 起。Android 8.x 会装不上，请留在 [3.8](https://github.com/arthur1573/dhizuku-toolbox/releases/tag/v3.8) |
| Shizuku 13.6.0 | Android 7.0（API 24） | 能装，但「无线调试」配对要 Android 11+；更低版本得用电脑 `adb` 激活 |
| Dhizuku 2.13.1 | Android 6.0（API 23） | — |
| X Labs 幻实验室 5.0 | **Android 10.0**（API 29） | Android 9 上这一项会报 `INSTALL_FAILED_OLDER_SDK`，其余组件不受影响 |
| 遥测组件清理 1.7 | **Android 9.0**（API 28） | 1.6 要求 Android 10，1.7 反而降到了 Android 9 |

查自己机器：设置 → 关于手机 → Android 版本；或 `adb shell getprop ro.build.version.sdk`（28 = 9.0，29 = 10，30 = 11）。

## 界面语言

应用内置中文与英文两套文案，右上角按钮一键切换（`EN` / `中文`），选择会记住；系统语言是英文时默认英文。四份长指引（操作流程、删除账户、原子隐私系统、开发者选项）都做了对应英文版。

## 使用流程

按顺序做，别跳步：

1. 四个组件逐个装好，四行都显示「已安装」。
2. 点「一键配对并启动 Shizuku」，按提示开无线调试并在 Shizuku 里启动。
   - **配对码藏在通知里**：先给 Shizuku 开通知权限、关静默、开横幅，i管家放行自启动与后台高耗电。
   - 六位码出现后不要关系统弹窗，下拉通知栏展开 Shizuku 通知输入，再回弹窗点「配对」。
3. 开发者选项没开时，点「开启开发者选项（含步骤）」，按弹窗里的路径连点软件版本号七次，再打开「无线调试」。没有开发者选项就没有无线调试，Shizuku 起不来。
4. 「清理阻塞项」按 ①删除账户 → ②重置原子隐私系统 → ③卸载豆包，每步都有手动指引。
5. 点「一键激活 Dhizuku」，等日志跑完。
6. 激活区第一行变绿「已激活运行中（设备所有者）」即成功。
7. 打开「遥测组件清理」，进设置启用「增强版」，否则只走 Shizuku 普通权限。
8. 需要回退时用页尾「取消 Dhizuku 激活」。

## 常见问题

| 症状 | 原因 | 处理 |
|---|---|---|
| 配对弹窗里看不到输入框，或输入框一闪就没 | vivo 把 Shizuku 的配对通知折叠或静默了 | 给 Shizuku 开通知权限、关静默通知、开横幅；i管家放行自启动与后台高耗电；不要关系统弹窗，去通知栏展开那条通知输入 |
| 激活时报 `already has accounts` | 还有账号没删干净 | 走「①删除账户」；App 自己挂的账号光删账户不行，要清数据或卸载该应用 |
| 激活时报「除机主外还有其他用户」 | 原子隐私系统本质是一个额外用户 | 走「②重置原子隐私系统」，重置后确认用户列表只剩机主 |
| 取消激活时报 `Attempt to remove non-test admin` | 厂商正式版不允许外部移除管理员 | 只能在 Dhizuku 应用内取消激活，工具箱会自动拉起它的设置页 |
| 安装会话返回结果码 4，或装完仍显示「待安装」 | 系统限制或包状态没刷新 | 点「刷新安装状态」，仍不对就点「重启本应用（刷新包信息）」 |
| 清理遥测后 vivo 账号、推送异常 | 动到了设备注册类组件 | 点「恢复已清理的组件」，会按扫描记录逐个还原 |
| 应用内「检查更新」提示检查失败 | 网络不通，或 GitHub API 被限流、被墙 | API 走不通会自动退到读 releases/latest 跳转，仍失败就去 Release 页手动下载 |

反馈问题时点页内「复制日志（反馈问题用）」，日志里包含包状态、账号、用户与 dpm 结果。

## 四个组件

已打包在 APK 内，正常使用无需单独下载；下表给想单独安装或核对版本的人。

| 组件 | 版本 | 官方来源 | 本仓库直链 |
|---|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) | [下载](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/Shizuku-v13.6.0.apk) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) | [下载](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/Dhizuku_v2.13.1.apk) |
| X Labs 幻实验室 | 5.0 | 酷安发布，无公开仓库 | [下载](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/%E5%B9%BB%E5%AE%9E%E9%AA%8C%E5%AE%A4_5.0.apk) |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) | [下载](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/TelemetryCleaner-v1.7.apk) |

工具箱首页会顺带查一下 Shizuku、Dhizuku、遥测组件清理这三个上游仓库的最新版本（`releases/latest`，6 小时最多一次），内置版本落后时在这一行直接提示「组件有新版本：1.6 → 1.7」这种。X Labs 幻实验室没有公开仓库，不参与检查。

组件均为上游原版未修改，版权归各自作者。第二个包名 `com.itos.shellbox`，APK label 是 `X Labs`，本文档统一写作 X Labs 幻实验室。许可证见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

## 为什么不能真一键

- **配对码代填不了。** 无线调试配对是 SPAKE2 握手，六位码由系统生成、只在系统弹窗显示，读取需要系统级权限。
- **设备所有者要求设备干净。** 存在任何账号或机主以外的用户时 `dpm set-device-owner` 直接拒绝，而这只能走厂商 UI 清除。

工具把配对前后的动作串成链，只剩「输六位码」和两次系统菜单点击要人工。

## 风险

- 设备所有者权限接近系统级，激活后 Dhizuku 可调用的接口很多。
- 遥测清理会动 `com.vivo.devicereg` 等组件，可能影响 vivo 账号的设备校验。
- 卸载豆包会清掉其账号与本地数据，事后需重新安装。

---

MIT © arthur1573　·　构建见 [docs/BUILD.md](docs/BUILD.md)　·　版本历史见 [docs/CHANGELOG.md](docs/CHANGELOG.md)　·　当前 v3.6（versionCode 27）
