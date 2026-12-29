"""One verified archive pass for the two mechanical comparisons at two sampling cadences."""
from pathlib import Path
import argparse
import json
from zipfile import ZipFile

import numpy as np
import conditioning as c
from slip import extend


def compact(r):
    idx = np.unique(np.r_[np.arange(0,len(r.t),24),r.gaps,r.gaps+1,r.boundaries])
    return c.cycles.Trace(r.specimen,r.t[idx],r.e[idx],r.y[idx],
                          np.searchsorted(idx,r.boundaries),np.searchsorted(idx,r.gaps),r.info)


def produce(archive,dest):
    c.digest(archive)
    with ZipFile(archive) as z:
        records,refusals=c.read_all(z,1)
    previous=json.loads((c.OLD/'cycles.json').read_text())
    slip=dict(source=c.NOTICE, SHA256=c.cycles.DIGEST)
    for name,stride in [('primary',24),('native',1)]:
        result=dict(source=c.NOTICE,SHA256=c.cycles.DIGEST,stride=stride,exclusions=refusals,groups={})
        slip[name]={}
        for g,values in records.items():
            rs=[compact(r) for r in values] if stride==24 else values
            prior=previous['groups'].get(g) if stride==24 else None
            p=c.analysis(rs,prior)
            result['groups'][g]=p
            v=extend(rs,p)
            slip[name][g]=v
            print(name,g,v['fit'],flush=True)
            print({k:round(float(s),4) for k,s in v['scores'].items()
                   if 'RMSE' in k or 'area21' in k or 'compression21' in k},flush=True)
        c.compare(result,json.loads((c.HERE/(name+'.json')).read_text()))
        with (dest/(name+'.json')).open('x') as f:
            json.dump(result,f,indent=2,allow_nan=False)
            f.write("\n")
    ref=c.HERE/'slip.json'
    if ref.is_file():
        c.compare(slip,json.loads(ref.read_text()))
        print('Mechanical references reproduced including all held-out unit scores.')
    with (dest/'slip.json').open('x') as f:
        json.dump(slip,f,indent=2,allow_nan=False)
        f.write('\n')


if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('archive',type=Path)
    parser.add_argument('dest',type=Path)
    args=parser.parse_args()
    args.dest.mkdir()
    produce(args.archive,args.dest)
