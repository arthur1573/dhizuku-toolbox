# Dhizuku 工具箱

[English](README.en.md)　·　中文

给 vivo / OriginOS 手机用的 Dhizuku 部署工具。APK 里打包了 Shizuku、Dhizuku、遥测组件清理三个应用，装完把 Dhizuku 设为设备所有者，遥测组件交给专用应用清理。全程不需要 Root，也不需要电脑。界面中英双语，默认跟随系统语言。

## 下载

手机打开 **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)**，下载安装。首次需要允许「安装未知应用」；新版本直接覆盖，不用卸载。

文件名固定为 `DhizukuToolbox-v4.0.apk`，每次发版覆盖同名文件，收藏的直链长期有效。

| 线路 | 地址 |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/ （文件名见 [latest.json](https://dhizuku-toolbox.pages.dev/latest.json) 的 `file`，当前就一个，不随版本变） |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/ （对象名同 `file`，把 `DhizukuToolbox` 换成 `dhizuku-toolbox`） |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/latest |

需要 Android 9 以上（Shizuku 的无线调试配对要 Android 11 以上）。查版本：设置 → 关于手机 → Android 版本。

## 如何使用

<img src="https://dhizuku-toolbox.pages.dev/ui-full.png?v=1" width="360" alt="Dhizuku 工具箱界面总览">

界面从上到下五块流程，按顺序走完即可；最下方还有一块「设置」，只有界面语言一项。图里是三个组件已装好、Dhizuku 已激活的状态（截图早于设置区，那块在最底下）。

**1 安装组件**

点「安装全部」，按顺序装 Shizuku、Dhizuku、遥测组件清理。三行都显示「已安装」才算完。行右侧写装没装、什么版本；内置版本更新时显示「可升级到 x.x」，点这一行覆盖安装。

**2 Shizuku 设置**

- **配对 Shizuku**：打开无线调试开关（手机连 Wi-Fi）。开发者选项没开时，点它会先给出开启步骤——关于手机 → 软件版本号连点 7 次。
- **启动 Shizuku**：拉起 Shizuku 的配对，下方显示等待秒数与结果。配对码输入框是一条系统通知，不在本应用里：下拉通知栏展开 Shizuku 那条通知，输入六位码，回系统弹窗点「配对」，再回本页。状态行变绿即成。

**3 Dhizuku 设置**

前三步是清障，任一项没清系统都会拒绝设置设备所有者。三个按钮点开都是手动步骤说明，看完点「知道了」，按提示自己在系统里做。

- **3.1 删除账户**：设置 → 用户与账号 → 点该账号 → 底部「删除账号」。账号没删净时 `dpm` 一律报 `already has accounts`。
- **3.2 重置原子隐私系统**：它额外占一个 Android 用户，存在时无法设设备所有者。入口在原子隐私系统内部的「设置」→ 更多设置 → 底部「重置原子隐私系统」，重置会清空里面的数据。
- **3.3 卸载豆包**：豆包在 AccountManager 里挂了自带的账号，在「用户与账号」里删不掉，卸掉应用才行。
- **3.4 用 Shizuku 激活 Dhizuku**：先预检，通过后打开 Dhizuku，点它界面的「激活（通过 Shizuku）」完成。回来后看 3.4 下面那行状态：绿字「已激活运行中（设备所有者）」即成功；黄字会写明卡在哪。

**4 清理遥测**

只有一栏「打开遥测组件清理」。清理动作全在它里面做，进它的设置启动「增强版」，否则只走 Shizuku 普通权限，受系统保护的组件清不掉。

**5 完成**

激活后不操作就一直保持设备所有者身份。要撤销点「取消激活」，它会直接打开 Dhizuku，再按提示手动取消，别卸载应用。

「查看日志」进入独立页面，记录每一步和设备原始输出，同时写入 `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log`（超过 512 KB 转存一份 `.1`）。

上次运行如果是异常退出，首屏标题下方会挂一条红色提示，点它直接进日志页看堆栈。

日志页顶部的「生成诊断信息」会把机型、系统版本、三个组件的版本与状态、账号与用户列表、最后 60 行日志拼成一段文本并自动复制，反馈问题时直接粘贴，不用再逐条找。

再往下是 Shell 区：以 shell 身份执行命令（需要 Shizuku 授权），几条常用命令点一下即复制并填入输入框，结果显示在输入框下方。

最底下是「设置」：界面语言三档（跟随系统 / 中文 / English），切换后界面就地重建，滚动位置保留。Android 13 及以上还会同步给系统，桌面图标名跟着变（「Dhizuku 工具箱」/「Dhizuku Toolbox」）；Android 12 及以下桌面名只跟全局系统语言。

## 组件来源

三个组件打包在 APK 内，均为上游原版未修改，版权归各自作者，许可证见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

| 组件 | 版本 | 来源 |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　版本历史 [docs/CHANGELOG.md](docs/CHANGELOG.md)
