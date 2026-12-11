# Changelog

## 1.0.0
- First release: onboarding with VirusTotal API key validation and Keystore-encrypted storage.
- Android-version aware storage setup (Android 9 permission, Android 10 folder grants, Android 11+ all files access) plus the system file picker.
- Niro file browser with breadcrumbs, search and sorting; selected-file details with SHA-256 and a "Continue Upload?" confirmation.
- VirusTotal API v3 workflow: hash lookup, upload (including large-file upload URL), polling, retries, rate-limit and quota handling.
- Staged scan screen, detailed report with per-vendor results and local vendor logo database, scan history.
- Desktop Mode (sidebar, split-pane report, multi-column vendor results), light/dark/system theme.
- GitHub Actions: validation, unit tests, lint, debug APK, optional signed release APK, emulator smoke tests.
