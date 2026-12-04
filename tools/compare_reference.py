#!/usr/bin/env python3
"""Offline SHA-256 comparison against an independently created GTA V JSONL reference."""
import argparse
import gzip
import json
import re
import sys
from pathlib import Path
HEX=re.compile(r"^[a-fA-F0-9]{64}$")
def load_report(path):
    with open(path,"rb") as f: compressed=f.read(2)==b"\x1f\x8b"
    opener=gzip.open if compressed else open
    with opener(path,"rt",encoding="utf-8") as f: obj=json.load(f)
    if obj.get("schema_version")!=7: raise ValueError("Expected v0.7 report with SHA-256 samples")
    records={}
    for kind,list_key,status,size_field in (
        ("binary","decoded_samples","decoded_crc32","decoded_bytes"),
        ("rsc7_pages","decoded_resource_samples","rsc7_page_stream_decoded","total_bytes")
    ):
        for item in obj.get(list_key,[]):
            key=(item["archive"],int(item["index"]),kind)
            if key in records: raise ValueError("Duplicate device sample: "+repr(key))
            if item.get("status")!=status or not HEX.fullmatch(item.get("sha256","")):
                raise ValueError("Invalid device sample: "+repr(key))
            records[key]=(item["sha256"].lower(),int(item[size_field]))
    return records
def load_reference(path):
    records={}
    with open(path,"r",encoding="utf-8") as f:
        for line_number,line in enumerate(f,1):
            if not line.strip():continue
            try:
                item=json.loads(line)
                key=(item["archive"],int(item["index"]),item.get("kind","binary"))
                checksum=item["sha256"]
                count=int(item["decoded_bytes"])
                if key in records or not HEX.fullmatch(checksum) or count<0:
                    raise ValueError("Duplicate identity or invalid checksum/size")
                records[key]=(checksum.lower(),count)
            except (ValueError,KeyError,TypeError) as e:
                raise ValueError("Invalid reference line "+str(line_number)+": "+str(e)) from e
    if not records:raise ValueError("Reference is empty")
    return records
def compare(reference,actual):
    keys=set(reference)&set(actual)
    mismatched=sorted(k for k in keys if reference[k]!=actual[k])
    missing=sorted(set(reference)-set(actual))
    unreferenced=sorted(set(actual)-set(reference))
    return {"reference_count":len(reference),"decoded_count":len(actual),
            "matched_count":len(keys)-len(mismatched),"mismatched":mismatched,
            "missing":missing,"unreferenced":unreferenced,
            "full_coverage_pass":not(mismatched or missing or unreferenced)}
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--reference",required=True)
    parser.add_argument("--report",required=True)
    args=parser.parse_args()
    try:
        result=compare(load_reference(args.reference),load_report(args.report))
        print(json.dumps(result,indent=2,ensure_ascii=False))
        return 0 if result["full_coverage_pass"] else 1
    except (OSError,ValueError,KeyError) as error:
        print("REFERENCE CHECK FAILED: "+str(error),file=sys.stderr)
        return 2
if __name__=="__main__":sys.exit(main())
