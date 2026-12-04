# Map First, Analyze Second

The user-directed contract is **full logical map before content analysis**.

## Phase 1: Whole-game logical map

- Walk every SAF folder from the selected tree root, recording relative path, parent path, provider document ID, MIME, byte size, mtime and generation.
- Store map as durable local SQLite rows. Traversal must finish without cancellation/query errors before analysis starts.
- Reconcile deleted paths only after a complete mapping pass. Preserve the last good file/header/RPF cache on interrupted runs.
- Avoid all payload streams during mapping. For performance, reuse cached header/archive data in phase 2 if size and mtime match.

## Phase 2: Read from map

- Iterate the saved `map_nodes` ordered by path and open each file by its provider document ID.
- Inspect only 32-byte headers and bounded RPF7 OPEN directory/name tables as needed.
- Persist per-file errors, archive entries and relative-to-archive offsets. Never claim NG/AES contents have been decoded.
- The Android provider does NOT yield physical flash extents or LBAs. Do not conflate SAF document identifiers and relative paths with physical offsets.
- Future third stage may index nested RPF members by bounded seekable archive ranges after safety and correctness tests.

## Acceptance criteria

- Scanning shows phase 1 then phase 2. No RPF read before map completion.
- A cancelled or failed enumeration prevents phase 2 and prevents destructive pruning.
- A full map lists folders as well as files and is locally persisted.
- Deleted files disappear from `files`, `rpf_archives`, `rpf_entries` after a successful mapping pass.
- All 128 known OPEN roots and 27 NG roots should be accounted for by either index success or an explicit scan error, never silent omission.
- Minimal RAM overhead regardless of the 64GiB source dataset.
