# Architecture

## Boundaries

- `scanner/`: offline-first, read-only filesystem inventory, bounded magic-byte inspection, incremental SQLite cache.
- `android/` (planned): Kotlin SAF picker and file-descriptor bridge for Android 14, non-root operation.
- `plugins/` (planned): separately licensed RPF, binary, APK, shader, and asset analyzers.
- `cloudflare/`: normalized metadata, findings, jobs, and progress records.
- `AI Bridge` (planned): authenticated Cloudflare Worker API with consent, auditing, and signed device polling.

## Principles

- Never modify, extract, copy or upload the original 64 GB game files without explicit consent.
- Unknown RPF magic stays unknown. Naming `android*.rpf` is not proof of a native port.
- Build a knowledge graph from observed symbols and dependencies, not assumed source code.
- No root, no DRM bypass or game-asset redistribution.
- Avoid repeated work by caching size + mtime + file identity; add stronger invalidation when formats are recognized.
- Profile real frame timing and Vulkan support before claiming a 30 FPS target is achievable.
- Project metadata goes to D1; on-device SQLite remains authoritative for sensitive raw scan data.
