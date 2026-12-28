"""Generate the one-file offline contraction comparator from audited results."""
import argparse
import csv
import json
from pathlib import Path
import runpy

HERE = Path(__file__).resolve().parent


def inspect(source,target):
    runpy.run_path(str(HERE/'compare.py'))['check'](source)
    cases = {}
    profiles = {}
    release = {}
    with (source/'trace.csv').open(encoding='utf-8',newline='') as f:
        rows = csv.DictReader(f)
        keys = [k for k in rows.fieldnames if k not in ('case','region')]
        for row in rows:
            point = [row[k] if k=='regime' else float(row[k]) if row[k] else None for k in keys]
            cases.setdefault(row['case'],[]).append(point)
    with (source/'profiles.csv').open(encoding='utf-8',newline='') as f:
        for r in csv.DictReader(f):
            profiles.setdefault(r['case'],{}).setdefault(int(float(r['s'])),[]).append(float(r['lift_mm']))
    with (source/'adhesion.csv').open(encoding='utf-8',newline='') as f:
        for r in csv.DictReader(f):
            release.setdefault(r['case'],{}).setdefault(int(float(r['s'])),[]).append(
                [float(r[k]) for k in ('cost_Jm2','arm_mm','edge_mm','flat_fraction')])
    html = (HERE/'instrument.html').read_text(encoding='utf-8')
    payload = json.dumps([keys,cases,profiles,release],allow_nan=False,separators=(',',':'))
    with target.open('x',encoding='utf-8',newline='\n') as f:
        f.write(html.replace('/*RECORDS*/',payload.replace('<',r'\u003c')))
    print(len(cases),'cases,',sum(map(len,cases.values())),'records,',sum(map(len,profiles.values())),'profiles')


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source',type=Path)
    parser.add_argument('target',type=Path)
    args = parser.parse_args()
    inspect(args.source,args.target)
