# Dhizuku 工具箱

给 vivo / OriginOS 手机用的 Dhizuku 部署工具。APK 里打包了 Shizuku、Dhizuku、X Labs 幻实验室、遥测组件清理四个应用，用来把它们装上、把 Dhizuku 设为设备所有者，并停用系统遥测组件。全程不需要 Root，也不需要电脑。

仅支持 vivo（OriginOS / Funtouch OS）。其它品牌要用的话，需要自己换成本机的对应入口。

## 系统要求

| 组件 | 最低系统 |
|---|---|
| 工具箱本体、遥测组件清理 1.7 | **Android 9.0**（API 28） |
| Shizuku 13.6.0 | Android 7.0（无线调试配对需 Android 11+，更低系统要用电脑 `adb` 激活） |
| Dhizuku 2.13.1 | Android 6.0 |
| X Labs 幻实验室 5.0 | **Android 10.0**（API 29） |

Android 8.x 装不上。Android 9 上幻实验室那一行会因版本过低失败，其余三项正常。查版本：设置 → 关于手机 → Android 版本。

## 下载

手机打开 **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)**，下载安装，首次需要允许「安装未知应用」。新版本直接覆盖，不用卸载。

| 线路 | 地址 |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v4.0.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-4.0.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v4.0/DhizukuToolbox-v4.0.apk |

## 怎么用

界面从上到下是四块：① 安装组件、② 激活、③ 清理遥测、回退。顶部一行「下一步」会指出当前该按哪个按钮，跟着走即可。

### ① 安装组件

**安装全部**：按顺序装 Shizuku、Dhizuku、X Labs 幻实验室、遥测组件清理。首次需要允许本应用安装未知应用。每行右侧显示状态：

| 状态 | 含义 |
|---|---|
| 待安装 | 还没有装 |
| 已安装 x.x | 已装，版本与内置的相同 |
| 已安装 x.x · 可升级到 y.y | 内置的更新，点这一行覆盖安装 |
| 本机不支持（需 Android 10） | 系统版本低于该应用要求，这一项装不上，其它项不受影响 |

装完状态没变时，退出回到本页会自动重新读一遍；仍不对就点那一行再装一次。

**检查更新**：这一行显示当前版本 v4.0，点「检查更新」比对线上版本，有新版直接覆盖安装，数据不丢。

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-1.png?v=38" width="300"></p>

### ② 激活

按顺序三件事，界面也是这个顺序：

1. **无线调试设置（启动 Shizuku 用）**：打开无线调试开关，手机要连 Wi-Fi。Shizuku 靠它启动，不用电脑。开发者选项还没开时，点这个按钮会先弹出开启步骤（「关于手机 → 软件版本号」连点 7 次）。
2. **配对并启动 Shizuku**：拉起 Shizuku 的配对，下方显示等待秒数与结果。配对码输入框是一条**系统通知**，不在应用里：下拉通知栏，展开 Shizuku 那条通知，在里面输入六位配对码，回系统弹窗点「配对」，再回本页。通知被折叠或静默时，先给 Shizuku 开通知权限。约两分钟没结果可以再点一次。
3. **清理阻塞项（按顺序做）**：① 删除账户 → ② 重置原子隐私系统 → ③ 卸载豆包。三项任一项没清，系统都会拒绝设置设备所有者。扫到多余用户或账号时，会另外露出「删除非机主用户」「卸载账号所属应用」两个按钮。

最后点 **激活 Dhizuku**。它会先预检 Shizuku 状态、多用户、账号，再执行 `dpm set-device-owner`：

- 成功：Shizuku / Dhizuku 两行变绿，显示「已激活运行中（设备所有者）」，顶部提示改为「已就绪」。
- 失败：状态变红并写出原因——还有账号、还有机主之外的用户、已有设备所有者、找不到 Dhizuku 的管理组件、厂商拒绝执行、命令没有返回输出等，同时重新扫描把对应的清理按钮露出来。原始输出留在日志里。

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-2.png?v=38" width="300"></p>

### ③ 清理遥测

只处理本机真实存在的上报组件（设备注册、行为分析、自动注册短信等），不存在的跳过。

- **打开遥测组件清理**：进它自己的设置启动「增强版」，否则只走 Shizuku 普通权限。
- **扫描并清理**：先列出清单，确认后停用。
- **恢复已清理的组件**：按扫描记录还原。
- **额外包名**：清单里没有的组件，填包名后「加入清单并扫描」。

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-3.png?v=38" width="300"></p>

### 回退

**取消 Dhizuku 激活（停止运行）**：撤销设备所有者身份，不卸载应用。不取消就一直保持这个身份。

<p align="center">
  <img src="https://dhizuku-toolbox.pages.dev/guide.gif?v=34" width="300" alt="三步操作示意（15 秒，静音循环）">
</p>
<p align="center"><sub><a href="https://dhizuku-toolbox.pages.dev/guide.gif">动图不显示？直接打开 GIF</a></sub></p>

### 日志

底部日志区记录每一步操作和设备原始输出，同时写入 `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log`（超过 512 KB 自动转存一份 `.1`）。反馈问题点「复制日志（反馈问题用）」。

## 常见问题

| 现象 | 处理 |
|---|---|
| 配对弹窗没有输入框或一闪就没 | vivo 折叠了通知：开通知权限、关静默、开横幅，i管家放行后台；去通知栏输入配对码，不要关系统弹窗 |
| 激活报 `already has accounts` | 账号没删净，走「①删除账户」；应用自己挂的账号要清该应用数据或卸载 |
| 激活报「除机主外还有其他用户」 | 原子隐私系统是额外用户，走「②重置原子隐私系统」，确认只剩机主 |
| 取消激活报 `Attempt to remove non-test admin` | 厂商禁止外部移除，只能在 Dhizuku 应用内取消 |
| 某一行显示「本机不支持（需 Android 10）」 | 系统版本低于该应用要求，这一项装不上，其余三项照常 |
| 安装返回结果码 4 或一直「待安装」 | 退出本应用再进来会重新读状态；仍不对就点那一行重装一次 |
| 某一行显示「可升级到 x.x」 | 内置的是更新版本，点这一行覆盖安装，配置保留 |
| 应用内检查更新一直提示已是最新，网页上版本更高 | 装的是旧版本，按网页重装一次即可，数据不丢 |
| 清理遥测后账号或推送异常 | 点「恢复已清理的组件」，按扫描记录还原 |

反馈问题点应用内「复制日志（反馈问题用）」，日志文件也留在 `logs/toolbox.log`。

## 注意

- 设备所有者接近系统级权限，只在自己手机上用。
- 遥测清理会动 `com.vivo.devicereg` 等组件，可能影响 vivo 账号设备校验。
- 清障会删账号、卸载豆包，数据不保留。

## 组件来源

四个组件打包在 APK 内，均为上游原版未修改，版权归各自作者，许可证见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

| 组件 | 版本 | 来源 |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| X Labs 幻实验室 | 5.0 | [官方下载页](https://down.itostar.com.cn/itos%E5%BC%80%E5%8F%91%E7%9A%84app/%E5%B9%BB%C2%B7%E5%AE%9E%E9%AA%8C%E5%AE%A4)（作者 ItosEO） |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　[English](README.en.md)　·　版本历史 [docs/CHANGELOG.md](docs/CHANGELOG.md)
