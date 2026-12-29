"""Matched physical blocks on two independent Column solutions."""
import argparse
import json
from pathlib import Path
import sys

import numpy as np

sys.path.insert(0,str(Path(__file__).resolve().parent))
from restrict import Mesh, Tree, decode, require, CP


def blocks(mesh,fine,cells):
    """Independent direct pooling into mesh cells (Morton order)."""
    group = fine.count//mesh.count
    require(mesh.n<=fine.n and group*mesh.count==fine.count,'incompatible grids')
    a,b,t = cells.T
    merged = np.column_stack((fine.kg*a,fine.kg*b,
                              (fine.cm+fine.kg*CP*(a+b))*(t-30))).reshape(mesh.count,group,3).sum(axis=1)
    return merged


def distance(mesh,ref,other):
    tv = .5*np.sum(np.abs(ref[:,:2]-other[:,:2]),axis=0)/ref[:,:2].sum(axis=0)
    cr = mesh.cm+CP*ref[:,:2].sum(axis=1)
    co = mesh.cm+CP*other[:,:2].sum(axis=1)
    rms = np.sqrt(np.average((ref[:,2]/cr-other[:,2]/co)**2,weights=cr))
    return np.array([*tv,rms])


def compare(low,high):
    a,b = Mesh(16),Mesh(32)
    scores = {'uniform_16_vs_32':[], 'restricted_32_target_vs_32':[], 'restricted_32_target_vs_16':[]}
    for t in range(33):
        x = a.read(low/f'{t}.f64')
        y = b.read(high/f'{t}.f64')
        sm = blocks(a,a,x)
        big = blocks(a,b,y)
        tree = Tree(b,y)
        leaves = tree.leaves('target')
        compact = blocks(a,b,decode(b,tree.pack(leaves))[0])
        for val in (sm,compact):
            require(np.allclose(val[:,:2].sum(axis=0),big[:,:2].sum(axis=0),atol=1e-16,rtol=1e-11),'lost origin')
        scores['uniform_16_vs_32'].append(distance(a,big,sm))
        scores['restricted_32_target_vs_32'].append(distance(a,big,compact))
        scores['restricted_32_target_vs_16'].append(distance(a,sm,compact))
    result = {'columns':['TV_A','TV_B','capacity_weighted_RMS_K']}
    for k,v in scores.items():
        require(np.max(v[0])<1e-12,'unequal initial conditions')
        result[k] = dict(mean=np.mean(v,axis=0).tolist(),peak=np.max(v,axis=0).tolist(),last=v[-1].tolist())
    return result


if __name__=='__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('low',type=Path)
    cli.add_argument('high',type=Path)
    args = cli.parse_args()
    print(json.dumps(compare(args.low,args.high),indent=2,allow_nan=False))
