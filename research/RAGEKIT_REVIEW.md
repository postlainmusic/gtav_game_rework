# ragekit compatibility investigation | 2026-12-04

Source: https://github.com/RatPrez/ragekit
Files inspected: LICENSE, README.md, CMakeLists.txt, docs/archives.md, include/ragekit/rpf.h.

## Verified upstream capabilities
- C++20 library, version 0.3.1 in inspected CMake file.
- MIT licensed, copyright notice must be preserved.
- RPF7 archive tree reading, nested archives, and resource file metadata.
- Offers Rpf::open(path) and Rpf::open_memory(Bytes,name). Supports open, AES and NG archive types, but encrypted retail GTA V archives need licensed key material from the user's own copy.
- Supports bounded read_stored(entry, offset, length) once an archive has been opened.
- CMake contains options to disable CLI, tests, examples and rendering when embedded as library.

## Android-specific blockers / design decision
- SAF returns content:// URIs and read-only file descriptors, not guaranteed filesystem paths.
- Rpf::open(path) assumes filesystem access; Rpf::open_memory needs the archive in memory. Neither is acceptable for a 1-2 GB Android archive on an 8 GB device.
- Create an adapter for random-access seekable file descriptors (pread-based) or an upstream contribution allowing caller-provided range reads. Detect non-seekable document providers and refuse full-archive RAM loading.
- Before decoding archive entries, inspect the actual androida.rpf magic/version/encryption descriptor. Android-specific filenames do not prove RPF7 compatibility.
- Keep first pass metadata-only and no-key; do not implement DRM or authorization bypass. Preserve provenance and upstream license notices.

## Evidence gate
Do not mark ragekit integration completed until:
1. Android NDK or host build succeeds.
2. Synthetic RPF fixture parse succeeds.
3. A user-owned android*.rpf confirms RPF7 metadata compatibility, with no copyrighted payload uploaded.
4. Bounded-memory run is tested on KL7.
