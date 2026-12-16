# Dhizuku 工具箱

一个安装器 APK：把 **X Labs 幻实验室 / Dhizuku / Shizuku / 遥测组件清理** 四个组件打包在一起，并提供一键安装、一键下发设备所有者、阻塞项清理、撤销激活。

> **仅适配 vivo（OriginOS / Funtouch OS）**。清理步骤按 vivo 的原子隐私系统、vivo 账号结构设计，其它品牌请换成自己的多用户/账号入口，命令本身通用。

面向 Android 8.0+，无需 Root。

## 下载

**[DhizukuToolbox-v3.2.apk](https://github.com/arthur1573/dhizuku-toolbox/releases/download/v3.2/DhizukuToolbox-v3.2.apk)**（11 MB）　·　[全部版本](https://github.com/arthur1573/dhizuku-toolbox/releases)　·　[更新日志](docs/CHANGELOG.md)

直链，可粘进手机浏览器或下载器：

```
https://github.com/arthur1573/dhizuku-toolbox/releases/download/v3.2/DhizukuToolbox-v3.2.apk
```

SHA-256：`86bee352e41b464d56cd2b551f078913facec0d7af61d4b2bd960990fecac501`

装机前请允许「安装未知应用」；同签名升级，可直接覆盖旧版。

## 四个组件

四个组件都已打包在 APK 内，正常使用**不需要单独下载**。下表只是给想单独安装、或想核对版本的人用。

| 组件 | 包名 | 版本 | 官方下载 | 本仓库内置副本 |
|---|---|---|---|---|
| Shizuku | `moe.shizuku.privileged.api` | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) | [Shizuku-v13.6.0.apk](app/assets/Shizuku-v13.6.0.apk) |
| Dhizuku | `com.rosan.dhizuku` | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) | [Dhizuku_v2.13.1.apk](app/assets/Dhizuku_v2.13.1.apk) |
| X Labs 幻实验室 | `com.itos.shellbox` | 5.0 | 无公开仓库，酷安发布 | [幻实验室_5.0.apk](app/assets/%E5%B9%BB%E5%AE%9E%E9%AA%8C%E5%AE%A4_5.0.apk) |
| 遥测组件清理 | `com.eynnzerr.telemetrycleaner` | 1.6 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) | [TelemetryCleaner-v1.6.apk](app/assets/TelemetryCleaner-v1.6.apk) |

直链形式（可粘到剪贴板/下载器）：

```
https://github.com/arthur1573/dhizuku-toolbox/raw/main/app/assets/Shizuku-v13.6.0.apk
https://github.com/arthur1573/dhizuku-toolbox/raw/main/app/assets/Dhizuku_v2.13.1.apk
https://github.com/arthur1573/dhizuku-toolbox/raw/main/app/assets/%E5%B9%BB%E5%AE%9E%E9%AA%8C%E5%AE%A4_5.0.apk
https://github.com/arthur1573/dhizuku-toolbox/raw/main/app/assets/TelemetryCleaner-v1.6.apk
```

> X Labs 幻实验室没有公开仓库，官方渠道是酷安发布页；仓库里的副本是从安装包原样保存，未做修改。

## 使用流程（从上往下做，别跳步）

1. 四个组件逐个装好，四行都显示「已安装」。
2. 「一键配对并启动 Shizuku」：开无线调试 → 在 Shizuku 里点「通过无线调试启动」。
   - 配对输入框其实是一条通知，常被 vivo 折叠：先给 Shizuku 开通知权限、关「静默通知」、开横幅，i管家放行自启动与后台高耗电。
   - 六位码出现后不要关系统弹窗，下拉通知栏展开 Shizuku 通知输入配对码，再回弹窗点「配对」。
   - 回到本页状态行变绿，并在弹窗里允许授权。
3. 「清理阻塞项」按顺序：① 删除账户 → ② 重置原子隐私系统 → ③ 卸载豆包。每步都带手动指引。
4. 点「一键激活 Dhizuku」，等日志跑完。
5. 看激活区第一行：变绿显示「已激活运行中（设备所有者）」即成功。
6. 打开「遥测组件清理」，进它的设置把「增强版」打开——不打开只走 Shizuku 普通权限，增强功能不生效。
7. 之后可把豆包装回来；页尾「取消 Dhizuku 激活」只在需要回退时用。

## 为什么做不到真正的"一键"

- **配对码无法代填。** Shizuku 非 Root 启动走 ADB 无线调试，配对是 SPAKE2 握手，6 位码由系统生成、只在系统弹窗显示，读取需要 `MANAGE_DEBUGGING` 系统权限。官方无 starter 库（Maven 上 `dev.rikka.shizuku` 只有 `api` / `provider` / `aidl` / `shared`）。
- **账号与多用户无法绕过。** `dpm set-device-owner` 要求设备上没有任何账号、除机主外没有其他用户。vivo 原子隐私系统本质是额外用户，vivo 账号是系统账号，只能走厂商 UI 清除。

工具把配对前后的动作串成一条链，只剩「输 6 位码」和两次系统菜单点击需要人工。

## 实现要点

- **安装会话**：收到 `STATUS_PENDING_USER_ACTION` 时必须自己 `startActivity(EXTRA_INTENT)`，否则系统不会弹安装界面；25 秒兜底切 `content://` + `ACTION_VIEW` 通道。
- **Shizuku API 依赖**：`dev.rikka.shizuku:api` 只是壳，AIDL 接口体在 `:aidl` 与 `:shared` 两个坐标里，手搓构建链时三者都要进 d8，否则运行时 `NoClassDefFoundError`。
- **包名**：Shizuku 是 `moe.shizuku.privileged.api`，`moe.shizuku.manager` 是它的权限前缀，写错会同时导致「查不到包」和安装会话返回结果码 4。
- **撤销设备所有者**：`dpm remove-active-admin` 在厂商正式版常返回 `Attempt to remove non-test admin`，只能由所有者应用自己调 `clearDeviceOwnerApp()`，因此失败时拉起 Dhizuku 界面。

从源码构建见 [docs/BUILD.md](docs/BUILD.md)：无 Gradle，`bash build.sh` 一条命令出包。

## 版本

见 [docs/CHANGELOG.md](docs/CHANGELOG.md)，当前 **v3.2（versionCode 23）**。

## 风险说明

- 设备所有者权限接近系统级，激活后 Dhizuku 可调用的接口很多，自行评估。
- 遥测清理会动 `com.vivo.devicereg` 等设备注册组件，可能影响 vivo 账号的设备校验。
- 卸载豆包会清除其账号与本地数据，激活完成后需重新安装使用。
- 激活成功后需在「遥测组件清理」的设置里手动打开「增强版」，否则只走 Shizuku 普通权限。
- 四个组件均为原版，未做修改。

## 命名

第二个组件的 APK label 为 `X Labs`，本文档与界面统一写作 **X Labs 幻实验室**。