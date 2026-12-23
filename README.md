# Dhizuku 工具箱

给 vivo / OriginOS 手机用的 Dhizuku 部署工具。APK 里打包了 Shizuku、Dhizuku、遥测组件清理三个应用，装完把 Dhizuku 设为设备所有者，遥测组件交给专用应用清理。全程不需要 Root，也不需要电脑。

## 下载

手机打开 **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)**，下载安装。首次需要允许「安装未知应用」；新版本直接覆盖，不用卸载。

| 线路 | 地址 |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/ （文件名带 versionCode，以 [latest.json](https://dhizuku-toolbox.pages.dev/latest.json) 的 `file` 为准） |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/ （对象名同 `file`，把 `DhizukuToolbox` 换成 `dhizuku-toolbox`） |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/latest |

需要 Android 9 以上（Shizuku 的无线调试配对要 Android 11 以上）。查版本：设置 → 关于手机 → Android 版本。

## 如何使用

界面从上到下四块，按顺序走完即可。

**① 安装组件**

点「安装全部」，按顺序装 Shizuku、Dhizuku、遥测组件清理。三行都显示「已安装」才算完。行右侧会写装没装、什么版本；内置版本更新时显示「可升级到 x.x」，点这一行覆盖安装。

**② Shizuku 设置**

1. **配对 Shizuku**：打开无线调试开关（手机连 Wi-Fi）。开发者选项没开时，点它会先给出开启步骤——关于手机 → 软件版本号连点 7 次。
2. **启动 Shizuku**：拉起 Shizuku 的配对，下方显示等待秒数与结果。配对码输入框是一条系统通知，不在本应用里：下拉通知栏展开 Shizuku 那条通知，输入六位码，回系统弹窗点「配对」，再回本页。状态行变绿即成。

**③ Dhizuku 设置**

前三步是清障，任一项没清系统都会拒绝设置设备所有者：

1. **① 删除账户**：账号没删净时 `dpm` 一律报 `already has accounts`。按钮里有手动步骤。
2. **② 重置原子隐私系统**：它是额外的一个 Android 用户，存在时无法设设备所有者。
3. **③ 卸载豆包**：应用自带的账号同样会挡住激活，数据不保留。
4. **④ 用 Shizuku 激活 Dhizuku**：先预检，通过后打开 Dhizuku，点它界面的「激活（通过 Shizuku）」完成。回来后看 ④ 下面那行状态：绿字「已激活运行中（设备所有者）」即成功；黄字会写明卡在哪。

**④ 清理遥测**

只有一栏「打开遥测组件清理」。清理动作全在它里面做，进它的设置启动「增强版」，否则只走 Shizuku 普通权限，受系统保护的组件清不掉。

**⑤ 完成**

激活后不操作就一直保持设备所有者身份。要撤销点「取消激活」，弹窗里再点「去 Dhizuku」，在 Dhizuku 右上角菜单选「取消激活」，不要卸载应用。

底部日志区记录每一步和设备原始输出，也写入 `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log`（超过 512 KB 转存一份 `.1`）。反馈问题点「复制日志（反馈问题用）」。

## 组件来源

三个组件打包在 APK 内，均为上游原版未修改，版权归各自作者，许可证见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

| 组件 | 版本 | 来源 |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　版本历史 [docs/CHANGELOG.md](docs/CHANGELOG.md)
