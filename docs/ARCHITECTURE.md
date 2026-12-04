# GTA V Rework Engine: actual code boundaries

Read-only Android SAF filesystem -> atomically published inventory ->
native pread RPF7 inspect -> bounded nested archive reader ->
SQLite metadata -> on-device native raw-DEFLATE/plain decoding
-> SHA-256 + CRC32 binary/RSC7 resource samples -> compressed JSON report ->
independent offline reference manifest comparison.

Currently native: rpf_core.cpp, stream_core.cpp, resource_core.cpp,
graphics_probe.cpp and rpf_jni.cpp.
Currently Android: ArchiveIndex, Catalog, TreeScanner and MainActivity.
Current independent verifier: tools/compare_reference.py.

The Android product is still a DATA TOOL, not a game runtime.
RSC7 page inflation is implemented, but typed YTD/YDR resource parsing is not.
Vulkan capability probing is implemented, but no swapchain, graphics renderer,
audio engine, async streaming scheduler, world engine, physics/animation/script/
gameplay runtime or measured 30 FPS demonstration has been delivered.

Proposed boundaries must be implemented as working vertical slices,
not placeholder modules: Foundation -> Data -> Resources -> Streaming
-> Graphics -> World/Gameplay, with standalone host and device gates.

Safety and license:
- User game files remain read-only and local. No root, no game uploads.
- NG and AES require valid authorized keys, never hardcode them.
- CodeWalker source states educational purposes only; not a blanket
  permissive license to bundle. OpenIV is proprietary.
- RageKit is MIT licensed; check each dependency before copying.
- Do not claim Vulkan 1.3 compatibility from spoofed version strings.
