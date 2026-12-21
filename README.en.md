# Dhizuku Toolbox

One installer that sets up four tools. No root, no computer.

| Component | What it does |
|---|---|
| Shizuku | Lets ordinary apps run with system permissions |
| Dhizuku | Lends the device-owner permission to apps |
| X Labs (幻实验室) | Runs shell commands |
| Telemetry Cleaner | Removes vivo's preinstalled telemetry components |

**vivo only (OriginOS / Funtouch OS).** The cleanup steps are built around vivo's account model and Atomic Privacy System; the buttons do nothing useful on other brands.

<p align="center">
  <img src="docs/images/ui-1.png" width="248">
  <img src="docs/images/ui-2.png" width="248">
  <img src="docs/images/ui-3.png" width="248">
</p>

<p align="center"><sub>Install / activation &amp; cleanup / telemetry &amp; deactivation</sub></p>

## Download

On your phone, open **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** and tap download. The first install needs "install unknown apps" approval in the system dialog.

New versions install over the old one — no uninstall needed (same package name and signature). The three mirrors serve the same file:

| Mirror | URL |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v4.0.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-4.0.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v4.0/DhizukuToolbox-v4.0.apk |

The app can also check for updates by itself.

## Requirements

The toolbox needs **Android 9.0 or newer**; Android 8.x will not install.

Each bundled component has its own minimum, and X Labs is the highest:

| Component | Minimum |
|---|---|
| Toolbox, Telemetry Cleaner 1.7 | Android 9.0 |
| Shizuku 13.6.0 | Android 7.0 (wireless-debug pairing needs Android 11+; older systems need `adb` from a computer) |
| Dhizuku 2.13.1 | Android 6.0 |
| X Labs 5.0 | **Android 10.0** |

On Android 9 the X Labs row fails with a too-old-SDK error; the other three still work.

Check your version: Settings → About phone → Android version.

## How to use

Follow the order; do not skip the first four steps.

1. **Install components.** Tap "一键安装全部" and wait until all four rows read installed. A row showing "可升级到 x.x" installs the newer build when tapped.
2. **Enable Developer options and wireless debugging.** Tap "开启开发者选项（含步骤）", tap "Software version" seven times as shown, then turn on "Wireless debugging". Shizuku cannot start without it.
3. **Pair and start Shizuku.** Tap "一键配对并启动 Shizuku". The six-digit code appears in a system notification, not in the app. Give Shizuku notification permission, turn off silent notifications, allow banners, and let iManager keep it alive in the background. Do not close the system dialog: pull down the notification shade, type the code there, then return to the dialog and confirm.
4. **Remove blockers.** Tap "清理阻塞项" and do (1) delete accounts → (2) reset Atomic Privacy System → (3) uninstall Doubao. Any remaining account, or any user besides the owner, makes the next step fail.
5. **Activate.** Tap "一键激活 Dhizuku" and let the log finish. Success shows a green "已激活运行中（设备所有者）".
6. **Telemetry cleaning.** Open Telemetry Cleaner and enable "增强版" in its settings, otherwise it only gets Shizuku-level permissions.

To undo, use "取消 Dhizuku 激活" at the bottom of the page.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| No input field in the pairing dialog, or it disappears | vivo folds or silences Shizuku's notification | Enable notifications, turn off silent mode, allow banners; whitelist it in iManager; type the code from the notification shade |
| Activation fails with `already has accounts` | Accounts were not fully removed | Delete accounts; for accounts created by an app itself, clear that app's data or uninstall it |
| Activation says another user exists | The Atomic Privacy System is an extra user | Reset the Atomic Privacy System and confirm only the owner remains |
| Revoke fails with `Attempt to remove non-test admin` | Retail builds forbid removing an admin externally | Revoke inside the Dhizuku app; the toolbox opens its settings page |
| Install returns code 4, or a component stays "pending" | System limit, or stale package state | Tap "刷新安装状态", then "重启本应用（刷新包信息）" |
| vivo account or push breaks after telemetry cleanup | Device-registration components were touched | Tap "恢复已清理的组件" to restore them from the scan record |

Use "复制日志" in the app when reporting a problem; the log carries package state, accounts, users and dpm results.

## Cautions

- Device-owner permission is close to system-level. Activate only on your own phone.
- Telemetry cleanup touches components such as `com.vivo.devicereg` and may affect vivo account device verification.
- Cleanup deletes accounts and uninstalls Doubao; that data is not recoverable.

## Bundled components

All four are packed into the APK, unmodified. Copyright belongs to their authors; see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

| Component | Version | Source |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| X Labs | 5.0 | [Official download](https://down.itostar.com.cn/itos%E5%BC%80%E5%8F%91%E7%9A%84app/%E5%B9%BB%C2%B7%E5%AE%9E%E9%AA%8C%E5%AE%A4) by ItosEO, no public repo |
| Telemetry Cleaner | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　[简体中文](README.md)　·　Changelog: [docs/CHANGELOG.md](docs/CHANGELOG.md)
