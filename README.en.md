# Dhizuku Toolbox

Installs Shizuku, Dhizuku, X Labs (幻实验室) and Telemetry Cleaner, then provisions device owner in one tap. No root, no computer. **vivo only (OriginOS / Funtouch OS).**

## Requirements

| Component | Minimum |
|---|---|
| Toolbox, Telemetry Cleaner 1.7 | **Android 9.0** (API 28) |
| Shizuku 13.6.0 | Android 7.0 (wireless-debug pairing needs Android 11+; older systems need `adb`) |
| Dhizuku 2.13.1 | Android 6.0 |
| X Labs 5.0 | **Android 10.0** (API 29) |

Android 8.x will not install. On Android 9 the X Labs row fails on its own; the other three work. Check yours: Settings → About phone → Android version.

<p align="center">
  <img src="https://dhizuku-toolbox.pages.dev/ui-1.png?v=37" width="248">
  <img src="https://dhizuku-toolbox.pages.dev/ui-2.png?v=37" width="248">
  <img src="https://dhizuku-toolbox.pages.dev/ui-3.png?v=37" width="248">
</p>

<p align="center"><sub>Install / activation &amp; cleanup / telemetry &amp; deactivation</sub></p>

## Download

Open **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** on your phone and install; allow "install unknown apps" the first time. New builds install over the old one.

| Mirror | URL |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v4.0.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-4.0.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v4.0/DhizukuToolbox-v4.0.apk |

"Check for updates" in the app works too. If it keeps saying you are up to date while the page shows a higher versionCode, your copy is old — reinstall once from the page.

## How to use

1. **Install components.** Tap "一键安装全部" until all four rows are installed. A row showing "可升级到 x.x" upgrades when tapped.
2. **Enable Developer options and wireless debugging.** Tap "开启开发者选项（含步骤）", tap "Software version" seven times, then turn on "Wireless debugging". Shizuku needs this.
3. **Pair and start Shizuku.** Tap "一键配对并启动 Shizuku". The six-digit code is in a system notification, not in the app: allow Shizuku notifications, disable silent mode, allow banners, and let iManager keep it alive. Do not close the system dialog — type the code from the notification shade, then confirm.
4. **Remove blockers.** Tap "清理阻塞项" and run (1) delete accounts → (2) reset Atomic Privacy System → (3) uninstall Doubao. Any remaining account or extra user makes step 5 fail.
5. **Activate.** Tap "一键激活 Dhizuku"; success shows a green "已激活运行中（设备所有者）".
6. **Telemetry cleaning.** Open Telemetry Cleaner and enable "增强版", otherwise it only gets Shizuku-level permissions.

Undo: "取消 Dhizuku 激活" at the bottom.

<p align="center">
  <img src="https://dhizuku-toolbox.pages.dev/guide.gif?v=34" width="300" alt="Walkthrough (15 s, silent loop; Chinese UI)">
</p>
<p align="center"><sub><a href="https://dhizuku-toolbox.pages.dev/guide.gif">GIF not loading? Open it directly</a></sub></p>


## Troubleshooting

| Symptom | Fix |
|---|---|
| No input field in the pairing dialog | vivo folds the notification: allow notifications, disable silent mode, allow banners, whitelist in iManager; type the code from the shade |
| `already has accounts` | Accounts remain: run "①删除账户"; app-created accounts need data clearing or uninstall |
| Another user exists | Atomic Privacy System counts as a user: run "②重置原子隐私系统" and confirm only the owner remains |
| `Attempt to remove non-test admin` | Retail builds block external removal: revoke inside the Dhizuku app |
| Install returns code 4 or stays pending | Tap "刷新安装状态", then "重启本应用（刷新包信息）" |
| vivo account or push breaks after cleanup | Tap "恢复已清理的组件" |

Use "复制日志" in the app when reporting an issue.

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
