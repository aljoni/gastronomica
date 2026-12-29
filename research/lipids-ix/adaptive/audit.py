"""Uniform and adaptive reversal controls. Only the Python standard library."""
import csv
from fractions import Fraction as F
from functools import lru_cache
from pathlib import Path
import hashlib
import json
import math
import platform
import resource
import shutil
import os
import subprocess
import sys
import time

if not __debug__:
    raise RuntimeError("run without -O")
D = Path(sys.argv[1]).resolve()
EXE = D / 'Conveyor'
M = 512
TOTALS = [80,48,384]
S = math.fsum
END = ('min_active max_active updates remap_visits splits merges partition mass_mg heat_J '
       'remap_mg remap_J projection_mg phase_drift_mg guards').split()
FIELDS = 'A_mg B_mg C_mg heat_J liquid_mg A_liquid_mg B_liquid_mg C_liquid_mg temperature_K'.split()

def close(x,y,eps):
    if not abs(x-y)<=eps:
        raise AssertionError((x,y,eps))

def f(h):
    if h<=14: return 0
    if h>=46: return 1
    return (h-14)/32

@lru_cache(None)
def exact(dose,at,offset):
    """Bin integrals in material coordinates. at is distance heated, offset is position."""
    a,b = F(1,2),F(5,8)
    split = {F(0),F(1),a-at,b-at,a,b}
    for h in [14,46]:
        if dose:
            w = F(h-6,dose)
            if w<min(at,b-a):
                split.update([a-at+w,b-w])
    for i in [11,21,33,39]:
        split.add(F(i,64))
    split.update((F(i,64)-offset)%1 for i in range(64))
    bins=[[F(0)]*9 for _ in range(64)]
    # Midpoint is exact per linear piece. Rational accumulation, then round once.
    for x,y in zip(sorted(split),sorted(split)[1:]):
        m = (x+y)/2
        h = 6+dose*max(0,min(m+at,b)-max(m,a))
        tag = 0 if 11<=64*m<21 else 1 if 33<=64*m<39 else 2
        j = int(((m+offset)%1)*64)
        dm = (y-x)*M
        melt = f(h)
        bins[j][tag]+=dm
        bins[j][tag+5]+=dm*melt
        bins[j][3]+=dm*h/1000
        bins[j][4]+=dm*melt
        bins[j][8]+=(10+(h-20*melt)/2)*(y-x)*64
    return [[float(x) for x in row] for row in bins]

def geometry(i,r,dose):
    return exact(dose,F(3*min(i,r),8*r),F(3*min(i,2*r-i),8*r))

def summary(rows):
    return [S(v)/64 if j==8 else S(v) for j,v in enumerate(zip(*rows))]

def read(file):
    frames=[]
    with file.open() as fp:
        for line in csv.reader(fp):
            if line[0]=='frame':
                _,t,n,w,*layout=line
                frames.append((int(t),int(n),float(w),list(map(int,layout)),[]))
            elif line[0]=='bin':
                assert int(line[1])==frames[-1][0] and int(line[2])==len(frames[-1][-1])
                row=list(map(float,line[3:]))
                assert len(row)==9 and min(row)>=0 and all(math.isfinite(u) for u in row)
                close(S(row[:3]),8,1e-10)
                close(S(row[5:8]),row[4],1e-10)
                close((row[8]-10)*16+20*row[4],row[3]*1000,1e-9)
                frames[-1][-1].append(row)
            elif line[0]=='peak':
                peak=list(map(float,line[1:]))
            elif line[0]=='end':
                assert len(line)==len(END)+1
                stats={name:(int(v) if i<6 or name=='guards' else float(v)) for i,(name,v) in enumerate(zip(END,line[1:]))}
            else: raise ValueError('unexpected record')
    return frames,peak,stats

def pc_check(n,k,carry,frames,heat):
    """Separate fully discrete reconstruction with two circular shifts and a truncated-square primitive."""
    values=[]
    s=F(3,8*k)
    def B(x):
        return S_q(x-F(1,2))-S_q(x-F(5,8))-S_q(x-F(1,2)-s)+S_q(x-F(5,8)-s)
    def S_q(x): return max(0,x)**2/2
    gains=[float(n*heat*(B(F(i+1,n))-B(F(i,n)))) for i in range(n)]
    for i in range(n):
        z=int(11*n<=64*i<21*n)
        w=int(33*n<=64*i<39*n)
        values.append([z,w,1-z-w,6.,0.,0.,0.])
    gap=0
    for it in range(2*k+1):
        if it==k and carry:
            values=[[v[j]*(1-f(v[3])) for j in range(3)]+[v[3]-20*f(v[3])]+
                    [v[j]*f(v[3]) for j in range(3)] for v in values]
        if it%(2*k//(len(frames)-1))==0:
            test=[[0.]*9 for _ in range(64)]
            for i,v in enumerate(values):
                row=test[64*i//n]
                m=M/n
                h=v[3]+20*S(v[4:])
                p=S(v[4:]) if it>=k and carry else f(h)
                for j in range(3):
                    row[j]+=(v[j]+v[j+4])*m
                    row[j+5]+=(v[j+4] if it>=k and carry else v[j]*f(h))*m
                row[3]+=h*m*.001
                row[4]+=p*m
                row[8]+=(10+(h-20*p)/2)*64/n
            index=it*(len(frames)-1)//(2*k)
            gap=max(gap,max(abs(a-b) for u,v in zip(test,frames[index][-1]) for a,b in zip(u,v)))
        if it==2*k:break
        jump=s*n if it<k else -s*n
        d=math.floor(jump); w=float(jump-d)
        values=[[p*(1-w)+q*w for p,q in zip(values[(i-d)%n],values[(i-d-1)%n])] for i in range(n)]
        if it<k:
            for v,q in zip(values,gains):v[3]+=q
    assert gap<1e-10,gap
    return gap

def invoke(args,file):
    start=time.perf_counter()
    with file.open('xb') as f:
        cmd=[str(EXE)]+list(map(str,args))
        p=subprocess.Popen(cmd,stdout=f,stderr=subprocess.PIPE)
        _,status,data=os.wait4(p.pid,0)
        p.returncode=os.waitstatus_to_exitcode(status)
        error=p.stderr.read().decode()
        p.stderr.close()
    elapsed=time.perf_counter()-start
    if p.returncode!=0: raise RuntimeError((cmd,error))
    return elapsed,data.ru_maxrss

rows={}
timings=[]
pc_gap=0
def trial(mode='uniform',method='linear',n=512,k=320,r=32,project=0,heat=384,path='carry'):
    global pc_gap
    args=(mode,method,n,k,r,project,heat,path)
    key='_'.join(map(str,args))
    if key in rows:return rows[key]
    file=D/(key+'.csv')
    elapsed,rss=invoke(args,file)
    timings.append([key,elapsed,rss,'bytes' if platform.system()=='Darwin' else 'KiB' if platform.system()=='Linux' else 'native'])
    frames,peak,stats=read(file)
    assert len(frames)==2*r+1
    assert stats['partition']<=1e-11 and stats['mass_mg']<=5.12e-10 and stats['heat_J']<=2e-11
    assert stats['remap_mg']<=1e-10 and stats['remap_J']<=1e-12
    assert stats['phase_drift_mg']<=5.12e-10
    assert sum(frame[1]*(k//r) for frame in frames[:-1])==stats['updates']
    worst=0;liquid_loss=0;gap=0
    for i,(step,cells,sensor,pitch,bins) in enumerate(frames):
        assert step==i*k//r and len(bins)==len(pitch)==64 and cells==sum(n//(64*v) for v in pitch)
        assert sensor>=0
        expected=geometry(i,r,heat)
        vals=summary(bins)
        for a,b in zip(vals,TOTALS):close(a,b,5.12e-10)
        close(vals[3],.512*(6+heat*3/64*min(i,r)/r),2e-11)
        gap=max(gap,sensor)
        if i>=r:
            worst=max(worst,max(abs(vals[j]-peak[j]) for j in (5,6,7)))
            liquid_loss=max(liquid_loss,abs(vals[4]-peak[4]))
        if i==2*r:
            err={name:S(abs(u[j]-v[j]) for u,v in zip(bins,expected))/(64 if j==8 else 1)
                 for j,name in enumerate(FIELDS)}
    if path!='equilibrate':assert worst<5.12e-10 and liquid_loss<5.12e-10
    if mode=='uniform' and method=='pc' and n==512 and k==320 and not project:
        pc_gap=max(pc_gap,pc_check(n,k,path=='carry',frames,heat))
    data=dict(case=key,**stats,**{'L1_'+key:v for key,v in err.items()},A_probe_mg=frames[-1][2],
              A_probe_peak_mg=gap,peak_A_liquid_mg=peak[5],final_A_liquid_mg=vals[5],
              worst_phase_change_mg=worst,worst_total_liquid_change_mg=liquid_loss)
    rows[key]=data
    return data

def save(file,values):
    with (D/file).open('x',newline='') as fp:
        w=csv.writer(fp,lineterminator='\n')
        w.writerows(values)

def main():
    assert shutil.disk_usage(D).free>128*1024**2
    for mode in ['uniform','joint']:
        for method in ['pc','linear']:
            for n in (512,1024,2048,4096,8192,16384):
                trial(mode,method,n)
    for method in ['pc','linear']:
        for k in (64,96,128,160,192,224,256,320,384,512,640,1280):
            trial(method=method,n=1024,k=k)
    for mode in ('one','heat','tags','joint'):
        q=trial(mode,n=4096)
        work=math.ceil(q['updates']/(640*64))*64
        trial(n=work)
        trial(mode,n=4096,r=4)
    for n in (512,1024):
        for project in (0,1):
            for path in ('carry','equilibrate'):
                trial(n=n,path=path,project=project)
    for path in ('carry','equilibrate'):
        trial(n=512,method='pc',path=path)
        trial(n=512,heat=240,path=path)
        trial(n=512,heat=0,path=path)
    for n in (65536,262144,393216):
        trial('joint',n=n,k=640)
    for n in (512,1024,2048,4096,8192,16384):
        for mode in ('uniform','joint'):
            trial(mode,n=n,path='nested')
    trial(n=512,path='nested',project=1)
    trial(n=1024,k=384,path='nested')
    # Fresh-process repeat and input refusals.
    original='joint_linear_4096_320_32_0_384_carry'
    invoke(original.split('_'),D/'repeat.csv')
    digest=hashlib.sha256((D/'repeat.csv').read_bytes()).hexdigest()
    assert digest==hashlib.sha256((D/(original+'.csv')).read_bytes()).hexdigest()
    for i,v in enumerate(['unknown','spline','511','0','3','2','401','recreate']):
        args=original.split('_')
        args[i]=v
        p=subprocess.run([str(EXE),*args],capture_output=True)
        assert p.returncode==2 and p.stderr.startswith(b'Refused')
    assert rows['uniform_pc_1024_96_32_0_384_carry']['L1_A_mg']==0
    assert rows['uniform_linear_512_320_32_0_384_equilibrate']['worst_phase_change_mg']>.7
    assert rows[original]['splits']>0 and rows[original]['merges']>0
    assert rows['uniform_linear_512_320_32_0_0_carry']['L1_liquid_mg']==0
    assert rows['uniform_linear_512_320_32_1_384_equilibrate']['projection_mg']>.6
    assert rows['uniform_linear_512_320_32_1_384_nested']['projection_mg']<1e-10
    assert rows['uniform_linear_1024_320_32_0_384_nested']['L1_liquid_mg']<.04
    assert rows['uniform_linear_1024_320_32_0_384_carry']['L1_liquid_mg']>.6
    assert rows['joint_linear_393216_640_32_0_384_carry']['L1_A_mg']<.006
    assert rows['one_linear_4096_320_32_0_384_carry']['L1_B_mg']>12
    assert rows[original]['L1_B_mg']<1.2
    save('summary.csv',[list(next(iter(rows.values())).keys())]+[list(row.values()) for row in rows.values()])
    save('timing.csv',[['case','seconds','rss','units']]+timings)
    ref=Path(__file__).with_name('summary.csv')
    with ref.open() as f1,(D/'summary.csv').open() as f2:
        truth=list(csv.DictReader(f1))
        actual=list(csv.DictReader(f2))
    assert len(actual)==len(truth)>0
    for t,q in zip(truth,actual):
        assert t.keys()==q.keys()
        for k in t:
            if k in ['case']+END[:6]:assert t[k]==q[k],(k,t,q)
            elif k!='guards': close(float(t[k]),float(q[k]),1e-9 if k.endswith('_mg') else 1e-10)
    report=dict(cases=len(rows),pc_check=pc_gap,repeat_sha256=digest,reference=ref.exists(),
                maxima={k:max(rec[k] for rec in rows.values()) for k in END[6:] if k!='projection_mg'},
                exact_return=summary(geometry(2,1,384)))
    with (D/'audit.json').open('x') as out:
        json.dump(report,out,indent=2)
    print(json.dumps(report))
if __name__=='__main__':
    main()
