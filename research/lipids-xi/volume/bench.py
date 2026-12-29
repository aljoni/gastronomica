"""Sequential launches, fresh JVM per calculation. Preserve partial and failed runs."""
from pathlib import Path
import json,sys,os,subprocess,time,shutil,platform,csv
if len(sys.argv) not in (3,4):raise SystemExit("bench.py classes fresh-directory [large]")
classes=Path(sys.argv[1]).resolve()
dest=Path(sys.argv[2]);dest.mkdir()
suite=[(16,.8,32),(24,.8,32),(32,.8,32),(16,.4,32),(16,.2,32),(16,.1,32)]
if sys.argv[3:]==['large']:suite=[(48,.8,32),(64,.8,32),(128,.8,1)]
for n,cfl,end in suite:
    name=f"n{n}_{round(100*cfl)}"
    if shutil.disk_usage(dest).free < (1<<28):raise SystemExit("Low disk before "+name)
    heap=max(256,128+(n**3*192>>20))
    print(name,"heap MiB",heap,"simulated s",end,flush=True)
    args=['java','-Xmx%dm'%heap,'-Djava.awt.headless=true','-cp',str(classes),
          'org.gastronomica.research.Column',str(n),'32','32','16','48','32',str(cfl),'-',str(end)]
    temp=dest/(name+'.part')
    with temp.open('xb') as f, (dest/(name+'.log')).open('xb') as errors:
        start=time.perf_counter()
        job=subprocess.Popen(args,stdout=f,stderr=errors)
        _,status,r=os.wait4(job.pid,0)
        job.returncode=os.waitstatus_to_exitcode(status)
        elapsed=time.perf_counter()-start
    if job.returncode:raise RuntimeError(f"Refusal at {name}, see log")
    with temp.open() as f: rows=list(csv.DictReader(f))
    if len(rows)!=end+1 or float(rows[-1]['s'])!=end:raise ValueError(name)
    temp.rename(dest/(name+'.csv'))
    info=dict(n=n,safety=cfl,seconds=end,wall=elapsed,steps=int(rows[-1]['steps']),
        rss_bytes=r.ru_maxrss*(1 if platform.system()=='Darwin' else 1024),csv_bytes=(dest/(name+'.csv')).stat().st_size)
    print(info,flush=True)
    (dest/(name+'.json')).write_text(json.dumps(info,indent=2)+'\n')
