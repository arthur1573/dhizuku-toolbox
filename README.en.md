# Dhizuku Toolbox

**English**　·　[简体中文](README.md)

One installer that bundles four tools — **Shizuku / Dhizuku / X Labs (幻实验室) / Telemetry Cleaner** — with one-tap install, one-tap device-owner provisioning, blocking-issue cleanup and a one-tap revoke. No root. Android 9.0+ (the bundled Telemetry Cleaner 1.7 requires Android 9).

> **Built for vivo (OriginOS / Funtouch OS) only.** The cleanup steps are shaped around vivo's Atomic Privacy System and account model. On other brands, use your own equivalent screens — the cleanup buttons will not line up.

<p align="center">
  <img src="docs/images/ui-1.png" width="248">
  <img src="docs/images/ui-2.png" width="248">
  <img src="docs/images/ui-3.png" width="248">
</p>

<p align="center"><sub>UI mockups (redrawn to the v3.9 layout): install / activation &amp; cleanup / telemetry &amp; deactivation</sub></p>

## Download

**Use the download page: [dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** — version, size and SHA-256 are all on the page, and the button installs straight from a phone.

Three mirrors serve the same build. Use whichever one reaches you:

| Mirror | URL |
|---|---|
| Cloudflare Pages | https://dhizuku-toolbox.pages.dev/DhizukuToolbox-v3.9.apk |
| Cloudflare R2 | https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-3.9.apk |
| GitHub Release | https://github.com/arthur1573/dhizuku-toolbox/releases/download/v3.9/DhizukuToolbox-v3.9.apk |

11.0 MB. The SHA-256 is not pinned here (it changes on every build) — take it from the [`v3.9` release notes](https://github.com/arthur1573/dhizuku-toolbox/releases/tag/v3.9) or `latest.json`.

You need to allow "install unknown apps". Every build is signed with the same key, so new versions install over the old one — no uninstall step. Once installed, **Check for updates** inside the app reads `https://dhizuku-toolbox.pages.dev/latest.json` (falling back to the same manifest on R2), compares versions, downloads and verifies SHA-256 — GitHub is not required.

## System requirements

The toolbox itself requires **Android 9.0 (API 28) or newer** — that floor comes from the bundled Telemetry Cleaner 1.7. Each component has its own minimum:

| Item | Minimum | Notes |
|---|---|---|
| Toolbox | **Android 9.0** (API 28) | Since 3.9. Android 8.x cannot install it — stay on [3.8](https://github.com/arthur1573/dhizuku-toolbox/releases/tag/v3.8) |
| Shizuku 13.6.0 | Android 7.0 (API 24) | Installs fine, but wireless-debugging pairing needs Android 11+; older versions must be activated over `adb` from a PC |
| Dhizuku 2.13.1 | Android 6.0 (API 23) | — |
| X Labs (幻实验室) 5.0 | **Android 10.0** (API 29) | On Android 9 this one fails with `INSTALL_FAILED_OLDER_SDK`; the others are unaffected |
| Telemetry Cleaner 1.7 | **Android 9.0** (API 28) | 1.6 supported Android 8.0; the upgrade raised the floor |

Check your device: Settings → About phone → Android version, or `adb shell getprop ro.build.version.sdk` (28 = 9.0, 29 = 10, 30 = 11).

## Interface language

The app ships both Chinese and English copy. The button in the top right switches between `EN` and `中文` and the choice is remembered; an English system locale starts in English. All four long walkthroughs (workflow, accounts, Atomic Privacy System, Developer options) have English versions too.

## How to use

Do these in order. Do not skip steps.

1. Install all four components until every row reads **Installed**.
2. Tap **Pair and start Shizuku**, then follow the prompts to enable wireless debugging and start Shizuku.
   - **The pairing code hides in the notification.** Before pairing, grant Shizuku notification permission, turn off silent notifications, enable heads-up (banner) notifications, and in iManager allow Shizuku to auto-start and run in the background.
   - When the six-digit code appears, do **not** close the system dialog. Pull down the notification shade, expand the Shizuku notification, type the code there, then return to the dialog and tap **Pair**.
3. If Developer options are off, tap **Enable Developer options** and follow the dialog: tap the software version seven times, then turn on **Wireless debugging**. Without it Shizuku cannot start.
4. In **Clear blocking issues**, run ① Delete accounts → ② Reset Atomic Privacy System → ③ Uninstall Doubao. Each step carries its own manual walkthrough.
5. Tap **Activate Dhizuku** and let the log finish.
6. Success looks like the first line of the activation panel turning green: **Active — device owner**.
7. Open **Telemetry Cleaner**, go to Settings and enable **Enhanced mode**; otherwise it only runs with plain Shizuku permissions.
8. To roll back, use **Revoke Dhizuku** at the bottom of the page.

## FAQ

| Symptom | Cause | Fix |
|---|---|---|
| The pairing dialog shows no input field, or it flashes and disappears | vivo folds or silences Shizuku's pairing notification | Grant notification permission, disable silent notifications, enable heads-up; in iManager allow auto-start and background high-power use; keep the dialog open and type the code from the expanded notification |
| Activation fails with `already has accounts` | Accounts are still present | Run step ①. Accounts registered by an app itself cannot be fixed by deleting the account alone — clear that app's data or uninstall it |
| Activation fails with "there are other users besides the owner" | The Atomic Privacy System is effectively a second user | Run step ② and confirm the user list is back to the owner only |
| Revoking fails with `Attempt to remove non-test admin` | Retail firmware forbids removing an admin from outside | Revoke inside the Dhizuku app itself; the toolbox will open its settings page for you |
| The install session returns result code 4, or a package stays "pending" | System restriction, or stale package state | Tap **Refresh install state**; if it still looks wrong, tap **Restart app (refresh package info)** |
| vivo account or push breaks after telemetry cleanup | A device-registration component was removed | Tap **Restore removed components**; it replays the scan record item by item |
| In-app **Check for updates** reports a failure | No connectivity, or the GitHub API is rate-limited or blocked | The app falls back to reading the `releases/latest` redirect; if that also fails, download manually from the Release page |

When reporting a problem, tap **Copy log** in the app. The log includes package state, accounts, users and `dpm` results.

## The four components

All four ship inside the APK, so you do not need to download them separately. The table is for people who want them standalone or want to check versions.

| Component | Version | Upstream | Direct link from this repo |
|---|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) | [Download](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/Shizuku-v13.6.0.apk) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) | [Download](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/Dhizuku_v2.13.1.apk) |
| X Labs (幻实验室) | 5.0 | Distributed on Coolapk, no public repository | [Download](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/%E5%B9%BB%E5%AE%9E%E9%AA%8C%E5%AE%A4_5.0.apk) |
| Telemetry Cleaner | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) | [Download](https://github.com/arthur1573/dhizuku-toolbox/raw/3.9/app/assets/TelemetryCleaner-v1.7.apk) |

All four are unmodified upstream builds and remain the property of their authors. The third has package name `com.itos.shellbox` and the APK label `X Labs`; this document calls it X Labs throughout. Licenses: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

## Why this cannot be a true one-tap

- **The pairing code cannot be filled in for you.** Wireless-debugging pairing is a SPAKE2 handshake. The six-digit code is generated by the system, shown only in a system dialog, and reading it needs system-level permissions.
- **Device owner demands a clean device.** If any account exists, or any user besides the owner, `dpm set-device-owner` refuses outright — and clearing those is only possible through vendor UI.

The toolbox chains the steps before and after pairing. What is left for a human is typing six digits and two taps in system menus.

## Risks

- Device-owner grants near-system-level reach; once active, Dhizuku can call a great many interfaces.
- Telemetry cleanup touches components such as `com.vivo.devicereg`, which may affect device verification for the vivo account.
- Uninstalling Doubao wipes its account and local data; you will need to reinstall it afterwards.

---

MIT © arthur1573　·　Build from source: [docs/BUILD.md](docs/BUILD.md)　·　Changelog: [docs/CHANGELOG.md](docs/CHANGELOG.md)　·　Current v3.9 (versionCode 30)
