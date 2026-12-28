"""Reproducible terminal grid. Complete checkpoint generations are restart units."""
import os,sys,time,subprocess,hashlib,json,re,shutil
from pathlib import Path
NAMES='fast slow blocked cap base seam thin wide watersealed oilsealed wateronly oilonly nochange noaccess locked retained sealed resist unconnected doublehold transverse axial lowcontact fixedcontact fastclock slowclock early lipidfast linear permeable tight scaledpair slowscale doubleperm halfdrive stiffer tracer linearOilClosed linearWaterClosed resistOilClosed resistWaterClosed'.split()
def matrix():
    jobs=[(name,1,4) for name in NAMES]
    jobs.extend((name,1,dt) for name in ('fast','slow','tracer') for dt in (2,1,.5))
    jobs.extend((name,2,dt) for name in ('fast','tracer') for dt in (1,.5))
    jobs.extend((name,3,.5) for name in ('fast','tracer'))
    return jobs
def check(b):
    if len(b)<64 or hashlib.sha256(b[:-32]).digest()!=b[-32:]:raise ValueError('checkpoint integrity')
def main():
    classes,target=map(lambda x:Path(x).absolute(),sys.argv[1:3])
    target.mkdir();states=target/'states';states.mkdir()
    cmd=['java','-Xmx256m','-XX:-UsePerfData','-Djava.awt.headless=true','-Djava.io.tmpdir='+str(target),'-cp',str(classes),'RunV']
    guard=os.getenv('GASTRONOMICA_GUARD')
    if guard:
        sys.path.insert(0,str(Path(guard).resolve().parent))
        import queue_guard as guard
        mon=guard.Monitor('WD','external',guard.estimate(1,600,600));mon.check()
        if mon.dev!=target.stat().st_dev:raise ValueError('disk mismatch')
    def execute(args,err):
        if guard:mon.check()
        if sys.platform=='darwin':args=['/usr/bin/time','-l']+args
        p=subprocess.Popen(args,stdout=subprocess.PIPE,stderr=err)
        if guard:low=guard.oversee(p,mon)
        else:p.wait();low=False
        if p.returncode:raise ValueError('command failed '+str(args))
        return p.stdout.read().decode(),low
    header=subprocess.check_output(cmd+['header']).decode()
    with (target/'terminal.csv').open('x') as f,(target/'performance.csv').open('x') as perf:
        f.write(header);perf.write('id,r,dt_s,wall_s,max_rss_bytes,checkpoint_bytes,sha256\n')
        for name,r,dt in matrix():
            key=f'{name}-{r}-{dt}'
            dest=states/(key+'.bin');log=target/(key+'.log')
            start=time.monotonic()
            with log.open('xb') as err:
                out,low=execute(cmd+['run',name,str(r),str(dt),'10800',str(dest)],err)
            elapsed=time.monotonic()-start
            parts=re.search(r'(\d+)\s+maximum resident set size',log.read_text())
            data=dest.read_bytes();check(data)
            if len(out.split(','))!=len(header.split(',')) or not out.startswith(name+','):raise ValueError('row')
            f.write(out);f.flush()
            perf.write(f'{name},{r},{dt},{elapsed},{parts[1] if parts else ""},{len(data)},{hashlib.sha256(data).hexdigest()}\n')
            perf.flush()
            print(key,round(elapsed,3),flush=True)
            if low: raise SystemExit('stopped after checkpoint due to room')
if __name__=='__main__':main()
