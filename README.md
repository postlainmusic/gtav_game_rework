# GTA V Rework Engine | Native Android Data Core

Current milestone v0.7 is an Android ARM64 read-only GTA V dataset
analyzer with native RPF7 metadata parsing, bounded nested archive
inspection, RSC7 header and strict streamed resource page decoding, strict raw-DEFLATE/plain binary decoding, native
SHA-256 sample verification, SQLite archive catalog and compressed
JSON report export. Includes a Vulkan device capability probe (not a renderer). This is not a playable GTA V port.

Game files remain on the Android device through read-only SAF.
No root, game data uploads, NGLauncher binaries or encryption keys.
AES/NG need valid authorized keys. Typed RSC7 resource interpretation and actual
texture/model/map rendering have NOT been implemented.

- Build: gradle -p android --build-cache :app:assembleDebug
- NDK C++17 native source: android/app/src/main/cpp
- Independent comparison: tools/compare_reference.py
- Milestone truth table: docs/MASTER_EXECUTION_STATUS.md
- Reference format: docs/REFERENCE_MANIFEST.md
- NGLauncher static analysis: research/NGLAUNCHER_BINARY_EVIDENCE.md
- Canonical JSON state: state/project.json

Do not equate synthetic host/CI success with real GTA V content
verification or device gameplay. 30+ FPS remains a long-term goal.
