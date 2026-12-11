# Architecture

Single Gradle module (`app`) organised by layer, following MVVM + Clean Architecture:

| Package | Role |
| --- | --- |
| `domain` | Models, repository interfaces and `ScanFileUseCase` (the whole scan workflow). No Android types. |
| `data` | `VirusTotalClient` (OkHttp), JSON parsers, Keystore key store, DataStore settings, file-based history, storage access and browser backends. |
| `feature` | One package per area (onboarding, home, scan, report, history, settings, legal) with Compose screens and ViewModels. |
| `designsystem` | Theme, colours, typography, reusable components, shield logo. |
| `core` | Formatting and streaming SHA-256. |
| `app` | Application, dependency container, navigation and the Desktop Mode sidebar shell. |

## Scan workflow
1. Hash the file locally (streaming SHA-256).
2. `GET /files/{sha256}`. If a report with engine results exists, use it. Nothing is uploaded.
3. Otherwise `POST /files` (or `GET /files/upload_url` + POST for files over 32 MB, up to 650 MB).
4. Poll `GET /analyses/{id}` with back-off until `completed`, or report the analysis as incomplete.
5. Store the report locally and show it.

Progress values come from real events: bytes hashed, bytes uploaded and the status string returned by VirusTotal.

## Storage
- Android 9: `READ_EXTERNAL_STORAGE` runtime permission, direct file access.
- Android 10: scoped storage; folders are granted through the Storage Access Framework (the legacy opt-out is not available to apps targeting a newer SDK).
- Android 11+: optional "All files access"; folder grants also work.
- The system file picker (`ACTION_OPEN_DOCUMENT`) always works.

## Vendor logos
`VendorLogoData` holds glyph outlines from Simple Icons (CC0). `VendorLogoMatcher` normalises engine names and maps them by prefix. Unknown vendors show initials. Microsoft's four-square mark is drawn from its published geometry.
