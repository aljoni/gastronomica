"""Stored references use absolute + relative tolerance. Guards inside the solver stay separate."""
import csv,json,math,sys
from pathlib import Path
here=Path(__file__).absolute().parent
out=Path(sys.argv[1])
if not __debug__:raise RuntimeError("Assertions required")
def same(a,b):
    if isinstance(a,list):
        assert len(a)==len(b)
        for u,v in zip(a,b):same(u,v)
    elif isinstance(a,dict):
        assert a.keys()==b.keys()
        for k in a:same(a[k],b[k])
    elif isinstance(a,str):assert a==b
    else:assert math.isclose(a,b,abs_tol=1e-10,rel_tol=1e-10),(a,b)
for src,dst in [('reference','check'),('challenge','challenge')]:
    same(json.loads((here/(src+'.json')).read_text()),json.loads((out/(dst+'.json')).read_text()))
def cells(folder):
    with (folder/'draws.csv').open() as f:
        h,*rows=csv.reader(f)
        return [h]+[r[:2]+list(map(float,r[2:])) for r in rows]
same(cells(here),cells(out))
print('Thermal, draw, blend and cooling reference comparisons passed.')
