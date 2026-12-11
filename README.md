# Niro Antivirus

[![Download APK](https://img.shields.io/badge/Download-APK-1E6FE0?style=for-the-badge&logo=android&logoColor=white)](https://github.com/exeHorizon423/NIRO-ANTIVIRUS/releases/download/latest/NIRO-ANTIVIRUS-debug.apk)

## Download APK

**[Download NIRO-ANTIVIRUS-debug.apk](https://github.com/exeHorizon423/NIRO-ANTIVIRUS/releases/download/latest/NIRO-ANTIVIRUS-debug.apk)** - clicking this link starts the download right away.

Direct link: https://github.com/exeHorizon423/NIRO-ANTIVIRUS/releases/download/latest/NIRO-ANTIVIRUS-debug.apk

Requires Android 9 or newer. After downloading, open the file and allow "Install unknown apps" for your browser or file manager when Android asks.

## Useful links

| What | Link |
| --- | --- |
| VirusTotal sign in | https://www.virustotal.com/gui/sign-in |
| VirusTotal create account | https://www.virustotal.com/gui/join-us |
| Get your VirusTotal API key (sign in first) | https://www.virustotal.com/gui/my-apikey |
| VirusTotal API v3 documentation | https://docs.virustotal.com/reference/overview |
| Public vs premium API (limits and usage rules) | https://docs.virustotal.com/reference/public-vs-premium-api |
| All releases of this app | https://github.com/exeHorizon423/NIRO-ANTIVIRUS/releases |
| Latest CI builds | https://github.com/exeHorizon423/NIRO-ANTIVIRUS/actions |

Android app (Kotlin, Jetpack Compose, Material 3) that checks files you choose with the **VirusTotal API v3**: SHA-256 lookup, upload when needed, polling, and a detailed per-vendor report.

> Niro scans only files you select. It is **not** real-time, device-wide antivirus and cannot remove malware. A clean result is not a guarantee of safety.

- Package: `com.niro.antivirus` · Min Android 9 (API 28) · Target/compile SDK 35
- Architecture: MVVM + Clean Architecture (see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md))

## Install
Use the download link above (also available on the Releases page and as an artifact of the latest *Android CI* run). A signed release APK is produced only when signing secrets are configured (below).

## Configure the VirusTotal API key
1. Create a free account at virustotal.com and copy your API key from your profile.
2. Open Niro. In the first-launch setup paste the key and tap **Validate and save**. It can be changed or removed later in **Settings**.
3. The key is encrypted with an Android Keystore AES-256-GCM key and never leaves the device except in the `x-apikey` header to VirusTotal. It is never part of the source, build or APK.

The free public API is rate limited (4 requests/minute, daily quota) and is for personal, non-commercial use. For a public deployment, put a backend proxy with a server-side key in front of VirusTotal instead of shipping a shared key.

## Features
- Onboarding: API key (show/hide, live validation, status), storage permission step that continues automatically once granted.
- Version-aware storage: Android 9 permission · Android 10 scoped storage with folder grants (SAF) · Android 11+ optional "All files access" · system file picker always available.
- File selection: system picker (`ACTION_OPEN_DOCUMENT`) or Niro browser (folders, breadcrumbs, search in folder, sort by name/size/date, icons).
- Details screen with name, size, type and SHA-256, then a **Continue Upload?** confirmation. Files over 32 MB use VirusTotal's large-file upload (limit 650 MB).
- Scan screen with 8 real stages; progress comes from bytes hashed/uploaded and VirusTotal's reported status. Cancellable.
- Report: verdict, detection ratio, statistics, file info and every engine VirusTotal returns, with vendor logos (local Simple Icons glyphs, initials fallback).
- Desktop Mode (Settings): sidebar navigation, split-pane report, multi-column vendor grid, table-style file browser, keyboard shortcuts (Ctrl+F search, Esc up). It is a desktop-style layout inside the Android app, not a native desktop application.
- Scan history, theme (system/light/dark), Terms and Privacy screens, open source licenses.

## Build
```
./gradlew testDebugUnitTest lintDebug assembleDebug
```
APK: `app/build/outputs/apk/debug/`. Requires JDK 17 and the Android SDK (platform 35).

### CI (GitHub Actions)
- `android-ci.yml`: on push to `main`, pull requests and manual `workflow_dispatch`. Validates the Gradle wrapper, runs unit tests and lint, builds the debug APK, uploads APK and reports as artifacts, publishes the "latest" pre-release, and writes a log summary to the `build-logs` branch.
- `emulator-smoke.yml`: launches the debug APK on Android 9, 10, 11, 12, 13 and 14 emulators (launch, rotation, restart, crash check) and renders screens on a tablet emulator (`smoke-api*` and `ui-shots` branches).
- Optional signed release: add repository secrets `NIRO_KEYSTORE_BASE64`, `NIRO_KEYSTORE_PASSWORD`, `NIRO_KEY_ALIAS`, `NIRO_KEY_PASSWORD`.

## Tested so far (actually executed)
- 23 JVM unit tests: JSON parsing, SHA-256, verdict logic, vendor name matching, report persistence, the scan use case (existing report, upload + polling, incomplete analysis, size limit) and the VirusTotal client against a mock server (valid/invalid key, 429 rate limit with retry, quota, 5xx retry, 404, upload, missing key, network failure).
- Emulator launch/rotation/restart on API 28, 29, 30, 31, 33, 34 (no crash).
- Screenshot rendering of home and report screens, mobile and Desktop Mode, light and dark.

## Known limitations
- Not yet verified on real devices or with a real VirusTotal key: live uploads, large files, permission grant/deny/revoke flows and both file pickers were not exercised end to end.
- Android 10: broad file browsing is only possible through folders the user grants; the legacy storage opt-out does not apply to apps targeting a newer SDK.
- `MANAGE_EXTERNAL_STORAGE` is fine for sideloading; Google Play requires a permission declaration.
- Vendors without a licensed logo in Simple Icons (for example ESET, Sophos, CrowdStrike, SentinelOne, AVG) show initials.
- File browser search covers the current folder only.
- A scan runs while the app is in memory; the OS may stop it if the app is killed.
- R8 minification is disabled for release builds.
- History is stored as JSON files rather than a database.
