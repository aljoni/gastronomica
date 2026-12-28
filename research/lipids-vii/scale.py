"""Headless refinement fan-out. Every completed case can be recovered independently."""
import argparse,hashlib,sys,os,subprocess,time,json,shutil,tempfile,platform
from pathlib import Path
from math import isfinite,frexp
HERE=Path(__file__).resolve().parent
SOURCES=[HERE/name for name in ['Scale.java','Column.java','Crossing.java']]+[HERE.parents[1]/'engine/core/src/main/java/org/gastronomica/ConfinedColumn.java']
def digest(b):
    return hashlib.sha256(b).hexdigest()
def atomic(path,data):
    with tempfile.NamedTemporaryFile(dir=path.parent,delete=False) as f:
        f.write(data)
        f.flush()
        os.fsync(f.fileno())
    os.replace(f.name,path)
def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('root',type=Path)
    ap.add_argument('--grid',nargs='+',default=['320','640','1280','2560','5120','10240','640:.125','640:.03125','640:.015625'])
    ap.add_argument('--heap-mib',type=int,default=128)
    ap.add_argument('--method',choices=['standard','mixed','fraction'],default='standard')
    ap.add_argument('--plan',action='store_true')
    args=ap.parse_args()
    jobs=[]
    for text in args.grid:
        n,sep,x=text.partition(':')
        n=int(n)
        dt=float(x) if sep else .0625
        if n<20 or n%20 or n>2147483637 or not (isfinite(dt) and 360+dt>360 and dt<=1 and frexp(dt)[0]==.5):
            raise ValueError('use multiples of 20 layers, binary steps up to 1 s')
        jobs.append((n,dt))
    footprint=max(16*1024**2+n*1024 for n,dt in jobs)
    print('Jobs',len(jobs),'estimated heap allowance B',footprint,'selected maximum MiB',args.heap_mib,
          'layer steps',sum(n*int(160/dt) for n,dt in jobs),'budget B',4*1024**2+8192*len(jobs),flush=True)
    if args.plan:return
    if footprint>args.heap_mib*1024**2:raise ValueError('insufficient heap allowance')
    root=args.root.resolve()
    if not root.exists():root.mkdir()
    code=digest(b''.join(p.read_bytes() for p in SOURCES+[Path(__file__)]))
    meta=json.dumps([code,jobs,args.heap_mib,args.method],separators=(',',':')).encode()
    ticket=root/'plan.json'
    if not ticket.exists():
        if any(root.iterdir()):raise ValueError('output must be new or a matching prior queue')
        atomic(ticket,meta)
    if ticket.read_bytes()!=meta:raise ValueError('different source, grid or heap')
    device=root.stat().st_dev
    def check():
        if root.stat().st_dev!=device or shutil.disk_usage(root).free<4*1024**2+len(jobs)*8192:
            raise RuntimeError('insufficient storage or change of volume')
    check()
    with tempfile.TemporaryDirectory(dir=root) as tmp:
        subprocess.run(['javac','--release','21','-encoding','UTF-8','-d',tmp,*map(str,SOURCES)],check=True)
        for n,dt in jobs:
            check()
            file=root/f'{n}-{dt}.json'
            if file.exists():
                prior=json.loads(file.read_bytes())
                if prior['case']!=[n,dt] or prior['digest']!=digest(meta+prior['result'].encode()):
                    raise RuntimeError('invalid saved result')
                print('verified prior',file.name)
                continue
            cmd=['java','-XX:-UsePerfData',f'-Xmx{args.heap_mib}m','-cp',tmp,'Scale',str(n),str(dt),args.method]
            start=time.perf_counter()
            with tempfile.TemporaryFile(dir=tmp) as result:
                p=subprocess.Popen(cmd,stdout=result,stderr=subprocess.STDOUT)
                if hasattr(os,'wait4'):
                    _,status,ru=os.wait4(p.pid,0)
                    p.returncode=os.waitstatus_to_exitcode(status)
                    rss=ru.ru_maxrss
                else:
                    p.wait()
                    rss=None
                elapsed=time.perf_counter()-start
                result.seek(0)
                record=result.read().decode().strip()
            if p.returncode not in (0,5) or (p.returncode==5 and not record.startswith('refused:')):
                raise RuntimeError(record)
            check()
            data=dict(case=[n,dt],result=record,digest=digest(meta+record.encode()),wall_s=elapsed,
                      rss=rss,rss_platform=platform.system())
            atomic(file,json.dumps(data,sort_keys=True,indent=2).encode())
            print(n,dt,'wall',round(elapsed,4),'rss',rss,record,flush=True)
if __name__=='__main__':main()
