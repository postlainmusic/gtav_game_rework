# Native engine audit and verification

- v0.3 observed 155 RPF7 (128 OPEN, 27 NG). 54 OPEN indexed, 74 OPEN failed
  with exactly `IOException: Invalid binary flags`.
- RatPrez/ragekit (MIT, Richard Saville, 2026, CodeWalker-derived format structures)
  likewise rejects binary flag words above 1. Direct RageKit reuse does not
  automatically fix those archives.
- v0.4 independently implements its documented table layout, preserving unknown
  binary flags and identifying `partial_unverified` archives. This is not full
  content validation. It adds native pread and atomic filesystem map staging.
- Acceptance gates: native unit tests, Android ARM64 APK compilation, actual KL7
  scan, differential checking with independently verified reference reader,
  valid-key NG checks, nested entries, decompression and payload validation.
- Unimplemented: recursive archives, VFS, decompression, keys, dependency graph,
  content verification, on-device benchmark. No claim of 100% completion.
