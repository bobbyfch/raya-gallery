#!/usr/bin/env python3
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
import zipfile

spec = importlib.util.spec_from_file_location("collector",Path(__file__).with_name("collect-runtime-license-notices.py"))
c = importlib.util.module_from_spec(spec);spec.loader.exec_module(c)

def archive(entries):
    b=io.BytesIO()
    with zipfile.ZipFile(b,"w") as z:
        for k,v in entries.items(): z.writestr(k,v)
    return b.getvalue()

class Evidence(unittest.TestCase):
    def test_nested_texts_and_exact_gate(self):
        with tempfile.TemporaryDirectory() as t:
            p=Path(t)
            a=p/"example.aar"
            a.write_bytes(archive({"classes.jar":archive({"META-INF/LICENSE.txt":"license","NOTICE":"notice"}),
                "libs/dep.jar":archive({"../LICENSE.txt":"license"}),"META-INF/NOTICE":"root"}))
            pom=p/"example.pom"
            pom.write_text('<project xmlns="http://maven.apache.org/POM/4.0.0"><licenses><license><name>Apache-2.0</name></license></licenses><parent><groupId>g</groupId><artifactId>p</artifactId><version>1</version></parent></project>')
            j=p/"input.json";j.write_text(json.dumps({"variant":"release","artifacts":[{"coordinate":"g:a:1","artifact":str(a),"pom":str(pom)}]}))
            report=c.collect(j,p/"result")
            r=report["artifacts"][0]
            self.assertEqual(report["status"],"unreviewed")
            self.assertEqual(len(r["notices"]),4)
            self.assertEqual(len(list((p/"result/texts").glob("*.txt"))),3)
            self.assertEqual(r["pom"]["parent"]["artifactId"],"p")
            lock={"artifacts":[{"coordinate":r["coordinate"],"artifact_name":r["artifact_name"],"artifact_sha256":r["artifact_sha256"],
                "pom_sha256":r["pom"]["sha256"],"notice_hashes":[[n["entry"],n["sha256"]] for n in r["notices"]],
                "review":"approved","license":"Apache-2.0","provenance":"synthetic fixture"}]}
            c.gate(report,lock)
            lock["artifacts"][0]["notice_hashes"].pop()
            with self.assertRaises(ValueError):c.gate(report,lock)
            with self.assertRaises(ValueError):c.gate(report,{"artifacts":[]})
    def test_exact_duplicates_and_conflicting_artifact_variants(self):
        with tempfile.TemporaryDirectory() as t:
            p=Path(t)
            for parent in ('a','b','c'):
                (p/parent).mkdir()
            a=p/'a'/'same.jar'; b=p/'b'/'same.jar'; d=p/'c'/'same.jar'
            a.write_bytes(archive({'LICENSE':'a'}));b.write_bytes(a.read_bytes())
            d.write_bytes(archive({'LICENSE':'b'}))
            j=p/'input.json'
            def row(file, **extra):
                return {'coordinate':'g:a:1','artifact':str(file),**extra}
            j.write_text(json.dumps({'variant':'release','artifacts':[row(a),row(b),row(d)]}))
            report=c.collect(j,p/'result')
            self.assertEqual(report['resolved_input_count'],3)
            self.assertEqual(report['exact_duplicate_count'],1)
            self.assertEqual(len(report['artifacts']),2)
            self.assertEqual(len({c.artifact_key(r) for r in report['artifacts']}),2)
            lock={'artifacts':[{'coordinate':r['coordinate'],'artifact_name':r['artifact_name'],
                'artifact_sha256':r['artifact_sha256'],'pom_sha256':None,
                'notice_hashes':[[n['entry'],n['sha256']] for n in r['notices']],
                'review':'approved','license':'fixture','provenance':'fixture'} for r in report['artifacts']]}
            c.gate(report,lock)
            with self.assertRaises(ValueError):c.gate(report,{'artifacts':lock['artifacts'][:1]})
            with self.assertRaises(ValueError):c.gate(report,{'artifacts':lock['artifacts']+[lock['artifacts'][0]]})
            with self.assertRaises(ValueError):c.gate({**report,'artifacts':report['artifacts']+[report['artifacts'][0]]},lock)
            pom=p/'different.pom';pom.write_text('<project><licenses><license><name>x</name></license></licenses></project>')
            j.write_text(json.dumps({'variant':'release','artifacts':[row(a),row(b,pom=str(pom))]}))
            with self.assertRaisesRegex(ValueError,'Conflicting evidence'):c.collect(j,p/'conflicting-pom')

    def test_absent_metadata_and_nested_limit(self):
        with tempfile.TemporaryDirectory() as t:
            p=Path(t); a=p/"x.jar"
            a.write_bytes(archive({"LICENSE":"text"}))
            j=p/"input.json";j.write_text(json.dumps({"variant":"release","artifacts":[{"coordinate":"x:y:1","artifact":str(a),"pom_error":"not found"}]}))
            r=c.collect(j,p/"result")["artifacts"][0]
            self.assertIsNone(r["pom"]);self.assertEqual(r["review"],"manual-review-required")
            texts=p/"texts";texts.mkdir()
            with self.assertRaises(ValueError):c.scan(io.BytesIO(archive({"a.jar":archive({"b.jar":archive({"c.jar":archive({"LICENSE":"x"})})})})),texts)

if __name__=="__main__":unittest.main()
