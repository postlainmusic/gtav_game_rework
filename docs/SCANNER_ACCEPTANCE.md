# Analyzer Android acceptance criteria

## Build / CI
- Magic header unit tests PASS.
- Android debug APK successfully assembles.
- APK uploaded as GitHub Actions artifact.
- No dangerous permissions; no INTERNET permission.

## On-device (requires user's explicit scan permission)
1. Launch APK on TECNO KL7 Android 14.
2. Select GTAV root with Android system folder picker, persist read permission.
3. Scan metadata and first 32 bytes for supported accessible files, without writing to source.
4. Cancel and re-run: previously indexed entries with stable size + mtime are skipped.
5. Export compact JSON and confirm relative paths, sizes, signature labels.
6. Report archive header signatures and I/O errors to GitHub using sanitized summary only.

## Limitations until tested
- Cannot assert real-game success from synthetic CI.
- SAF provider may deny access to certain folders or omit timestamps.
- RPF entries are not yet parsed; files are only classified.
- Completion is not proof of viable GTA V Android standalone port or 30 FPS.
