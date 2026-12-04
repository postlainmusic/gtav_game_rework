# Project State | 2026-12-04

## Confirmed inputs
- Public repository (changed by owner): `postlainmusic/gtav_game_rework`.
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
- Prior private-repository GitHub Actions attempts were blocked before runner assignment. After repository became Public, run **47311071902** passed all Java parser/category unit tests, Android SDK verification, Gradle debug APK build, artifact validation and upload.
- Verified v0.2 debug APK: **25,689 bytes**, SHA-256 `a7c912c105adfa2456b26b4130f17bf81008ad47460489f65d20aa3e805d8861`. Artifact ID `15828709334`.
- The app's RPF table parser still awaits validation on real archives on KL7; on-device RPF inner-entry indexing is **not yet verified**.

## Current gate
- Install and verify the built v0.2 on KL7; inspect actual RPF7 OPEN table result in exported JSON.
- Add nested archive parser and data/asset analytics after validation.
- Cloudflare Worker authenticated synchronization remains unimplemented; D1 is updated through authorized connector calls.
- Standalone GTA V execution, Vulkan feature support, FPS and size reduction remain unverified.

## Project rules
- Do not misstate tests or release a nonexistent APK.
- No root, no DRM or security bypass, no copyrighted archives or keys uploaded.
- Never create permanent APK build workflow without user approval; clean up temporary workflows after use.
- GitHub remains the source of truth, D1 is a compact status mirror.


## v0.3 Map First release
- User-directed design: collect and persist **all SAF folders and file locations before reading file headers or RPF tables**. SQLite v3 has `map_nodes`, `scan_state`, and `scan_errors`.
- Phase 1 enumerates and stores only directory/file metadata and SAF document IDs; a complete traversal is a precondition for phase 2. Pruning deleted cache entries happens only after full successful mapping. Phase 2 uses saved document IDs to read bounded headers and OPEN RPF tables.
- On-device v0.2 JSON report actually showed 182 files, 155 RPF7 roots, 54 OPEN roots indexed, 27 NG skipped, 4,904 inner entries. Another 74 OPEN archive roots lacked records and need detailed error accounting. These numbers supersede previous 'not tested' status.
- GitHub Actions run [47312341741](https://github.com/postlainmusic/gtav_game_rework/actions/runs/47312341741) **SUCCESS**: Java checks, SDK verification, Android APK build and artifact upload. Artifact `15829677410`, APK size 29,321 bytes, SHA-256 `2358f8e0850f2ccc7ba5a152e9b1ad17f9e87664bca28a389ec655ac6b090f56`.
- Source compiled and CI passed. **On-device v0.3 map-before-read execution not yet verified.** The map describes logical SAF locations, not raw physical flash extents.
- Temporary workflow cleaned after successful CI.
