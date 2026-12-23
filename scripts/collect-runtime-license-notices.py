#!/usr/bin/env python3
"""Extract exact license/NOTICE text evidence from resolved runtime archives."""
import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import zipfile
import xml.etree.ElementTree as ET

NOTICE_NAME = re.compile(r"^(?:license|licence|notice|copying|copyright|third[-_ .]?party(?:[-_ .]?(?:notices?|licenses?))?|dependencies|al2\.0|lgpl2\.1)(?:[._-].*)?$", re.I)
MAX_TEXT = 2 * 1024 * 1024
MAX_NESTED = 128 * 1024 * 1024


def sha(data):
    return hashlib.sha256(data).hexdigest()


def sha_file(path):
    h=hashlib.sha256()
    with path.open('rb') as f:
        for chunk in iter(lambda:f.read(1024*1024),b''):h.update(chunk)
    return h.hexdigest()


def scan(archive, texts, prefix='', depth=0):
    found=[]
    with zipfile.ZipFile(archive) as z:
        for item in sorted(z.infolist(),key=lambda i:i.filename):
            if item.is_dir():continue
            name=PurePosixPath(item.filename).name
            location=prefix+item.filename
            if NOTICE_NAME.match(name):
                if item.file_size > MAX_TEXT:
                    raise ValueError(f'Oversize notice {location}; manual review required')
                raw=z.read(item)
                # Texts are preserved byte-for-byte; no untrusted path extraction.
                digest=sha(raw)
                (texts/(digest+'.txt')).write_bytes(raw)
                found.append({'entry':location,'sha256':digest,'bytes':len(raw)})
            elif item.filename.lower().endswith(('.jar','.zip')):
                if depth >= 2: raise ValueError(f'Nested archive limit: {location}; manual review required')
                if item.file_size > MAX_NESTED:
                    raise ValueError(f'Oversize nested archive {location}; manual review required')
                found.extend(scan(io.BytesIO(z.read(item)),texts,location+'!/',depth+1))
    return found


def pom_data(path):
    if not path:return None
    raw=Path(path).read_bytes()
    if len(raw)>MAX_TEXT:raise ValueError("Oversize POM")
    root=ET.fromstring(raw)
    def val(node,tag):
        child=node.find('{*}'+tag)
        return child.text.strip() if child is not None and child.text else None
    licenses=[{'name':val(x,'name'),'url':val(x,'url')} for x in root.findall('{*}licenses/{*}license')]
    parent=root.find('{*}parent')
    scm=root.find('{*}scm')
    return {'sha256':sha(raw),'licenses':licenses,'url':val(root,'url'),
        'scm':val(scm,'url') if scm is not None else None,
        'parent':{k:val(parent,k) for k in ('groupId','artifactId','version')} if parent is not None else None}


def artifact_key(row):
    # Different bytes can occur under the same coordinate and filename (e.g. variants).
    return row['coordinate'],row['artifact_name'],row['artifact_sha256']


def collect(input_path,out):
    inp=json.loads(input_path.read_text())
    if inp.get('variant')!='release' or not inp.get('artifacts'):
        raise ValueError('Missing resolved release runtime inventory')
    out.mkdir(parents=True,exist_ok=False)
    texts=out/'texts';texts.mkdir()
    rows={}
    duplicate_count=0
    for row in inp['artifacts']:
        p=Path(row['artifact'])
        if p.suffix not in ('.aar','.jar') or not p.is_file():raise ValueError('Missing original artifact')
        evidence=scan(p,texts)
        pom=pom_data(row.get('pom'))
        record={'coordinate':row['coordinate'],'artifact_name':p.name,'artifact_sha256':sha_file(p),
                'pom':pom,'pom_error':row.get('pom_error'),'notices':evidence,
                'review':'manual-review-required'}
        key=artifact_key(record)
        if key in rows:
            if rows[key]!=record:
                raise ValueError(f'Conflicting evidence for identical runtime artifact: {key}')
            duplicate_count+=1
        else:
            rows[key]=record
    report={'variant':'release','artifacts':[rows[key] for key in sorted(rows)],
            'resolved_input_count':len(inp['artifacts']),'exact_duplicate_count':duplicate_count,
            'status':'unreviewed'}
    (out/'inventory.json').write_text(json.dumps(report,indent=2,sort_keys=True)+'\n')
    return report


def gate(report, lock):
    """Only approve an explicit human-reviewed exact graph; text presence alone is not legal approval."""
    expected={artifact_key(x):x for x in lock['artifacts']}
    actual={artifact_key(x):x for x in report['artifacts']}
    if len(expected)!=len(lock['artifacts']) or len(actual)!=len(report['artifacts']):
        raise ValueError('Duplicate review lock or inventory key')
    if expected.keys()!=actual.keys(): raise ValueError('Runtime graph changed; license review required')
    for key,row in actual.items():
        review=expected[key]
        identity=(row['artifact_sha256'],row['pom']['sha256'] if row['pom'] else None,
                  sorted((n['entry'],n['sha256']) for n in row['notices']))
        pin=(review['artifact_sha256'],review['pom_sha256'],sorted(tuple(n) for n in review['notice_hashes']))
        if identity!=pin or review.get('review')!='approved' or not review.get('license') or not review.get('provenance'):
            raise ValueError(f'Missing or stale approval: {key}')
    print('Resolved runtime artifact graph matches reviewed evidence lock.')


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('inventory',type=Path)
    p.add_argument('output',type=Path)
    p.add_argument('--review-lock',type=Path)
    args=p.parse_args()
    report=collect(args.inventory,args.output)
    print(f"Unreviewed runtime artifact evidence: {len(report['artifacts'])} artifacts; no automatic legal claim.")
    if args.review_lock: gate(report,json.loads(args.review_lock.read_text()))


if __name__=='__main__':main()
