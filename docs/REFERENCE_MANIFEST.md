# Independent decoded-content verification

Device v0.5 computes SHA-256 and CRC32 of one eligible RPF binary sample
using bounded native streaming and Android MessageDigest.
SHA-256 alone proves no equivalence to an independent reader.

Create an independent JSONL from a separately verified GTA V reader, with
one line per item containing archive (relative path), index (RPF table index),
sha256 (64 hexadecimal digits) and decoded_bytes (nonnegative integer).

Sample line:
    {"archive":"a.rpf","index":17,"decoded_bytes":4096,"sha256":"<actual 64 hex digits>"}

Run:
    python3 tools/compare_reference.py --reference reference.jsonl --report gtav-intelligence-v05-report.json.gz

Exit codes: 0 exactly matching identity sets, decoded sizes and SHA-256;
1 incomplete or mismatching coverage; 2 invalid inputs.
No source game contents or keys are uploaded by this tool.

Limitations: the Android UI verifies one sample per invocation, v0.4
report uploads were truncated, 27 NG archives are blocked without valid
authorized keys, and resource RSC7 semantics are not decoded by this
binary-only tool. Never report whole-dataset VERIFIED merely because
the reference comparator passes on a subset.
