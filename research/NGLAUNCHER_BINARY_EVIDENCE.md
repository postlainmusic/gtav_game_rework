# NGLauncher 1.0.17 static ZIP/ELF evidence | 2026-12-04

Source: user-provided local APK (not committed to GitHub).
Direct ZIP inspection confirmed arm64 shared library uncompressed sizes:
libgtav.so 70,967,128 bytes; libngtr.so 908,072;
libfzvulkan.so 339,512; libhook_impl.so 251,440;
libfile_redirect_hook.so 4,184; libgsl_alloc_hook.so 4,496;
libmain_hook.so 4,400.
Direct byte searches verified: libgtav.so contains fiPackfile,
GetEncryptionKey, rijndael_ecb_decrypt, ResourcePlacementThread;
libfzvulkan.so contains adrenotools_open_libvulkan and libvulkan.so.

These are static byte-string findings, not runtime execution traces.
Interpretation: the APK includes ARM64 runtime and RAGE-related components.
Unverified: exact call graphs, keys, NG success, gameplay, KL7 compatibility.
No NGLauncher binary or proprietary code was incorporated.
