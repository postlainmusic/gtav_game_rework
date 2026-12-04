# Project State | 2026-12-04

## Confirmed inputs
- Private repository: `postlainmusic/gtav_game_rework`.
- KL7 Android 14, MT6789/Mali-G57 MC2, Vulkan 1.1.177, no root.
- User's successful v0.1 SAF report: **182 files**, **68,777,854,034 bytes (64.05 GiB)**.
- All 155 .rpf headers have little-endian magic `37 46 50 52` (0x52504637).
- 128 OPEN, 27 NG; total 17,194 declared entries in OPEN archives.
- OPEN archive tables+name blocks total 586,944 bytes. Maximum single reported table+names block is 38,816 bytes.
- Source: `research/GTAV_RPF7_HEADER_STUDY.md`. No proprietary game data committed.

## Implemented source
- `android/` v0.2: SAF inventory, header classifier fix, SQLite migration v1->v2.
- Metadata-only OPEN RPF7 table reader. Validates bounds, reconstructs entry paths, indexes to local SQLite, and exports JSON with asset category.
- NG/AES: header-only, no decryption, no extracted payloads.
- Attribution to MIT ragekit parser preserved in `LICENSES/RAGEKIT-MIT.txt`.
- v0.1 standalone debug APK previously built, and on-device file inventory demonstrated.

## Test evidence
- Local JDK17 synthetic minimal OPEN/NG RPF7, malformed bounds: PASS for parser logic.
- Local Java header classifier against all 155 observed 32-byte prefixes: PASS (128 OPEN + 27 NG).
- Local JDK17 file-extension category test: PASS.
- GitHub Actions v0.2 job failure: **no GitHub-hosted runner allocated**. Run IDs 47307397184, 47307573218, 47307914394; all jobs returned no steps, runner ID 0. The failures are before Java tests or Gradle invocation. Exact GitHub account / infrastructure cause unconfirmed.
- Therefore **v0.2 Android APK not built**, app's RPF table parser not tested on KL7, and real RPF inner-entry decoding not verified.

## Current gate
- Restore ability to run Android Gradle builds on GitHub or another authorized build environment.
- Install and verify v0.2 on KL7, inspect actual RPF7 OPEN table result in exported JSON.
- Add nested archive parser and data/asset analytics after validation.
- Cloudflare Worker authenticated synchronization remains unimplemented; D1 is updated through authorized connector calls.
- Standalone GTA V execution, Vulkan feature support, FPS and size reduction remain unverified.

## Project rules
- Do not misstate tests or release a nonexistent APK.
- No root, no DRM or security bypass, no copyrighted archives or keys uploaded.
- Never create permanent APK build workflow without user approval; clean up temporary workflows after use.
- GitHub remains the source of truth, D1 is a compact status mirror.
