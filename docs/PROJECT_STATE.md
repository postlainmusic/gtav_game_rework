# Project State

Date: 2026-12-04.

## Confirmed

- GitHub: `postlainmusic/gtav_game_rework` (private).
- Target: TECNO KL7, Android 14 API 34, Helio G99, Mali-G57 MC2, RAM 8 GB, Vulkan 1.1.177.
- Screenshot: `GTAV/android/`, `GTAV/update/`, `androida.rpf` to at least `androidl.rpf`.
- `GTAV/android/` contains `audio/`, `data/`, and `metadata.dat`.
- Historical debug logs mentioned `libgtav.so` and a Vulkan 1.3 dynamic rendering feature requirement, but not yet verified as native ARM64 game engine.
- Cloudflare D1 `gtav_intelligence` initialized, UUID `e73ad39c-2e35-47d3-9c63-174932bcfca0`.

## Roadmap gates

1. Bootstrap code and validate CI.
2. Android SAF scan with minimal user interaction.
3. Probe file signatures and RPF archive variants.
4. Inspect the launcher APK and runtime binaries where legally accessible.
5. Add authenticated Worker + controlled device jobs and telemetry synchronization.
6. Investigate GPU compatibility and performance before standalone-port decisions.

## Workflow policy

Temporary testing workflows are allowed; cache everything reusable and remove one-off workflows when finished. Permanent APK workflow requires user approval. Never claim tests passed without running them.
