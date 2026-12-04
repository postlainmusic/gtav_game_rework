# GTA V Game Rework Intelligence

Offline-first, read-only GTA V data analysis and research for Android. This project is separate from a playable standalone GTA V port.

## Android 0.1.0 debug prototype

The app is located in `android/` (Android API 26+, Java, no third-party runtime dependencies). Features:
- Pick `GTAV/` using Android Storage Access Framework and grant persisted read-only access.
- Recursively inventory files, read **up to 32 bytes** from a changed file, detect RPF/ELF/PE/DEX/ZIP signatures, and save indexed results in local SQLite.
- Skip unchanged files on future scans when size and modified time are reliable.
- Cancel scans, preserve completed metadata, and export JSON with a user-selected destination.
- No `INTERNET`, all-files storage, or root permission.

A debug APK was built successfully on GitHub Actions:
https://github.com/postlainmusic/gtav_game_rework/actions/runs/47304709595

**Important:** Compilation and unit tests passed, but no on-device test or GTA V archive decoding has yet been verified. Do not confuse this diagnostic APK with a playable GTA V port.

## Desktop scanner

Rust implementation in `scanner/`; CI passed: https://github.com/postlainmusic/gtav_game_rework/actions/runs/47302358687

## Research and state tracking

- `docs/PROJECT_STATE.md` records verified progress and remaining work.
- `state/project.json` is machine-readable canonical metadata.
- `research/RAGEKIT_REVIEW.md` records upstream parser findings and the required Android SAF range-read adaptation.
- Cloudflare D1 mirrors sanitized state. No game files are uploaded.
- Only public upstream code under applicable licenses can be integrated; source ownership and rights remain with their respective authors.

No DRM or access-control circumvention, no proprietary game-data redistribution.
