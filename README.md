# GTA V Game Rework Intelligence

Private offline-first GTA V Android dataset research and analyzer, distinct from the future standalone GTA V port.

## Versions

**v0.1.0:** Successfully built Android debug APK; the user installed it and exported a 182-file, 64.05-GiB inventory from TECNO KL7.

**v0.2.0:** Source code committed, **not yet built into an APK** because GitHub-hosted CI runs failed before acquiring a runner. The Java metadata reader logic has passed local synthetic fixture and observed-header tests.

## v0.2 source features

- No root or Internet permission; Android Storage Access Framework (SAF) read-only file tree.
- Recognize RPF7 using actual on-disk little-endian magic `37465052`; distinguish OPEN / NG / AES.
- Bounded RPF7 OPEN directory table reader. Index member names, paths, offset metadata in local SQLite without unpacking huge game archives.
- SQLite migration from v0.1 inventory and explicit user-driven JSON report export.
- Identify candidate resource families from file extension: model, texture, audio, world, animation, collision, script, shader, etc.
- Do not attempt to decode encrypted NG archives or distribute game payloads.

## Repository state

- Canonical human progress: `docs/PROJECT_STATE.md`
- Machine-readable state: `state/project.json`
- Real header analysis (aggregated, no raw game data): `research/GTAV_RPF7_HEADER_STUDY.md`
- RPF7 parser upstream attribution: `LICENSES/RAGEKIT-MIT.txt`
- Cloudflare D1 `gtav-game-rework-state`: sanitized metadata mirror, not an unprotected public API.

## Build (when an Android SDK-enabled runner is available)

```sh
gradle -p android --build-cache :app:assembleDebug
```

Needs JDK17, Gradle 8.10.2, Android SDK35, AGP8.7.3.

## Caution

Neither RPF7 header detection nor Java compilation proves actual on-device archive decoding, game runtime compatibility, or 30 FPS. Do not upload proprietary game resources, code, secrets, or decryption keys.
