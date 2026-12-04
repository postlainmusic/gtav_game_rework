# GTA V Intelligence Android (early prototype)

Android Java (no third-party runtime dependencies). Designed for API 26+, target 34, specifically TECNO KL7 (Android 14). Build using Android Gradle Plugin 8.7.3 / Gradle 8.10.2 / JDK17 / Android SDK 35.

- Grant SAF read permission for the GTA V directory using Android's system picker.
- Tap Scan. Walk document-tree metadata, read up to **32 bytes** from changed files, and store results in app-private SQLite.
- Cancel stops after current operation; metadata already committed in batches is preserved. Re-running skips unchanged files when size and modified time are trustworthy.
- Export JSON via Android's system save dialog; export is explicitly user-initiated.
- No Internet permission, no root access, no modification of game files, no 64 GB unpack/copy.
- RPF magic-byte detection does **not** establish archive parsing support.
- Cloudflare state synchronization is separate and not built into this prototype.

Known caveats:
- SAF provider throughput depends on the file manager/storage backend.
- Some providers omit size/mtime, forcing a new 32-byte probe.
- Switching folders intentionally discards the prior index (one catalog per chosen tree in this MVP).
- Folder index can't detect removals until a future reconciliation implementation.
- APK not considered validated until GitHub Android build and on-device test.
