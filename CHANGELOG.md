# Changelog

All notable changes to ZenKit Files will be documented in this file.

The format is based on Keep a Changelog.

## [0.1.0] - 2026-12-28

### Added

- Android-native file manager MVP (Kotlin 2.4.21, Jetpack Compose, Material 3, AGP 9.4.1, Gradle 9.8.2, minSdk 26 / targetSdk 36), package `com.zenkit.files`.
- Home screen: storage overview card (used / total / percent / available) and six category entries (下载 / 图片 / 视频 / 音频 / 文档 / 安装包) with count and size summaries, background scan status, privacy footer with version.
- Directory browser: file rows with kind badge, size and modified time, breadcrumb navigation with auto-scroll, sort sheet (name / size / time / type, asc / desc, folders first), in-directory filter, overflow menu (new folder / sort / select all / refresh).
- Global search screen with 250 ms debounce, full shared-storage walk (skips hidden dirs, root `Android`, unreadable dirs; capped at 30,000 files / 200 results), location subtitle, cancellation on leaving.
- Category screens for the six home categories with scanning state, empty state and truncation banner.
- File operations: new folder, rename, delete with confirmation, copy / cut / paste with clipboard bar, details dialog, multi-select batch copy / cut / rename / details / delete.
- Paste safety and error handling: skip same-directory cut and paste-into-itself, auto-rename conflicts to `name (1).ext`, continue after single-item failures and summarize results, streamed 128 KB chunk copy with progress and cancellation (partial destination cleaned up), atomic move with copy-then-delete fallback, preserved last-modified time.
- Access via shared storage: `MANAGE_EXTERNAL_STORAGE` on API 30+ with settings deep link, runtime read / write permission on API 26–29; no `INTERNET` permission. Chinese permission explanation screen with request / settings / recheck actions.
- Pure-Kotlin `domain` layer (`PathUtils`, `FileClassifier`, `FileSorter`, `FileSearch`, `FileFormat`, `PastePlanner`, `StorageScanner`, `FileManager`) and `data` layer (`LocalFileSystem`, `StorageAccess`, `AppContainer`).
- 68 JVM unit tests (domain + LocalFileSystem on real temp directories), all passing.
- Docs: Chinese README, execution plan, decision record (shared storage vs SAF), changelog.
- Unified ZenKit v1 launcher icon: adaptive foreground / background PNG layers in `mipmap-xxxhdpi`, `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`, legacy `ic_launcher` / `ic_launcher_round` PNGs for mdpi–xxxhdpi, manifest `android:icon` / `android:roundIcon`; placeholder vector removed.
