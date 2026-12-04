# GTA V 64 GiB local header study | 2026-12-04

Source: user's private SAF JSON report, 182 files, 68,777,854,034 bytes. Only aggregate observations and format facts are recorded here. No game files or full private report are committed.

## Verified header fields

- 155 RPF7 files all begin with bytes `37 46 50 52`, representing `0x52504637` in little-endian.
- 128 RPF7 archives advertise encryption flag `OPEN` (0x4E45504F).
- 27 RPF7 archives advertise flag 0x0FEFFFFF (NG).
- Across all 155 RPF7 headers, the advertised archive entry count totals 19,699; advertised table+name bytes total 674,128.
- Across the 128 OPEN archives, advertised entry count totals **17,194**, table+name bytes total **586,944**.
- Largest individual OPEN or NG table declared by an archive header: **38,816 bytes**.
- No reported RPF7 header has a table-size offset exceeding reported file size, and none exceeds the reader's 8 MiB table limit.
- This validates structural feasibility only. Actual entry tables and resource data are not present in the JSON scan and have **not** been verified on device.

## v0.2 implementation

- Correct little-endian RPF7 classification and OPEN / NG / AES / NONE distinction.
- OPEN/NONE: bounded forward-only table read, root directory validation, entry name/path reconstruction, offset and size bounds validation; save entry metadata in private SQLite.
- NG/AES: record header count and encryption type, never decrypt.
- Re-uses old v0.1 SQLite file records through migration.
- Exports RPF archive and member summaries as JSON with user-controlled Save action.
- Does not extract payloads, decode resources, mount virtual filesystem, or run GTA V.

## Validation status

- The v0.2 Java header classifier and RPF7 reader logic passed synthetic archive fixture tests in a local JDK 17 check.
- The same classifier logic was run against all 155 stored RPF7 header prefixes, confirming 128 OPEN and 27 NG.
- **GitHub Android CI** has been unable to acquire a hosted runner (jobs fail before executing steps). No v0.2 APK or full Android integration test can be claimed as passed.
- On-device table parsing remains UNTESTED until the Android build succeeds and a real file scan is run.

## Licensing

RPF7 table logic is adapted from `RatPrez/ragekit` (MIT). Preserve its license and upstream attribution as recorded in `LICENSES/RAGEKIT-MIT.txt`. No external third-party source is bundled in this iteration.
