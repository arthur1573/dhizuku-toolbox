# Dhizuku Toolbox

A Dhizuku deployment tool for vivo / OriginOS phones. Shizuku, Dhizuku, X Labs (幻实验室) and Telemetry Cleaner are bundled in the APK; the app installs them, makes Dhizuku the device owner, and disables system telemetry components. No root, no computer required.

**vivo only (OriginOS / Funtouch OS).** On other brands you have to map each step to that device's equivalent screens.

## Requirements

| Component | Minimum |
|---|---|
| Toolbox, Telemetry Cleaner 1.7 | **Android 9.0** (API 28) |
| Shizuku 13.6.0 | Android 7.0 (wireless-debug pairing needs Android 11+; older systems need `adb`) |
| Dhizuku 2.13.1 | Android 6.0 |
| X Labs 5.0 | **Android 10.0** (API 29) |

Android 8.x will not install. On Android 9 the X Labs row fails on its own; the other three still work. Check yours: Settings → About phone → Android version.

## Download

Open **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** on your phone and install; allow "install unknown apps" the first time. New builds install over the old one.

| Mirror | URL |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v4.0.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-4.0.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v4.0/DhizukuToolbox-v4.0.apk |

## How to use

Four blocks, top to bottom: ① Install components, ② Activate, ③ Clean telemetry, Revert. A "next step" line at the top names the button to tap next.

### ① Install components

**安装全部** installs Shizuku, Dhizuku, X Labs (幻实验室) and Telemetry Cleaner in order; the first run needs permission to install unknown apps. Each row shows whether it is installed and at which version: a newer bundled build reads "可升级到 x.x" and installs over when tapped; an OS version that is too low reads "本机不支持".

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-1.png?v=20261222" width="300"></p>

### ② Activate

Three things, in this order in the UI:

1. **无线调试设置（启动 Shizuku 用）** — flip Wireless debugging on; the phone must be on Wi-Fi. Shizuku starts through it, no computer needed. If Developer options are off, this button first opens the steps to enable them (tap the build number seven times under About phone).
2. **配对并启动 Shizuku** — opens Shizuku's pairing and shows the wait time and result. The pairing-code field is a **system notification**, not inside this app: pull down the shade, expand the Shizuku notification, enter the six-digit code there, tap "配对" in the system dialog, then come back. Allow notifications for Shizuku if the notification is hidden. Retry after about two minutes without a result.
3. **清理阻塞项（按顺序做）** — ① delete accounts → ② reset Atomic Privacy System → ③ uninstall Doubao. Any one left uncleared makes the system refuse device-owner. When extra users or accounts are detected, "删除非机主用户" and "卸载账号所属应用" appear as well.

Then tap **④ 用 Shizuku 激活 Dhizuku**. It pre-checks Shizuku, users and accounts, runs `dpm set-device-owner com.rosan.dhizuku/.server.DhizukuDAReceiver`, then re-checks with the system API whether Dhizuku really became the owner:

- Success: the Dhizuku row turns green, reading "已激活运行中（设备所有者）".
- Failure: the row turns red and names the cause — accounts remain, extra user exists, a device owner already exists, Dhizuku's admin component is missing, the vendor refused, and the matching cleanup buttons appear.

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-2.png?v=20261222" width="300"></p>

### ③ Clean telemetry

Only components that actually exist here are touched (device registration, analytics, auto-registration SMS and similar); missing ones are skipped.

Just one row: **打开遥测组件清理（设置里启动增强版）**. All cleanup happens inside it; enable "增强版" in its own settings, otherwise it only gets plain Shizuku permissions and cannot touch system-protected components.

<p align="center"><img src="https://dhizuku-toolbox.pages.dev/ui-3.png?v=20261222" width="300"></p>

### Revert

**打开 Dhizuku** — revoking device-owner status is done inside Dhizuku: top-right menu → Deactivate. Nothing is uninstalled, this app does not run the command for you, and it stays the owner until you do.

<p align="center">
  <img src="https://dhizuku-toolbox.pages.dev/guide.gif?v=34" width="300" alt="Walkthrough (15 s, silent loop; Chinese UI)">
</p>
<p align="center"><sub><a href="https://dhizuku-toolbox.pages.dev/guide.gif">GIF not loading? Open it directly</a></sub></p>

### Log

The log pane records each step plus raw device output, and mirrors it to `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log` (rotated to `.1` past 512 KB). Tap "复制日志（反馈问题用）" when reporting a problem.

## Troubleshooting

| Symptom | Fix |
|---|---|
| No input field in the pairing dialog | vivo folds the notification: allow notifications, disable silent mode, allow banners, whitelist in iManager; type the code from the shade |
| `already has accounts` | Accounts remain: run "①删除账户"; app-created accounts need data clearing or uninstall |
| Another user exists | Atomic Privacy System counts as a user: run "②重置原子隐私系统" and confirm only the owner remains |
| `Attempt to remove non-test admin` | Retail builds block external removal: revoke inside the Dhizuku app |
| A row says "本机不支持（需 Android 10）" | The OS is below that app's requirement; the other three rows are unaffected |
| Install returns code 4 or stays pending | Leaving and re-entering the app re-reads state; if still wrong, tap the row to install again |
| A row says "可升级到 x.x" | A newer build is bundled; tap the row to install over, settings kept |
| In-app update says you are current while the page shows a newer build | Your copy is too old to see it — reinstall once from the page; data is kept |
| vivo account or push breaks after cleanup | Re-enable the component under Settings → Apps → Show system apps, or restore it from the app store |

Use "复制日志（反馈问题用）" in the app when reporting an issue; the log also stays in `logs/toolbox.log`.

## Cautions

- Device owner is close to system-level. Use only on your own phone.
- Cleanup touches components such as `com.vivo.devicereg` and may affect vivo account verification.
- Cleanup deletes accounts and uninstalls Doubao; that data is gone.

## Bundled components

All four ship inside the APK, unmodified. Copyright belongs to their authors; see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

| Component | Version | Source |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| X Labs | 5.0 | [Official download](https://down.itostar.com.cn/itos%E5%BC%80%E5%8F%91%E7%9A%84app/%E5%B9%BB%C2%B7%E5%AE%9E%E9%AA%8C%E5%AE%A4) by ItosEO |
| Telemetry Cleaner | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　[简体中文](README.md)　·　Changelog: [docs/CHANGELOG.md](docs/CHANGELOG.md)
