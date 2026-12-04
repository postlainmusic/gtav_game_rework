import gzip
import json
import tempfile
import unittest
from pathlib import Path
from compare_reference import compare,load_reference,load_report
DIGEST="f"*64
class ReferenceTests(unittest.TestCase):
    def test_gzip_report_and_mismatches(self):
        with tempfile.TemporaryDirectory() as td:
            root=Path(td)
            ref=root/"ref.jsonl"
            row={"archive":"x.rpf","index":8,"sha256":DIGEST,"decoded_bytes":123}
            ref.write_text(json.dumps(row)+"\n",encoding="utf-8")
            report=root/"report.json.gz"
            with gzip.open(report,"wt",encoding="utf-8") as f:
                json.dump({"schema_version":6,"decoded_samples":[dict(row,status="decoded_crc32")]},f)
            expected=load_reference(ref)
            actual=load_report(report)
            self.assertTrue(compare(expected,actual)["full_coverage_pass"])
            with gzip.open(report,"wt",encoding="utf-8") as f:
                json.dump({"schema_version":6,"decoded_samples":[dict(row,status="decoded_crc32")],
                           "decoded_resource_samples":[
                              {"archive":"x.rpf","index":9,"status":"rsc7_page_stream_decoded",
                               "sha256":DIGEST,"total_bytes":131072,"decoded_bytes":4096}]},f)
            resource={"archive":"x.rpf","index":9,"kind":"rsc7_pages",
                      "sha256":DIGEST,"decoded_bytes":131072}
            ref.write_text(json.dumps(row)+"\n"+json.dumps(resource)+"\n",encoding="utf-8")
            expected=load_reference(ref)
            actual=load_report(report)
            self.assertTrue(compare(expected,actual)["full_coverage_pass"])
            ref.write_text(json.dumps(row)+"\n",encoding="utf-8")
            expected=load_reference(ref)
            self.assertEqual(len(compare(expected,actual)["unreferenced"]),1)
            self.assertEqual(len(compare(expected,{})["missing"]),1)
            broken=dict(actual)
            broken[("x.rpf",8,"binary")]=("0"*64,123)
            self.assertEqual(len(compare(expected,broken)["mismatched"]),1)
            ref.write_text(json.dumps(row)+"\n"+json.dumps(row)+"\n")
            with self.assertRaises(ValueError):load_reference(ref)
if __name__=="__main__":unittest.main()
