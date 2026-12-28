"""Independent cases. Numeric CSVs immutable, operating data separate. Use a fresh directory."""
import os,sys,csv,subprocess,time,re
from pathlib import Path
BASE="moving ramp fixed fixedRamp cap base fixedCap fixedBase seam early tracer braced hard weak rampWeak kinematic noMetric noHydraulicMetric tight sealed lowcontact axial linear restricted locked".split()
def cases():
    jobs=[(name,1,4) for name in BASE]
    jobs.extend((name,1,d) for name in ('moving','ramp') for d in (2,1,.5))
    jobs.extend((name,2,d) for name in ('moving','ramp') for d in (1,.5))
    jobs.extend((name,3,.5) for name in ('moving','ramp'))
    return jobs

def main(classes,root):
    root.mkdir()
    guard=os.getenv('GASTRONOMICA_GUARD')
    if guard:
        sys.path.insert(0,str(Path(guard).resolve().parent))
        import queue_guard as g
        monitor=g.Monitor('WD','external',g.estimate(1,600,600))
        monitor.check()
        if monitor.dev!=root.stat().st_dev:raise RuntimeError('volume')
    def one(task):
        if guard:monitor.check()
        name,r,dt=task
        key=f'{name}-{r}-{dt}'
        dest=root/(key+'.csv')
        cmd=['java','-Xmx256m','-XX:-UsePerfData','-Djava.io.tmpdir='+str(root),'-cp',str(classes),'SeriesVI',name,str(r),str(dt),str(dest)]
        if sys.platform=='darwin':cmd=['/usr/bin/time','-l']+cmd
        start=time.monotonic()
        log=root/(key+'.log')
        with log.open('xb') as f:
            p=subprocess.Popen(cmd,stdout=subprocess.DEVNULL,stderr=f)
            if guard:low=g.oversee(p,monitor)
            else:p.wait();low=False
        cost=time.monotonic()-start
        rss=re.search(r'(\d+)\s+maximum resident set size',log.read_text())
        if p.returncode:raise ValueError(key)
        if low:raise RuntimeError("storage stop")
        print(key,cost,flush=True)
        return [key,cost,rss[1] if rss else '']
    jobs=cases()
    with (root/'performance.csv').open('x',newline='') as f:
        write=csv.writer(f);write.writerow(['case','wall_s','peak_RSS_bytes'])
        for task in jobs:
            write.writerow(one(task));f.flush()
    # Unsafe large imposed contraction. Keep the last accepted observations and refusal.
    p=subprocess.run(['java','-cp',str(classes),'SeriesVI','excess','1','4',str(root/'rejected.partial')],capture_output=True)
    (root/'rejected.log').write_bytes(p.stderr)
    if not p.returncode or b'unavailable compressed volume' not in p.stderr:raise ValueError('excess refusal')
if __name__=='__main__':main(Path(sys.argv[1]).resolve(),Path(sys.argv[2]).resolve())
