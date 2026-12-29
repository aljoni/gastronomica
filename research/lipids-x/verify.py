"""Reference checks independent of timing or compiler-specific formatting."""
import sys,json,math,csv
from pathlib import Path
d=Path(sys.argv[1])
def check(a,b):
    if type(a)==dict and type(b)==dict and a.keys()==b.keys():
        for k in a:check(a[k],b[k])
    elif isinstance(a,(float,int)) and isinstance(b,(float,int)):
        if not math.isclose(a,b,abs_tol=2e-9,rel_tol=1e-8):raise ValueError((a,b))
    elif a!=b:raise ValueError((a,b))
for name in ('flow/observations.json','accuracy/choice.json'):
    check(json.loads(Path(name).read_text()),json.loads((d/name).read_text()))
def records(file):
    with Path(file).open() as f:
        return [{k:v if k=='policy' else float(v) for k,v in r.items()} for r in csv.DictReader(f)]
path='accuracy/accuracy.csv'
run,base=records(d/path),records(path)
if len(run)!=len(base)-5:raise ValueError('missing selection cases')
for a,b in zip(run,base):
    check(a,b)
print('PASS historical flow and reduced-work cases within stated tolerances')
