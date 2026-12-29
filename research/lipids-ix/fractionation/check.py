"""Independent enumeration of feasible split bounds and minimax error."""
import sys, math, json
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
from pilot import read,solve
from study import extract,run
p=Path(sys.argv[1])
if not __debug__:raise RuntimeError("Checks required")
y,tab,h=read(p/'raw.pdf',p/'paper.txt')
r=solve(y,tab,h)
assert r==json.loads(Path('pilot.json').read_text())
def peak(t):return max(abs(t*l+(1-t)*s-a) for a,s,l in tab)
assert abs(min(peak(i/100000) for i in range(100001))-r['best_max_error_pp'])<5e-5
assert min(h[1:])<=h[2]<h[0] and h[1]<h[0]
ref=run(p)
assert ref==json.loads(Path('reference.json').read_text())
for k,y,(fa,tag),thermal in extract(p):
    for m in (0,1,2):
        lo,hi=ref[k]['joint'][str(m)]['unrestricted']
        def good(x):
            for (l,u),(f,v),(s,w) in fa+tag:
                if abs(x*l+(1-x)*s-f)>.010000000001+m*(v+x*u+(1-x)*w):return False
            return True
        assert good(lo) and good(hi) and good((lo+hi)/2)
        assert lo==0 or not good(lo-1e-7)
        assert hi==1 or not good(hi+1e-7)
        assert ref[k]['joint'][str(m)]['pixel']
print("PASS 12 common-yield intervals, 100001-point pilot minimax, fixed references")
