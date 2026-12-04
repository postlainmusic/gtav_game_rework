# Cloudflare D1 status mirror

The canonical build checkpoint is `state/project.json` in GitHub.
Cloudflare D1 database `gtav-game-rework-state` stores sanitized `project_snapshot` only.
No game assets, decoding keys or local SAF identifiers may be mirrored.

2026-12-04: v0.7.0 Android ARM64 / host tests passed CI run 47381841441.
Source contains streamed binary and RSC7 decode plus Vulkan capabilities only.
No actual gameplay runtime or KL7 v0.7 device validation. The temporary Actions
workflow was removed after testing. Device evidence remains to be collected.
