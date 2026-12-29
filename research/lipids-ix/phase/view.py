"""Generate a self-contained, read-only instrument from actual exported records."""
from pathlib import Path
import csv,json,sys
src,dst=map(Path,sys.argv[1:])
def read(name):
    with (src/(name+'.csv')).open() as f:return list(csv.DictReader(f))
b=[r for r in read('bath') if r['case'] in ('history','fast','suppressed','no_lag')]
v=json.dumps([b,read('clamps')],separators=(',',':'),allow_nan=False).replace('<',r'\u003c')
with dst.open('x',encoding='utf8') as out:
    out.write(Path(__file__).with_name('viewer.in').read_text().replace('@@DATA@@',v))
