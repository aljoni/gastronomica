"""Create one portable, fully offline trace comparator from verified CSV files."""
from pathlib import Path
import argparse, csv, json, math, runpy
here=Path(__file__).resolve().parent
check=runpy.run_path(str(here/'compare.py'))['check']
def inspect(source,target):
    check(source)
    data={}
    with (source/'trace.csv').open(encoding='utf-8',newline='') as f:
        rows=csv.DictReader(f)
        keys=[k for k in rows.fieldnames if k not in ('case','region','law')]
        for row in rows:
            name=row['case']
            assert name.replace('_','').isalnum() and name.isascii()
            point=[float(row[k]) if row[k] else None for k in keys]
            assert all(v is None or math.isfinite(v) for v in point)
            data.setdefault(name,[]).append(point)
    html=(here/'instrument.html').read_text(encoding='utf-8')
    payload=json.dumps([keys,data],allow_nan=False,separators=(',',':'))
    assert html.count('/*RECORDS*/')==1
    with target.open('x',encoding='utf-8',newline='\n') as f:
        f.write(html.replace('/*RECORDS*/',payload))
    print(len(data),'cases and',sum(map(len,data.values())),'trace records')
if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source',type=Path)
    parser.add_argument('target',type=Path)
    args=parser.parse_args()
    inspect(args.source,args.target)
