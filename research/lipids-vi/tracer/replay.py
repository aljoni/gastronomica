"""Cold JVM instances. Wall and RSS are sent to stderr, outside reproducibility checks."""
from pathlib import Path
import csv, hashlib, math, os, re, subprocess, sys, time

classes, root = map(Path, sys.argv[1:])
guard = os.environ.get('GASTRONOMICA_GUARD')
if guard:
    sys.path.insert(0, str(Path(guard).resolve().parent))
    import queue_guard
    monitor = queue_guard.Monitor('WD','external',queue_guard.estimate(1,600,600))
    monitor.check()
    if monitor.dev != root.stat().st_dev:
        raise RuntimeError('unexpected device')

def invoke(job=(), rejected=False, main='Frozen'):
    if guard:
        monitor.check()
    args = ['java','-Xmx256m','-XX:-UsePerfData','-cp',str(classes),main, *map(str,job)]
    if sys.platform=='darwin':
        args=['/usr/bin/time','-l',*args]
    start=time.monotonic()
    proc=subprocess.Popen(args,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
    if guard and not rejected and queue_guard.oversee(proc,monitor):
        raise RuntimeError('storage stop')
    out,err=proc.communicate(timeout=900)
    if rejected:
        if proc.returncode==0 or b'unsafe outgoing fraction Infinity time 4.0' not in err:
            raise AssertionError(err)
        return 'zero-time subdivision rejected at 4 s, a dry donor has outgoing flux\n'
    if proc.returncode:
        raise RuntimeError(err.decode())
    rss=re.search(rb'(\d+)\s+maximum resident set size',err)
    print(main,job, round(time.monotonic()-start,4), rss[1].decode() if rss else 'rss unavailable',
          hashlib.sha256(out).hexdigest(), file=sys.stderr,flush=True)
    return out.decode()

jobs=[(1,1,4,0),(1,2,4,60),(1,3,4,60),(1,4,4,60),(1,3,4,600),(1,1,.5,0),
      (1,3,2,60),(2,1,.5,0),(3,1,.5,0)]
with (root/'refusal.txt').open('x') as f:
    f.write(invoke((1,4,4,0), True))
with (root/'replay.csv').open('x') as f:
    f.write(invoke())
    for job in jobs:
        f.write(invoke(job))
        f.flush()
with (root/'replay.csv').open() as f:
    data=list(csv.DictReader(f))
if len(data)!=len(jobs):
    raise AssertionError('missing case')
for row in data:
    if not all(math.isfinite(float(v)) and float(v)>=0 for v in row.values() if v):
        raise AssertionError('invalid entry')
    if row['hydraulic_r']=='1' and row['dt_s']=='4.0':
        for col in ['cup_g','centre_C','match_s']:
            if row[col]!=data[0][col]:
                raise AssertionError('changed physical run')
    if row['tracer_q']=='1' and float(row['max_V_delta_mg'])>=1e-8:
        raise AssertionError('tracer mismatch')
    for key in ['small_donor','small_limited','layer_donor']:
        if float(row[key+'_box_mg'])>float(row[key+'_base_mg']) or float(row[key+'_cup_mg'])>float(row['cup_g'])*1000:
            raise AssertionError('subset violation')

with (root/'bounds.csv').open('x') as f:
    f.write(invoke(('1,4','1,2','1,1','1,.5','2,.5','3,.5'),main='Barrier'))
with (root/'bounds.csv').open() as f:
    bounds=list(csv.DictReader(f))
if len(bounds)!=18:
    raise AssertionError('barrier runs')
for row in bounds:
    d=float(row['bound_mm'])
    if not (0<=d<=10 and float(row['gross_early_mg'])>=0 and float(row['min_mobile_m3'])>0):
        raise AssertionError('invalid bound')
    if (d<10)!=(row['conclusion']=='excluded_after_lift'):
        raise AssertionError('barrier classification')
