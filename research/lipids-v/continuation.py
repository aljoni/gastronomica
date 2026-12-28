"""Cold-process continuation, decline protection and malicious or incomplete input refusal."""
from pathlib import Path
import os,sys,hashlib,json,subprocess,csv
def require(ok,key):
    if not ok:raise ValueError(key)
def main():
    classes,study,work=[Path(n).resolve() for n in sys.argv[1:4]]
    work.mkdir()
    monitor=None
    if os.getenv('GASTRONOMICA_GUARD'):
        sys.path.insert(0,str(Path(os.environ['GASTRONOMICA_GUARD']).resolve().parent))
        import queue_guard
        monitor=queue_guard.Monitor('WD','external',queue_guard.estimate(1,600,600))
        require(work.stat().st_dev==monitor.dev,'mount')
    args=['java','-Xmx192m','-XX:-UsePerfData','-Djava.io.tmpdir='+str(work),'-cp',str(classes),'RunV']
    def call(cmd,bad=None):
        if monitor:monitor.check()
        p=subprocess.Popen(args+list(map(str,cmd)),stdout=subprocess.PIPE,stderr=subprocess.PIPE)
        if monitor and not bad:
            if queue_guard.oversee(p,monitor):raise RuntimeError('stopped at chunk limit')
        out,err=p.communicate(timeout=120)
        if bad:
            require(p.returncode and bad in err.decode(),err)
            return
        require(p.returncode==0,(cmd,err))
        return out.decode().strip()
    header=call(['header']).split(',')
    def decode(s):return dict(zip(header,s.split(',')))
    records={};failure=[]
    with (study/'Qualified/terminal.csv').open() as f:matrix=list(csv.DictReader(f))
    crossing=[]
    for c in matrix:
        if c['id'] not in ('fast','slow') or c['r']!='1':continue
        t=float(c['match_s']);dt=float(c['dt_s'])
        if not t.is_integer() or not (t-dt).is_integer():
            # RunV accepts integer absolute stop seconds. Recover the bracket directly for integer dt.
            continue
        lo,hi=[decode(call(['run',c['id'],1,c['dt_s'],int(s)])) for s in (t-dt,t)]
        require(float(lo['centre_C'])<70<=float(hi['centre_C']),'bracket')
        crossing.append({'earlier_C':float(lo['centre_C']),**hi})
    for name in ['fast','slow','blocked','watersealed','oilsealed','cap']:
        previous=None;chain=[]
        for stop in ([600*i for i in range(1,19)] if name=='blocked' else [5392,9000,10800]):
            dest=work/(name+'-'+str(stop)+'.bin')
            cmd=['resume',previous] if previous else ['run',name,1,4]
            row=call(cmd+[stop,dest])
            raw=dest.read_bytes()
            require(hashlib.sha256(raw[:-32]).digest()==raw[-32:],dest)
            chain.append([stop,hashlib.sha256(raw).hexdigest()])
            previous=dest
        ref=study/'Six'/(name+'.bin')
        require(previous.read_bytes()==ref.read_bytes(),name)
        records[name]=chain
    part=work/'fast-5392.bin';data=part.read_bytes()
    for label,blob,why in [('truncated',data[:-3],'digest'),('changed',data[:100]+bytes([data[100]^2])+data[101:],'digest')]:
        dest=work/(label+'.bin');dest.write_bytes(blob)
        call(['resume',dest,9000],why);failure.append(label)
    for stop in [120,5393,10804]:
        call(['resume',part,stop],'off grid or rewind');failure.append(stop)
    call(['resume',part,5400,part],'FileAlreadyExistsException')
    require(part.read_bytes()==data,'overwritten')
    call(['run','fast',3,60,60],'thermal step');failure.append('unsafe thermal step')
    call(['run','unknown',1,4,60],'unsupported');failure.append('unknown model input')
    failure.append('overwrite')
    with (work/'receipt.json').open('x') as f:json.dump(dict(confirmed=records,rejected=failure,crossings=crossing),f,indent=1,sort_keys=True)
    print('PASS',len(records),'bitwise terminal matches',sum(map(len,records.values())),'checkpoints',len(crossing),'brackets',len(failure),'rejections')
if __name__=='__main__':main()
