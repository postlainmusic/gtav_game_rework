# GTA V Rework execution gates: 15 phases (2026-12-04)

Phase | State | Evidence / Missing
---|---|---
01 Audit | PARTIAL | Repo and licensing investigation
02 Foundation | PARTIAL | pread, read-only FD, bounded slices; missing job system
03 Universal Data | PARTIAL | Native OPEN/NONE archive tables
04 Crypto+Compression | PARTIAL/BLOCKED | Strict raw DEFLATE; NG/AES require valid keys
05 Recursive+VFS | PARTIAL | Bounded nested RPF inspection; no general mount manager
06 Verification | PARTIAL | Native decoded CRC32, streaming SHA-256, offline differential CLI
07 Resource | PARTIAL | RSC7 header and bounded streamed page decoding; typed assets missing
08 Streaming | NOT IMPLEMENTED | Async scheduling, cache budget, LOD
09 Graphics | PARTIAL | Native Vulkan device/extension probe; renderer missing
10 Audio | NOT IMPLEMENTED | AWC playback
11 Resource Explorer | NOT IMPLEMENTED | Real asset preview
12 World | NOT IMPLEMENTED | YMAP/YTYP scene
13 Physics+Animation | NOT IMPLEMENTED | Library integration
14 Script+Gameplay | NOT IMPLEMENTED | Independent game runtime
15 Optimization+Device | NOT IMPLEMENTED | Measured KL7 performance

v0.4 device report: 182 files, 78 directories, 155 RPF, 128 OPEN,
27 NG, 17,066 listed nonroot OPEN entries. 74 OPEN archives partial,
and exported JSON upload truncated. No full contents have been
independently verified. v0.5 uses .json.gz export.

Do not call CI PASS equivalent to DEVICE VERIFIED.
Next vertical slice: validate v0.5 gzip + SHA-256 on KL7, then
implement actual RSC7 decode and verified YTD preview, Vulkan 1.1
textured rendering, then one real Los Santos asset.
