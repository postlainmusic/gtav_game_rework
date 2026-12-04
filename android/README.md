# GTA V Intelligence Android v0.3.0

Offline, no root, no Internet, no game-payload copy. Java Android app using SAF and local SQLite.

## Two-phase inventory-first pipeline

1. **Map:** Enumerate the complete SAF directory tree, persisting each folder and file with relative path, parent, SAF document ID, MIME type, size, modified time, and scan generation to local SQLite. Do not open any file stream in this phase. Only when enumeration succeeds without errors is the current map considered complete. Deleted files and stale archive entries are pruned on successful complete enumeration, never on cancellation or query failure.
2. **Analyze:** Open files from their saved document IDs, inspect changed 32-byte signatures, then read bounded OPEN RPF7 metadata tables. NG/AES remain header-only. Use the existing size/mtime cache and emit explicit per-archive errors to the report.

Reports include `file_map`, `map_complete`, `scan_phase`, `scan_errors`, plus v0.2 fields. No payload bytes are exported. The saved map describes **logical file locations** within SAF, not physical filesystem block offsets. Android SAF does not expose actual on-disk extents on a non-rooted device. Inner RPF offsets are offsets relative to their archive and are available for indexed OPEN entries.

## Limitations

- Current reader indexes first-level OPEN archive entries only. Nested RPF recursion is not yet implemented.
- Resource decoding, encrypted tables, dependency analysis and actual game execution are not implemented.
- SQLite local map is scoped to one chosen SAF root; changing the root clears the former map. Rechoosing the same root does not.
- Unknown size/mtime may trigger repeated header inspection. SAF providers may lack stable document IDs across rearrangements.
- A successfully mapped folder does not imply its contents are decrypted or parsable.
- If any folder listing fails, the old map is not pruned and analysis does not start.
- Only metadata is stored and explicitly exported; reports can reveal file names.

## Build

Gradle 8.10.2, Android Gradle Plugin 8.7.3, JDK17, Android SDK35:

```bash
gradle -p android --no-daemon --build-cache :app:assembleDebug
```
