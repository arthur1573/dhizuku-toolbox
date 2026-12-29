# Dhizuku Toolbox

[中文](README.md)　·　English

`com.toolbox.dhizuku` · versionName 4.0 · versionCode in `version.txt`

A root-free Dhizuku deployment tool for vivo / OriginOS. The APK bundles three unmodified upstream packages — Shizuku 13.6.0, Dhizuku 2.13.1, Telemetry Cleaner 1.7 — installs them from inside the app, walks the user past the blockers, sets Dhizuku as device owner, and then uses the same privileges to clean vendor telemetry components.

> Device owner is a system-level role: it can only be revoked by hand, and the app cannot be uninstalled while it holds that role. The release signature must match the certificate below, or existing users have to uninstall before upgrading.

## Download

Open **[dhizuku-toolbox.pages.dev](https://dhizuku-toolbox.pages.dev/)** on your phone and install. The first time you will need to allow installing unknown apps; later versions install straight over the old one, no uninstall needed.

The file name is fixed as `DhizukuToolbox-v4.0.apk` (`dhizuku-toolbox-4.0.apk` on R2) and is overwritten in place on every release, so a direct link you save keeps working.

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
| Prerequisites | no root, no computer; all privileges come from Shizuku's shell (UID 2000) |
| Permissions | `REQUEST_INSTALL_PACKAGES`, `INTERNET`, `ACCESS_NETWORK_STATE`, `QUERY_ALL_PACKAGES`, `moe.shizuku.manager.permission.API_V23` |

minSdk for each of the four packages, read from their own manifests; the highest one wins, which is why this app needs Android 9:

| Package | Version | minSdk | Minimum OS |
|---|---|---|---|
| Dhizuku 工具箱 | 4.0 | 28 | Android 9 |
| Shizuku | 13.6.0 | 24 | Android 7.0 |
| Dhizuku | 2.13.1 | 23 | Android 6.0 |
| TelemetryCleaner | 1.7 | 28 | Android 9 |

## Usage

First run: follow the order, don't skip steps; use the equivalent screens on non-vivo phones.

1. **Install components**: tap Install all, allow unknown-app installs, and wait for all three rows to read Installed. After Check for updates, a row whose upstream release is newer than the bundled APK downloads and installs it when tapped (or when Install all is tapped again); the download is checked against the recorded signing certificate and discarded on mismatch.
2. **Shizuku setup**: tap Pair Shizuku (if Developer options are off it walks you to About phone → Software version, tap it 7 times), turn on Wireless debugging, tap Start Shizuku, then Start via Wireless debugging inside Shizuku; the 6-digit code is in the notification shade — type it, tap Pair, and the Shizuku row reads Running.
3. **Dhizuku setup**: this section lists the blockers; open Delete accounts, Reset Privacy Space and Uninstall Doubao one by one and clear them by hand. Then tap Activate Dhizuku via Shizuku; once its checks pass it opens Dhizuku — tap Activate (via Shizuku) there, and the line here reads active when done.
4. **Clean telemetry**: tap Open Telemetry Cleaner, turn on Enhanced mode in its settings, then clean from its UI.
5. **Done**: to revoke activation, tap Deactivate and confirm it manually.

## Implementation notes

- **Component install**: the three upstream APKs live in `app/assets/` and are installed through `PackageInstaller` sessions; `STATUS_PENDING_USER_ACTION` launches the system confirmation, nothing is installed silently.
- **Privilege path**: only Shizuku's Binder proxies are used (`libs/{api,provider,aidl,shared}/classes.jar`), no root is requested. Components that the ROM blocks at shell level are left to upstream Telemetry Cleaner's `app_process` channel; this app does not act on their behalf.
- **Hard preconditions for device owner**: `DevicePolicyManager` refuses while the device has extra users, has AccountManager accounts, or already has a device owner. Hence:
    - extra Android users (vivo's Privacy Space occupies one) → fails as soon as `pm list users` shows more than the owner;
    - system accounts (Doubao's account is not removable under Users & accounts) → `dpm` reports `already has accounts`;
    - an existing device owner → revoke it first.

    Tapping "Activate Dhizuku via Shizuku" runs the pre-checks first; blockers come back as a yellow list. Once they pass, Dhizuku opens and the user taps "Activate (via Shizuku)" there.

- **Irreversible actions are never automated**: uninstall, disable and cleanup always hand over to the system UI or the upstream app for a human confirmation.
- **Component versions**: `ComponentCheck.REMOTE` holds the bundled versions; the latest upstream versions are aggregated by the Pages Function `docs/site/functions/components.json.js` and read from `https://dhizuku-toolbox.pages.dev/components.json`, so the app never calls GitHub directly.
- **Bilingual UI**: every string goes through `Text.T(zh, en)`, with `Text.MODE` set to AUTO/ZH/EN (prefs key `lang`); switching calls `recreate()` and restores the `scrollView` offset, while `strings.xml` / `values-en` only carry the app name and the log page title. On API 33+ `LocaleManager.setApplicationLocales` syncs the choice to the system, which also changes the launcher label.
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
| `version.txt` | versionCode |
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
| Signing certificate SHA-256 | `178eaa3117d32f3bb003a8fffc63f9e3ec8a2c10fec250c508de613a7aeb4879cc` |
| versionName | `4.0`, matching the branch name |
| versionCode | `version.txt`, bumped by hand with each code change; `scripts/check-version.sh` checks format, increase and the value inside the APK |
| Release asset | `DhizukuToolbox-v4.0.apk`, fixed name overwritten in place |
| Update manifest | `https://dhizuku-toolbox.pages.dev/latest.json` |

## Troubleshooting

| Symptom | Fix |
|---|---|
| The activation button reports extra users or accounts | Clear the blockers via "Delete accounts", "Reset Privacy Space" and "Uninstall Doubao", then retry; check `pm list users` and `dumpsys account` in the in-app Shell area |
| Shizuku not running or not authorized | Run "Start Shizuku" and finish wireless pairing, then allow the permission request at the activation step |
| In-app update downloads but fails verification | Switch route: fixed-name R2 object → legacy `-vcNN` fallback; the `?v=<versionCode>` suffix exists to bypass CDN caching |
| A crash that cannot be reproduced | Follow the red strip on the first screen into the log, or tap "Generate diagnostics" and paste the snapshot |

## Components

All three are unmodified upstream builds; copyright belongs to their respective authors. See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for licenses and full notices.

| Component | Bundled | Upstream |
|---|---|---|
| Shizuku | 13.6.0 | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases) |
| Dhizuku | 2.13.1 | [iamr0s/Dhizuku](https://github.com/iamr0s/Dhizuku/releases) |
| Telemetry Cleaner | 1.7 | [Eynnzerr/TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner/releases) |

---

MIT © arthur1573　·　Changelog [docs/CHANGELOG.md](docs/CHANGELOG.md)
