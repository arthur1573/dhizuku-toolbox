# Dhizuku Toolbox

[中文](README.md)　·　English

`com.toolbox.dhizuku` · versionName 4.0 · versionCode bumped by CI on every push

A root-free Dhizuku deployment tool for vivo / OriginOS. The APK bundles three unmodified upstream packages — Shizuku 13.6.0, Dhizuku 2.13.1, Telemetry Cleaner 1.7 — installs them from inside the app, walks the user past the blockers, sets Dhizuku as device owner, and then uses the same privileges to clean vendor telemetry components.

> Device owner is a system-level role: it can only be revoked by hand, and the app cannot be uninstalled while it holds that role. The release signature must match the certificate below, or existing users have to uninstall before upgrading.

## Download

Open **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** on your phone and install. Allow installing unknown apps the first time; later versions install straight over the old one.

| Route | Address |
|---|---|
| Cloudflare Pages | <https://dhizuku-toolbox.pages.dev/> |
| Cloudflare R2 | <https://pub-a307354ef46d491a977537361a335951.r2.dev/> |
| GitHub Release | <https://github.com/arthur1573/dhizuku-toolbox/releases/latest> |

## Requirements

| Item | Requirement |
|---|---|
| OS | Android 9 (API 28) or newer, targetSdk 34 |
| Shizuku pairing | wireless debugging needs Android 11 or newer |
| Prerequisites | no root, no computer; privileges come from Shizuku's shell (UID 2000) |
| Permissions | `REQUEST_INSTALL_PACKAGES`, `INTERNET`, `ACCESS_NETWORK_STATE`, `QUERY_ALL_PACKAGES`, `moe.shizuku.manager.permission.API_V23` |

minSdk is read from each component's manifest; the highest one wins, hence Android 9 overall:

| Package | Version | minSdk | Minimum OS |
|---|---|---|---|
| Dhizuku Toolbox | 4.0 | 28 | Android 9 |
| Shizuku | 13.6.0 | 24 | Android 7.0 |
| Dhizuku | 2.13.1 | 23 | Android 6.0 |
| TelemetryCleaner | 1.7 | 28 | Android 9 |

## Usage

Follow the order; use the equivalent screens on non-vivo phones.

1. **Install components**: tap Install all, allow unknown-app installs, and wait for all three rows to read Installed. After Check for updates, a row whose upstream release is newer than the bundled APK offers an upgrade — tap it to download and install.
2. **Shizuku setup**: tap Pair Shizuku (if Developer options are off it walks you to About phone → Software version, tap it 7 times), turn on Wireless debugging, tap Start Shizuku, then Start via Wireless debugging inside Shizuku; the 6-digit code is in the notification shade — type it, tap Pair, and the Shizuku row reads Running.
3. **Dhizuku setup**: this section lists the blockers; clear Delete accounts, Reset Privacy Space and Uninstall Doubao by hand. Then tap Activate Dhizuku via Shizuku; once the checks pass Dhizuku opens — tap Activate (via Shizuku) there, and the line here reads active.
4. **Clean telemetry**: tap Open Telemetry Cleaner, turn on Enhanced mode in its settings, then clean from its UI.
5. **Done**: to revoke activation, tap Deactivate and confirm it manually.

## Implementation notes

- **Component install**: the three upstream APKs live in `app/assets/` and go through `PackageInstaller` sessions; `STATUS_PENDING_USER_ACTION` launches the system confirmation, and a rejected session falls back to the system installer. Nothing is installed silently.
- **Component updates**: the `components-update.json` manifest (a Pages Function) scrapes the upstream release page for the official APK, skipping testkey/debug variants; the APK itself is proxied through `/components-dl/`, cached at the edge for 24 hours, and falls back to a direct GitHub fetch. Every download is checked for package name, signing certificate, a higher versionCode and a compatible minSdk — any mismatch discards it and reverts to the bundled APK.
- **Privilege path**: only Shizuku's Binder proxies are used (`libs/{api,provider,aidl,shared}/classes.jar`), no root is requested. Components the ROM blocks at shell level are left to upstream Telemetry Cleaner's `app_process` channel.
- **Hard preconditions for device owner**: `DevicePolicyManager` refuses while the device has extra users, has AccountManager accounts, or already has a device owner — `pm list users` showing more than the owner, `dpm` reporting `already has accounts`, or an owner that must be revoked first. The pre-check panel reports blockers in yellow.
- **Irreversible actions are never automated**: uninstall, disable and cleanup always hand over to the system UI or the upstream app for a human confirmation.
- **Bilingual UI**: every string goes through `Text.T(zh, en)`, with `Text.MODE` set to AUTO/ZH/EN (prefs key `lang`); switching calls `recreate()` and restores the scroll offset. On API 33+ `LocaleManager.setApplicationLocales` syncs the choice to the system, which also changes the launcher label.
- **Logging**: `LogFile` writes `Android/data/com.toolbox.dhizuku/files/logs/toolbox.log` (rotated to `.1` past 512 KB); `CrashGuard` records an abnormal exit and surfaces it on the first screen; `Diagnostics` collects model, OS, component states, accounts and users, plus the last 60 log lines, and copies the result.

## Layout

| Path | Contents |
|---|---|
| `app/AndroidManifest.xml` | versions, permissions, one receiver and two providers |
| `app/src/com/toolbox/dhizuku/` | `MainActivity`, `Installer`, `InstallReceiver`, `ApkProvider`, `ComponentCheck`, `UpdateManager`, `ShellRunner`, `LogFile`, `LogActivity`, `Diagnostics`, `CrashGuard`, `Text` |
| `app/res/` | icons, `values` / `values-en` |
| `app/assets/` | three upstream component APKs, packed with `aapt2 -A` |
| `libs/{api,provider,aidl,shared}/classes.jar` | Shizuku AIDL dependencies |
| `build.sh` | Gradle-free build: `aapt2` → `javac` → `d8` → `zipalign` → `apksigner` |
| `version.txt` | versionCode lower bound; CI bumps it per release |
| `docs/BUILD.md` | build, signing, CI and Cloudflare mirror details |
| `docs/site/` | Pages site and Functions |

## Build

```bash
export ANDROID_SDK_ROOT=/path/to/sdk   # needs build-tools 34 and platforms/android-34
KS_PASS=your-pass bash build.sh
```

`KS` (keystore path), `KS_ALIAS` and `OUT` can be overridden. Signing, SDK layouts, `d8` inputs and the CI gates are documented in [docs/BUILD.md](docs/BUILD.md).

## Release contract

| Item | Value |
|---|---|
| Signing certificate SHA-256 | `178ea3117d32f3bb003a8ffc63f9e3ec8a2c10fec250c508de613a7aeb4879cc` |
| versionName | `4.0`, matching the branch name |
| versionCode | Bumped by CI on every push (previous release + 1); `version.txt` is only a lower bound. `scripts/check-version.sh` checks format, increase and the value inside the APK |
| Release asset | `DhizukuToolbox-v4.0.apk`, fixed name overwritten in place |
| Update manifest | `https://dhizuku-toolbox.pages.dev/latest.json`, a Pages Function reading the latest Release |

## Troubleshooting

| Symptom | Fix |
|---|---|
| The activation button reports extra users or accounts | Clear the blockers via Delete accounts, Reset Privacy Space and Uninstall Doubao, then retry; check `pm list users` and `dumpsys account` in the in-app Shell area |
| Shizuku not running or not authorized | Run Start Shizuku and finish wireless pairing, then allow the permission request at the activation step |
| In-app update downloads but fails verification | Retry on another route; the `?v=<versionCode>` suffix bypasses CDN caching |
| Component download stalls | The edge proxy falls back to GitHub automatically; if both fail, use the bundled APK and wait for this app to catch up |
| A crash that cannot be reproduced | Follow the red strip into the log, or tap Generate diagnostics and paste the snapshot |

## Components

All three are unmodified upstream builds; copyright belongs to their respective authors. See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for licenses and full notices.

| Component | Bundled | Upstream |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| Telemetry Cleaner | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

## After a system update

A rootless uninstall only removes the record in the current user space; the system-partition APK stays. Once an OTA updates those system apps, that record no longer applies and the components are reinstalled. An OTA also stops Shizuku.

After updating, redo step 2 of Usage to start Shizuku, then rescan and clean again in Telemetry Cleaner. This is system behaviour, not a failed cleanup.

---

MIT © arthur1573　·　Changelog [docs/CHANGELOG.md](docs/CHANGELOG.md)
