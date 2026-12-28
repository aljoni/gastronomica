"""Replay audits in SI. No third-party modules."""
import sys, math, json, subprocess, tempfile
from pathlib import Path
ROOT=Path(sys.argv[1]).resolve()
def frames(name):
    return [json.loads(row) for row in (ROOT/name/'frames.jsonl').read_text().splitlines()]

if not __debug__:
    raise SystemExit("Assertions required")
H,A=.004,.0001
def near(x,y,a=1e-17,rel=1e-11):
    assert math.isclose(x,y,rel_tol=rel,abs_tol=a),(x,y)
def norm(x,y,key):
    assert len(x)==len(y)
    return max(abs(a[key]-b[key]) for a,b in zip(x,y))
def write(name,d):
    (ROOT/name).write_text(json.dumps(d,indent=2,sort_keys=True,allow_nan=False)+'\n')
base=frames('base')
def check_balances():
    maximum={}
    nframes=0
    files=sorted(ROOT.rglob('audit.json'))
    assert len(files)==36
    for f in files:
        d=json.loads(f.read_bytes())
        for k,v in d.items():
            if k.startswith('max'): maximum[k]=max(maximum.get(k,0),v)
        n,dt,name=d['n'],d['dt'],d['case']
        hist=frames(f.parent)
        fork=f.parent.name.startswith('restart-')
        assert [r['t'] for r in hist]==list(range(65 if fork else 0,361,5))
        percent=int(f.parent.name.split('-')[1]) if fork else 10 if name=='restricted' else 100
        assert d['switch_s']==60 and d['percent']==percent
        a=2 if name in ('calibrated','scaled') else 1
        C=(0 if name in ('linear','drained') else 1e-12 if name=='stiff' else 2e-12)/a
        R=0 if not C else 4e12 if name=='narrow' else 1e12*a
        phi=.75 if name=='lessPore' else .941
        for row in hist:
            nframes+=1
            t=row['t']
            near(row['load'],(1000 if t else 0) if name=='linear' else
                 a*(375*min(t,20)-230*max(0,min(t-160,20))))
            expected=0 if not C or name=='sealed' else 1e-13/a
            if t>60: expected=1e-13 if name=='calibrated' else expected*percent/100
            near(row['G'],expected,1e-29)
            e,p,q,r,prev=(row[k] for k in ('e','p','q','r','old'))
            assert len(p)==len(e)==len(r)==len(prev)==n==len(q)-1 and q[0]==0
            near(sum(e)*H/n,row['u'])
            near((phi*H-row['u'])*A,row['liquid'])
            near(C*row['pw'],row['stored'])
            near(row['u']*A,row['bath']+row['stored'],1e-15)
            if C:
                assert 30e-9+row['stored']>0
                near(row['out'],row['G']*row['pw'])
            else: near(row['out'],q[-1])
            near(row['work'],row['drag']+row['elastic']+row['loss'],1e-11)
            elastic=.5*C*row['pw']**2
            for i,x in enumerate(e):
                assert 0<=x<phi
                last=name=='layered' and 4*i>=3*n
                E=40000*a*(1.5 if last else 1)
                J=1-x
                stress=E*x if name=='linear' else E/7*(J**-8-J**-1)
                near(p[i],row['load']-stress,1e-8)
                elastic+=H*A/n*(E*x*x/2 if name=='linear' else E/49*(J**-7-1+7*math.log(J)))
                exp=0 if name in ('linear','constant','flat','lessPore') else 18.72
                mob=(1.84e-12 if name=='constant' else 9.78e-12)/a*(.5 if last else 1)*(1-prev[i]/phi)**exp
                length=H/n*(1 if name in ('linear','fixed') else 1-prev[i])
                near(r[i],length/(2*A*mob))
                near(H*A/n*(x-prev[i]),dt*(q[i+1]-q[i]),H*A/n*2.01e-13)
                dp=p[i]-(p[i+1] if i+1<n else row['pw'])
                near(q[i+1]*(r[i]+(r[i+1] if i+1<n else R)),dp,1e-9)
            near(elastic,row['elastic'],1e-16)
    maximum['frames']=nframes
    return maximum

def restore():
    for perc,full in [(100,'base'),(10,'restricted')]:
        assert (ROOT/f'restart-{perc}/frames.jsonl').read_bytes()==b''.join(
            (ROOT/full/'frames.jsonl').read_bytes().splitlines(True)[13:])
    for p in (0,400):
        assert norm(base[13:],frames(f'restart-{p}'),'bath')>1e-10
    with tempfile.TemporaryDirectory(dir=ROOT) as tmp:
        f=Path(tmp)/'bad.col'
        b=bytearray((ROOT/'base/60.col').read_bytes())
        b[-20]^=1
        f.write_bytes(b)
        d=Path(tmp)/'no'
        for ck,v,reason in ((f,10,'checkpoint checksum'),(ROOT/'base/5.col',401,'outlet 0 to 400')):
            test=subprocess.run(['java','-cp',str(ROOT/'Classes'),'Column','resume',str(ck),str(v),str(d)],
                                capture_output=True,text=True)
            assert test.returncode and not d.exists() and reason in test.stderr

def series(t):
    if t==0:return 0
    a=40000*9.78e-12*math.pi**2*t/(4*H**2)
    return 1-sum(8/(m*math.pi)**2*math.exp(-a*m*m) for m in range(1,100,2))

def refinement():
    out={}
    for mode in ['linear','base']:
        for label,keys in [('space',['8','16','32','64','128']),('time',['dt1','dt.5','dt.25','dt.125','64'])]:
            prev=None
            rows=[]
            for k in keys:
                b=frames('grid/'+mode+'-'+k)
                v=dict(case=k,finalLoss_J=b[-1]['loss'],stroke160_mm=b[32]['u']*1e3)
                if prev:
                    v.update(prev_max_du_um=norm(b,prev,'u')*1e6,prev_max_dpw_Pa=norm(b,prev,'pw'))
                if mode=='linear':
                    v['max_abs_U_error']=max(abs(r['u']/(H*.025)-series(r['t'])) for r in b)
                rows.append(v)
                prev=b
            out[mode+'_'+label]=rows
            if mode=='linear':assert rows[-1]['max_abs_U_error']<.002
            assert rows[-1]['prev_max_du_um']<rows[1]['prev_max_du_um']
    return out
def symmetry():
    two=frames('scaled')
    for a,b in zip(base,two):
        for k in ('u','bath','stored','q','e','out','liquid'): assert a[k]==b[k]
        assert a['pw']*2==b['pw'] and [2*x for x in a['p']]==b['p']
    for a,b in zip(frames('flat'),frames('lessPore')):
        near(a['liquid']-b['liquid'],H*A*(.941-.75))
        assert all(a[k]==b[k] for k in a if k!='liquid')
    cal=frames('calibrated')
    assert base[12]['bath']==cal[12]['bath'] and norm(base,cal,'bath')>1e-9
    return dict(scale_gap_Pa=norm(base,two,'pw'),after_calibration_gap_uL=norm(base,cal,'bath')*1e9,
                unobserved_stock_uL=H*A*(.941-.75)*1e9)
restore()
write('checks.json',dict(balances=check_balances(),refinement=refinement(),identification=symmetry()))
