# Dhizuku 工具箱

一个安装器，装好四个工具就能用，不需要 Root，也不需要电脑。

| 组件 | 作用 |
|---|---|
| Shizuku | 让普通应用借用系统权限运行 |
| Dhizuku | 把「设备所有者」权限借给应用 |
| X Labs 幻实验室 | 执行 shell 命令 |
| 遥测组件清理 | 清掉 vivo 预装的遥测组件 |

**只支持 vivo（OriginOS / Funtouch OS）。** 清理步骤按 vivo 的账户结构和原子隐私系统设计，其他品牌点这些按钮不会有对应效果。

<p align="center">
  <img src="docs/images/ui-1.png" width="248">
  <img src="docs/images/ui-2.png" width="248">
  <img src="docs/images/ui-3.png" width="248">
</p>

<p align="center"><sub>界面：安装 / 激活与清障 / 遥测清理与停用</sub></p>

## 下载

手机打开 **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)**，点下载直接安装。首次安装要在系统弹窗里允许「安装未知应用」。

新版本覆盖旧版即可，不用先卸载（包名与签名一致）。若某条线路打不开，另两条是同一个文件：

| 线路 | 地址 |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v4.0.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-4.0.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v4.0/DhizukuToolbox-v4.0.apk |

应用内也有「检查更新」，以后不用回来找网页。

## 手机要求

工具箱自身需要 **Android 9.0 及以上**，Android 8.x 装不上。

四个组件要求不同，最高的一项是幻实验室：

| 组件 | 最低系统 |
|---|---|
| 工具箱、遥测组件清理 1.7 | Android 9.0 |
| Shizuku 13.6.0 | Android 7.0（无线调试配对需 Android 11+，更低的系统要用电脑 `adb` 激活） |
| Dhizuku 2.13.1 | Android 6.0 |
| X Labs 幻实验室 5.0 | **Android 10.0** |

Android 9 的机器上，幻实验室那一行会装失败并提示版本过低，其余三项不受影响，工具箱主要功能仍可用。

查系统版本：设置 → 关于手机 → Android 版本。

## 怎么用

按顺序做，前四步不要跳。

1. **装组件**：点「一键安装全部」，等四行都显示「已安装」。显示「可升级到 x.x」的行，点一下会覆盖安装成新版。
2. **开开发者选项与无线调试**：点「开启开发者选项（含步骤）」，按弹窗里的路径连点「软件版本号」七次，再进入开发者选项打开「无线调试」。没有这一步，Shizuku 起不来。
3. **配对并启动 Shizuku**：点「一键配对并启动 Shizuku」。
   - 六位配对码在系统通知里，不在应用里。
   - 先给 Shizuku 开通知权限、关掉静默通知、允许横幅；i管家放行自启动与后台高耗电。
   - 码出现后不要关掉系统弹窗，下拉通知栏展开 Shizuku 通知输入六位码，再回弹窗点「配对」。
4. **清障**：点「清理阻塞项」，按 ①删除账户 → ②重置原子隐私系统 → ③卸载豆包 的顺序做，每步都有图文指引。设备上还有账号、或除机主外还有用户时，下一步一定失败。
5. **激活**：点「一键激活 Dhizuku」，等日志跑完。第一行变绿「已激活运行中（设备所有者）」即成功。
6. **遥测清理**：打开「遥测组件清理」，在其设置里启用「增强版」，否则只走 Shizuku 的普通权限。

需要还原时，用页面底部的「取消 Dhizuku 激活」。

## 常见问题

| 现象 | 原因 | 处理 |
|---|---|---|
| 配对弹窗里没有输入框，或一闪就没 | vivo 把 Shizuku 的配对通知折叠或静默了 | 给 Shizuku 开通知权限、关静默、开横幅；i管家放行自启动与后台高耗电；不要关系统弹窗，去通知栏展开通知输入 |
| 激活报 `already has accounts` | 账号没删干净 | 走「①删除账户」；应用自己挂的账号删账户也不够，要清该应用数据或卸载 |
| 激活报「除机主外还有其他用户」 | 原子隐私系统本身就是一个额外用户 | 走「②重置原子隐私系统」，重置后确认用户列表只剩机主 |
| 取消激活报 `Attempt to remove non-test admin` | 厂商正式版禁止外部移除管理员 | 只能在 Dhizuku 应用内取消，工具箱会自动打开它的设置页 |
| 安装返回结果码 4，或装完仍显示「待安装」 | 系统限制，或包状态没刷新 | 点「刷新安装状态」，仍不对就点「重启本应用（刷新包信息）」 |
| 清理遥测后 vivo 账号或推送异常 | 动到了设备注册类组件 | 点「恢复已清理的组件」，按扫描记录逐个还原 |

反馈问题时点应用内的「复制日志」，日志里带包状态、账号、用户与 dpm 结果。

## 注意

- 设备所有者权限接近系统级，激活后 Dhizuku 能调用的接口很多，请只在自己手机上使用。
- 遥测清理会动 `com.vivo.devicereg` 等组件，可能影响 vivo 账号的设备校验。
- 清理过程会删除账号、卸载豆包，相关数据不会保留。

## 组件来源

四个组件已打包在 APK 内，正常使用无需单独下载。均为上游原版未修改，版权归各自作者，许可证见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

| 组件 | 版本 | 来源 |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| X Labs 幻实验室 | 5.0 | [官方下载页](https://down.itostar.com.cn/itos%E5%BC%80%E5%8F%91%E7%9A%84app/%E5%B9%BB%C2%B7%E5%AE%9E%E9%AA%8C%E5%AE%A4)（作者 ItosEO，无公开仓库） |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　[English](README.en.md)　·　版本历史 [docs/CHANGELOG.md](docs/CHANGELOG.md)
