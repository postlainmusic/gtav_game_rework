# Project State | 2026-12-04

## Milestone: v0.7.0 native GTA V Rework Data Core

- GitHub Actions [run 47381841441](https://github.com/postlainmusic/gtav_game_rework/actions/runs/47381841441): host native ASan/UBSan **PASS**, Android ARM64 APK **PASS**.
- Tested CI commit: `d65e018bd25573e5895b85c8aa07097cb6e0bc73`.
- Artifact ID: `15864421345`, APK: **1,187,887 bytes**, SHA-256: `35be38e4e4f19e3d682c91310a4d1307b373130c73bf622ab71865e294ebf209`.
- Code implementation: native read-only RPF7 inspect, strict streamed raw-DEFLATE, bounded nested archives, streamed RSC7 header/pages, CRC32/SHA-256, SQLite metadata, GZIP reporting, offline independently supplied hash manifest comparison, Vulkan device capability probe. The Vulkan component does **not** render frames.
- Actual user-device validation: **NOT TESTED** for v0.7.0. CI is not device validation.
- Dataset: 182 physical files, 78 folders, 155 RPF, 128 OPEN, 27 NG, ~64.05 GiB. v0.4 listed 17,066 non-root OPEN entries, but 74 archives had partially unverified metadata. v0.4 JSON upload was truncated.
- Blockers: no authorized NG/AES keys; no complete independent GTA V reference manifest; no v0.7 device report; no completed typed YTD/YDR parser, gameplay runtime, Vulkan renderer, or measured FPS.
- Full 15-phase gate/status table: [docs/MASTER_EXECUTION_STATUS.md](MASTER_EXECUTION_STATUS.md). JSON machine truth: [state/project.json](../state/project.json).

## Next acceptance gates

1. Install v0.7 APK on KL7; scan existing read-only SAF folder and inspect newly exported `.json.gz` report.
2. Verify a real unencrypted binary and resource entry; compare decoded hash against an independently generated reference, recording mismatches.
3. Implement actual licensed texture parsing and Vulkan 1.1 textured rendering before attempting a real-world demo.
4. Keep user game assets and any authorized keys off GitHub and Cloudflare.

## Workflow policy

Temporary GitHub Actions validation workflow is deleted after the v0.7 CI success. No permanent workflow was created without approval. This project uses GitHub source as truth, with a sanitized Cloudflare D1 status mirror.
