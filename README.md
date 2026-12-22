# Dhizuku 工具箱

装好 Shizuku、Dhizuku、X Labs 幻实验室、遥测组件清理四个工具，一键下发设备所有者，不用 Root、不用电脑。**仅支持 vivo（OriginOS / Funtouch OS）**。

## 系统要求

| 组件 | 最低系统 |
|---|---|
| 工具箱本体、遥测组件清理 1.7 | **Android 9.0**（API 28） |
| Shizuku 13.6.0 | Android 7.0（无线调试配对需 Android 11+，更低系统要用电脑 `adb` 激活） |
| Dhizuku 2.13.1 | Android 6.0 |
| X Labs 幻实验室 5.0 | **Android 10.0**（API 29） |

Android 8.x 装不上；Android 9 上幻实验室那一行会因版本过低失败，其余三项正常，主要功能可用。查版本：设置 → 关于手机 → Android 版本。

## 下载

手机打开 **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)**，点下载安装，首次需允许「安装未知应用」。新版本直接覆盖，不用卸载。

| 线路 | 地址 |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v4.0.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-4.0.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v4.0/DhizukuToolbox-v4.0.apk |

## 怎么用

四步，顺序不能错。页面顶部有一条「下一步」提示，跟着它走就行；嫌一个个点麻烦，就点「一键开始（自动三步）」，它会自动装组件、拉起配对、接着激活，卡在哪一步就停在哪一步等你。

### ① 装齐组件

点「一键安装全部」，等四行都显示「已安装」。显示「可升级到 x.x」的行点一下覆盖安装。

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-1.png?v=39" width="300"></p>

### ② 启动 Shizuku

点「一键配对并启动 Shizuku」，配对码出现在**系统通知栏**里（不在应用内），输完六位码点「配对」。没开开发者选项和无线调试的，按页面提示先打开。这一步只能手动输一次，之后不用再配。

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-2.png?v=39" width="300"></p>

### ③ 激活

Shizuku 状态变绿后点「一键激活 Dhizuku」，第一行变绿「已激活运行中（设备所有者）」即成功。

报「已有账号」或「除机主外还有用户」，说明还有阻塞项：按「清理阻塞项」顺序做 ① 删除账户 → ② 重置原子隐私系统 → ③ 卸载豆包，再点一次激活。

### ④ 清理遥测

点「扫描并一键清理」，先看清单再停用，**全程在本页完成，不用打开别的应用**。个别组件停不掉，再点「打开遥测组件清理开『增强版』」，这一步是可选的。

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-3.png?v=39" width="300"></p>

还原用页尾「取消 Dhizuku 激活」；不取消就一直保持设备所有者身份。

<p align="center">
  <img src="https://dhizuku-toolbox.pages.dev/guide.gif?v=34" width="300" alt="操作示意（15 秒，静音循环）">
</p>
<p align="center"><sub><a href="https://dhizuku-toolbox.pages.dev/guide.gif">动图不显示？直接打开 GIF</a></sub></p>

## 常见问题

| 现象 | 处理 |
|---|---|
| 配对弹窗没有输入框或一闪就没 | vivo 折叠了通知：开通知权限、关静默、开横幅，i管家放行后台；去通知栏输入配对码，不要关系统弹窗 |
| 激活报 `already has accounts` | 账号没删净，走「①删除账户」；应用自己挂的账号要清该应用数据或卸载 |
| 激活报「除机主外还有其他用户」 | 原子隐私系统是额外用户，走「②重置原子隐私系统」，确认只剩机主 |
| 取消激活报 `Attempt to remove non-test admin` | 厂商禁止外部移除，只能在 Dhizuku 应用内取消 |
| 安装返回结果码 4 或一直「待安装」 | 点「刷新安装状态」，仍不对点「重启本应用（刷新包信息）」 |
| 应用内检查更新一直提示已是最新，网页上版本更高 | 装的是旧版本，按网页重装一次即可，数据不丢 |
| 清理遥测后账号或推送异常 | 点「恢复已清理的组件」，按扫描记录还原 |

反馈问题点应用内「复制日志」。

## 注意

- 设备所有者接近系统级权限，只在自己手机上用。
- 遥测清理会动 `com.vivo.devicereg` 等组件，可能影响 vivo 账号设备校验。
- 清障会删账号、卸载豆包，数据不保留。

## 组件来源

四个组件已打包在 APK 内，均为上游原版未修改，版权归各自作者，许可证见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

| 组件 | 版本 | 来源 |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| X Labs 幻实验室 | 5.0 | [官方下载页](https://down.itostar.com.cn/itos%E5%BC%80%E5%8F%91%E7%9A%84app/%E5%B9%BB%C2%B7%E5%AE%9E%E9%AA%8C%E5%AE%A4)（作者 ItosEO） |
| 遥测组件清理 | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　[English](README.en.md)　·　版本历史 [docs/CHANGELOG.md](docs/CHANGELOG.md)
