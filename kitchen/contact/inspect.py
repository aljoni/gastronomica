"""Pack an audited joint study into a self-contained offline comparison viewer."""
import argparse
import csv
import json
from pathlib import Path
import runpy

HERE = Path(__file__).resolve().parent


def load(source,name):
    with (source/(name+'.csv')).open(encoding='utf-8',newline='') as stream:
        for row in csv.DictReader(stream):
            for k in row:
                if k not in ('case','law','regime'):
                    row[k]=float(row[k]) if row[k] else None
            yield row


def inspect(source,target):
    runpy.run_path(str(HERE/'compare.py'))['check'](source)
    cases,profiles,paths,pulses={},{},{},{}
    for row in load(source,'trace'):
        name=row.pop('case')
        keys=list(row)
        cases.setdefault(name,[]).append(list(row.values()))
    def instant(group,r):
        return group.setdefault(r['case'],{}).setdefault(int(r['s']),[])
    for r in load(source,'profile'):
        instant(profiles,r).append([r[k] for k in ('lift_um','air_H','rough_H','wet_H')])
    for r in load(source,'paths'):
        instant(paths,r).append([r[k] for k in ('law','H','s_WK','g_WK','l_WK','liquid_uL')])
    for r in load(source,'pulse'):
        instant(pulses,r).append([r[k] for k in ('law','steps','H','base_J','low_C','mean_C','loss_g')])
    html=(HERE/'instrument.html').read_text(encoding='utf-8')
    payload=json.dumps([keys,cases,profiles,paths,pulses],allow_nan=False,separators=(',',':'))
    with target.open('x',encoding='utf-8',newline='\n') as f:
        f.write(html.replace('/*RECORDS*/',payload.replace('<',r'\u003c')))
    print(len(cases),'cases,',sum(map(len,cases.values())),'records,',sum(map(len,profiles.values())),'profiles')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source',type=Path)
    parser.add_argument('target',type=Path)
    args=parser.parse_args()
    inspect(args.source,args.target)
