# Security policy

## Reporting a vulnerability
Please report security issues privately through GitHub's "Report a vulnerability" feature on this repository (Security tab) instead of opening a public issue.

## Design notes
- The VirusTotal API key is entered by the user and stored encrypted with an AES-256-GCM key held in the Android Keystore. It is sent only in the `x-apikey` header over HTTPS and is never logged.
- No API key or shared secret is embedded in the source, the build configuration or the APK.
- Files are only read, never executed, modified or deleted. Upload happens only after explicit confirmation.
- For a public deployment, use a backend proxy that keeps a server-side key; do not ship a shared key inside the app.
