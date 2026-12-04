# GTA V Intelligence Android v0.4.0

Offline, read-only SAF, no root, no INTERNET permission, no game-payload copy.

## Implementation
- Map First publishes a staged filesystem map to SQLite atomically, only after full traversal.
  An old complete map is retained if SAF enumeration or the process fails.
- RPF7 native ARM64 C++17 reader uses read-only seekable SAF descriptor plus pread.
  It validates 64-bit ranges and metadata; never copies whole RPF archives.
- v4 migration re-indexes archive tables, recording raw flags, uncompressed size,
  per-entry validation and issue counts in SQLite.
- Unknown binary flags are marked `partial_unverified`. Not reported as verified.
- NG/AES remain `encrypted_or_unsupported` without user-provided lawful keys.

## Limitations
RageKit upstream also rejects `binary flags > 1`. The 74 observed OPEN failures
cannot be declared solved merely by ignoring those bits. Native v0.4 preserves
raw fields for diagnosis and records partial validation rather than false PASS.
The native parser is metadata-only. Nested RPF, compression, decryption, RSC
payload decoding, and device-level validation are still required.

Build: Gradle 8.10.2, JDK17, SDK35, NDK 27.2.12479018, CMake 3.22.1.
Run: `gradle -p android --no-daemon --build-cache :app:assembleDebug`.
Host tests: `clang++ -std=c++17 -Wall -Wextra -Werror android/app/src/main/cpp/rpf_core.cpp android/native_tests/rpf_core_test.cpp -o /tmp/rpf_core_test && /tmp/rpf_core_test`.
