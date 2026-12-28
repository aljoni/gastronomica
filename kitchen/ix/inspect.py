"""Generate the offline time inspector using only verified Phase IX observations."""
import argparse
import csv
import json
import math
from pathlib import Path
import runpy
check=runpy.run_path(str(Path(__file__).with_name("compare.py")))["check"]

def generate(source,target):
    check(source)
    with (source/'trace.csv').open(encoding='utf8',newline='') as f:
        rows=csv.DictReader(f)
        keys=rows.fieldnames[1:]
        data={}
        for row in rows:
            case=row['case']
            assert case.replace('_','').isalpha() and case.isascii()
            values=[float(row[key]) for key in keys]
            assert all(map(math.isfinite,values))
            points=data.setdefault(case,[])
            assert not points or points[-1][0]<values[0]
            points.append(values)
    assert all(len(series)==201 for series in data.values())
    payload=json.dumps([keys,data],allow_nan=False,separators=(',',':'))
    html=Path(__file__).with_name('instrument.html').read_text(encoding='utf8')
    assert html.count('/*RECORDS*/')==1
    with target.open('x',encoding='utf8',newline='\n') as out:
        out.write(html.replace('/*RECORDS*/',payload))
    print('Wrote',len(data),'traces of 201 observations')

if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('source',type=Path)
    args.add_argument('target',type=Path)
    parsed=args.parse_args()
    generate(parsed.source,parsed.target)
