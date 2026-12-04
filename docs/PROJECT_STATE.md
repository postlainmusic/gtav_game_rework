# Project State | 2026-12-04

## Verified project facts
- Private GitHub: `postlainmusic/gtav_game_rework`.
- Target TECNO KL7, Android 14 API 34, Helio G99, Mali-G57 MC2, Vulkan 1.1.177, 8GB RAM, no root.
- User screenshots show GTAV root with `android/`, `update/`, `androida.rpf` through at least `androidl.rpf`; `android/` includes `audio/`, `data/`, `metadata.dat`.
- Historical `libgtav.so` graphics crashes do not prove native engine functionality.

## Delivered and validated
- Rust scanner: CI passed: https://github.com/postlainmusic/gtav_game_rework/actions/runs/47302358687
- Android app source: `android/` (Java Android SAF, local SQLite, read-only 32-byte header inspection, incremental size/mtime cache, explicit JSON export).
- Android debug APK: Gradle compilation PASS, magic unit tests PASS, artifact upload PASS.
- Android build run: https://github.com/postlainmusic/gtav_game_rework/actions/runs/47304709595
- APK artifact name: `gtav-intelligence-android-debug`, artifact ID `15826576161`.
- This is a debug prototype, **not on-device tested**. No claims of RPF decoding or 30 FPS.

## Cloudflare
- D1 `gtav-game-rework-state`, UUID `a389e247-3ac7-4e48-9c50-b2f6f47d02eb` in APAC; schema created, compact state write/readback verified.
- No Cloudflare Worker API deployed; currently metadata synchronized through connector operations only. Future chats must explicitly read GitHub or Cloudflare state.

## Technical research
- `RatPrez/ragekit` 0.3.1 is MIT C++20; supports RPF7 and nested archives according to inspected upstream documentation.
- Critical mismatch: Android SAF document URI is not a filesystem path. The library's `Rpf::open(path)` and `open_memory(Bytes)` do not themselves solve bounded random-access on 1+ GB archives. Documented a future descriptor-based range reader in `research/RAGEKIT_REVIEW.md`.

## Next gates
1. On-device install and filesystem access (user selects game folder).
2. Real header compatibility observation from exported report.
3. Bounded-memory RPF parser backend.
4. Authenticated, user-consented Cloudflare Worker metadata sync.
5. Actual game runtime investigation; benchmark only when executable path works.

## Workflow policy
- One-off workflows are allowed, should use cache, and should be removed after results are recorded.
- Permanent APK workflow requires separate user approval.
- Report PASS only with actual evidence.
- Never upload user game assets, restricted code, keys or private full filesystem paths.
