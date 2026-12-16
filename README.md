# Dhizuku 工具箱

把 **Shizuku / Dhizuku / X Labs 幻实验室 / 遥测组件清理** 四个组件打成一个安装器，提供一键安装、一键下发设备所有者、阻塞项清理与撤销激活。无需 Root，Android 8.0+。

> **仅适配 vivo（OriginOS / Funtouch OS）**：清障步骤按 vivo 的原子隐私系统与账号结构设计。

## 下载

**[DhizukuToolbox-v3.2.apk](https://github.com/arthur1573/dhizuku-toolbox/releases/download/v3.2/DhizukuToolbox-v3.2.apk)**（11 MB）　·　[全部版本](https://github.com/arthur1573/dhizuku-toolbox/releases)

```
https://github.com/arthur1573/dhizuku-toolbox/releases/download/v3.2/DhizukuToolbox-v3.2.apk
```

SHA-256 `86bee352e41b464d56cd2b551f078913facec0d7af61d4b2bd960990fecac501`。需允许「安装未知应用」，同签名可直接覆盖旧版。

## 使用流程

按顺序做，别跳步：

1. 四个组件逐个装好，四行都显示「已安装」。
2. 点「一键配对并启动 Shizuku」，按提示开无线调试并在 Shizuku 里启动。
   - **配对码藏在通知里**：先给 Shizuku 开通知权限、关静默、开横幅，i管家放行自启动与后台高耗电。
   - 六位码出现后不要关系统弹窗，下拉通知栏展开 Shizuku 通知输入，再回弹窗点「配对」。
3. 「清理阻塞项」按 ①删除账户 → ②重置原子隐私系统 → ③卸载豆包，每步都有手动指引。
4. 点「一键激活 Dhizuku」，等日志跑完。
5. 激活区第一行变绿「已激活运行中（设备所有者）」即成功。
6. 打开「遥测组件清理」，进设置启用「增强版」，否则只走 Shizuku 普通权限。
7. 需要回退时用页尾「取消 Dhizuku 激活」。

## 四个组件

已打包在 APK 内，正常使用无需单独下载。

| 组件 | 版本 | 官方来源 | 本仓库副本 |
|---|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) | [apk](app/assets/Shizuku-v13.6.0.apk) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) | [apk](app/assets/Dhizuku_v2.13.1.apk) |
| X Labs 幻实验室 | 5.0 | 酷安发布，无公开仓库 | [apk](app/assets/%E5%B9%BB%E5%AE%9E%E9%AA%8C%E5%AE%A4_5.0.apk) |
| 遥测组件清理 | 1.6 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) | [apk](app/assets/TelemetryCleaner-v1.6.apk) |

组件均为原版未修改。第二个包名 `com.itos.shellbox`，APK label 是 `X Labs`，本文档统一写作 X Labs 幻实验室。

## 为什么不能真一键

- **配对码代填不了。** 无线调试配对是 SPAKE2 握手，六位码由系统生成、只在系统弹窗显示，读取需要系统级权限。
- **设备所有者要求设备干净。** 存在任何账号或机主以外的用户时 `dpm set-device-owner` 直接拒绝，而这只能走厂商 UI 清除。

工具把配对前后的动作串成链，只剩「输六位码」和两次系统菜单点击要人工。

## 风险

- 设备所有者权限接近系统级，激活后 Dhizuku 可调用的接口很多。
- 遥测清理会动 `com.vivo.devicereg` 等组件，可能影响 vivo 账号的设备校验。
- 卸载豆包会清掉其账号与本地数据，事后需重新安装。

---

构建见 [docs/BUILD.md](docs/BUILD.md)　·　版本历史见 [docs/CHANGELOG.md](docs/CHANGELOG.md)　·　当前 v3.2（versionCode 23）