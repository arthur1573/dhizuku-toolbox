# Dhizuku Toolbox

[中文](README.md)　·　English

A Dhizuku deployment tool for vivo / OriginOS phones. The APK bundles three apps — Shizuku, Dhizuku and Telemetry Cleaner. Install them, make Dhizuku the device owner, and let the dedicated app clean up the telemetry components. No root, no computer. The UI is bilingual; it follows the system language by default.

## Download

Open **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** on your phone and install. The first time you will need to allow installing unknown apps; later versions install straight over the old one, no uninstall needed.

The file name is fixed as `DhizukuToolbox-v4.0.apk` and is overwritten in place on every release, so a direct link you save keeps working.

| Route | Address |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/ (file name in [latest.json](https://dhizuku-toolbox.pages.dev/latest.json) under `file` — there is only one, and it does not change with the version) |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/ (object name equals `file`, with `DhizukuToolbox` replaced by `dhizuku-toolbox`) |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/latest |

Requires Android 9 or newer (Shizuku's wireless-debugging pairing needs Android 11 or newer). To check: Settings → About phone → Android version.

## How to use

<img src="https://dhizuku-toolbox.pages.dev/ui-full.png?v=1" width="360" alt="Dhizuku Toolbox interface overview">

Five numbered blocks run top to bottom; work through them in order. A sixth block, Settings, sits at the very bottom with one item: UI language. The screenshot shows all three components installed and Dhizuku active (it was taken before the Settings block existed — that one is at the very bottom).

**1 Install components**

Tap "Install all" to install Shizuku, Dhizuku and Telemetry Cleaner in order. It is done when all three rows read "Installed". The right side of each row shows whether it is installed and which version; when a newer build is bundled in a new APK of this app, the row offers to update and tapping it installs over the old one.

**2 Shizuku setup**

- **Pair Shizuku**: turn on Wireless debugging (phone on Wi-Fi). If Developer options are off, tapping it first walks you through enabling them — About phone → tap the software version number 7 times.
- **Start Shizuku**: brings up Shizuku's pairing and shows the wait time and result underneath. The pairing code is a system notification, not something in this app: pull down the notification shade, expand the Shizuku notification, type the six-digit code, tap "Pair" in the system dialog, then come back here. The status line turns green when it worked.

**3 Dhizuku setup**

The first three steps clear blockers. If any of them is left, the system will refuse to set a device owner. Each of the three buttons opens manual instructions; read them, tap "Got it", and do the steps yourself in the system.

- **3.1 Delete accounts**: Settings → Users & accounts → tap the account → "Delete account" at the bottom. While an account remains, `dpm` always reports `already has accounts`.
- **3.2 Reset Privacy Space**: it occupies an extra Android user, and a device owner cannot be set while it exists. The entry point is inside Privacy Space: Settings → More settings → "Reset Privacy Space" at the bottom. Resetting wipes its data.
- **3.3 Uninstall Doubao**: Doubao registers its own account in AccountManager, which cannot be removed from Users & accounts — the app itself has to go.
- **3.4 Activate Dhizuku via Shizuku**: pre-checks run first; once they pass, Dhizuku opens and you tap "Activate (via Shizuku)" in its UI. Back here, look at the status line under 3.4: green "active as device owner" means done; yellow tells you where it stopped.

**4 Clean telemetry**

The only row is "Open Telemetry Cleaner". All cleaning happens inside that app; start its enhanced mode in its settings, otherwise it only has ordinary Shizuku permission and cannot touch system-protected components.

**5 Done**

Once activated, the device owner role stays until you revoke it. To revoke, tap "Deactivate" — it opens Dhizuku for you, then follow the prompt to deactivate manually. Do not uninstall the app to get rid of it.

"View log" opens a separate page that records every step plus the device's raw output, and also writes it to `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log` (rotated to a `.1` copy past 512 KB).

If the last run ended with a crash, a red strip appears under the title on the first screen; tapping it goes straight to the stack trace in the log page.

At the top of the log page, "Generate diagnostics" assembles model, OS version, the version and state of all three components, the account and user lists and the last 60 log lines into one block of text and copies it automatically — paste that when reporting a problem instead of hunting for details.

Further down is the Shell area: run commands as shell (needs Shizuku authorization). A few common commands can be tapped to copy and fill them into the input; output shows below the input.

At the very bottom is Settings: UI language in three choices (System / 中文 / English). Switching rebuilds the UI in place and keeps your scroll position. On Android 13 and newer the choice is also handed to the system, so the launcher label follows ("Dhizuku Toolbox" / "Dhizuku 工具箱"); on Android 12 and older the launcher label only follows the global system language.

## Components

All three are bundled inside the APK, unmodified from upstream. Copyright belongs to their respective authors; licenses are in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

| Component | Version | Source |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| Telemetry Cleaner | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　Changelog [docs/CHANGELOG.md](docs/CHANGELOG.md)
