# GTA V Intelligence Android v0.2.0 (source)

Android Java, no third-party runtime dependencies; API26+, target API34, designed for TECNO KL7 Android14.

## Features

- Android SAF directory picker, persists read-only folder permission.
- Read-only recursive file inventory with SQLite cache (size+mtime) and explicit JSON export.
- Fixes v0.1 RPF7 classification from real 155 archive headers (`37 46 50 52`).
- Parses RPF7 `OPEN` archives: bounded forward-only archive table and name pool read (8MiB total max); validates directory tree and entry offsets; writes metadata-only virtual member index to SQLite.
- NG/AES archives: reports header entry count and encryption flag only; no decryption.
- Preserves existing v0.1 scan metadata through SQLite v1->v2 migration; re-running a scan can index archives from the old inventory.
- Classifies member names by likely asset family (texture, model, audio, world, animation, shader, script, etc.) in JSON export.
- No root, no Internet permission, no source write, no bulk archive unpack/copy.

## Build

```
gradle -p android :app:assembleDebug
```

Gradle 8.10.2, Android Gradle Plugin 8.7.3, JDK17, Android SDK35.

## Validation status

- Java core logic checked locally against synthetic fixture and 155 observed headers.
- GitHub Actions attempts for v0.2 fail before runner allocation, so **Android build and on-device integration have not passed**.
- v0.1 APK remains the last Android version built and on-device inventory was demonstrated.
- Until real table reading is run on KL7, the 17,194 entry count is derived only from archive headers.

## Caveats

- This is an offline diagnostic app, not a GTA V game port.
- Only first-level archive entry tables are indexed. Nested RPF contents and resource data are not decoded.
- SAF provider performance, naming rules and seek support vary. No file-descriptor hacks or privileged paths.
- Unavailable metadata (size/mtime) can cause repeated header reads.
- Deleted source files are not yet pruned from existing indexes; selecting a different root resets the database.
- JSON reports are exported only after the user explicitly selects a destination and may reveal relative filenames; inspect before sharing.
