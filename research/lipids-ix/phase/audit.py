"""Independent clamp reconstruction and matched-time refinement check (reference run)."""
import csv, json, math, sys
from pathlib import Path
from itertools import groupby

def compare(src):
    with (src/'clamps.csv').open() as f:
        clamps=list(csv.DictReader(f))
    assert len(clamps)==45
    for r in clamps: assert all(math.isfinite(float(v)) for k,v in r.items() if k not in ('path','source'))
    scores={}
    for (path,kind),series in groupby(clamps,lambda r:(r['path'],r['source'])):
        # Work exclusively in g, J and seconds. Update a liquid probability
        # for each surviving threshold, independently of the Java heat ledger.
        base,first={'base':(8.52,5.702),'band1':(11.52,2.702),
                    'pool':tuple(v*(1-3/17.222) for v in (11.52,5.702))}[kind]
        H=[61.96*d/s for d,s in zip((.342,.1377,.0109),(.2851,.1118,.0248))]
        n=64
        parcel=[(lo+(i+.5)*(hi-lo)/n,m/n,h) for lo,hi,m,h in
                zip((10,20,30),(20,30,35),(first,2.236,.496),H) for i in range(n)]
        probs=[float(t<20) for t,_,_ in parcel]
        rows=list(series)
        assert len(rows)==5
        for idx,(r,T) in enumerate(zip(rows,(20,35,10,35,10))):
            assert float(r['C'])==T and int(r['event'])==idx
            if idx:
                for j,(temp,m,h) in enumerate(parcel):
                    if path=='KINETIC':
                        # Decay of complementary population for a hot step.
                        z=math.exp(-max(0,T-temp)-.2*max(0,temp-2-T))
                        probs[j]=z*probs[j]+(1-z)*(T>temp)
                    elif path=='REVERSIBLE' or T>temp:probs[j]=float(T>temp)
            e=math.fsum(p*m*h for p,(_,m,h) in zip(probs,parcel))
            l=base+math.fsum(p*m for p,(_,m,h) in zip(probs,parcel))
            assert abs(float(r['liquid_g'])-l)<1e-10 and abs(float(r['excess_J'])-e)<1e-9
            assert abs(float(r['net_in_J'])-34*(T-10)-e-60-(5.702-first)*H[0])<1e-9
            if idx:assert abs(float(r['step_J'])-34*(T-t0)-e+e0)<1e-9
            e0,t0=e,T
        scores[path+'_'+kind]=[float(rows[2]['liquid_g']),-float(rows[2]['step_J'])]
    with (src/'bath.csv').open() as f:
        bath=list(csv.DictReader(f))
    series={}
    worst=0
    for (case,n,s),rs in groupby(bath,lambda r:(r['case'],int(r['n']),int(r['steps_per_s']))):
        result=[]
        for i,r in enumerate(rs):
            assert all(math.isfinite(float(v)) for k,v in r.items() if k!='case')
            t=int(r['s'])
            assert t==2*i
            temp,x,y,h,a,m=map(float,(r['C'],r['liquidA_g'],r['liquidB_g'],r['excess_J'],r['exportedA_g'],r['remaining_g']))
            assert abs(m-(20-3*(t>=90)-(t>=330)))<1e-10
            assert 10<=temp<=35 and 0<=x<=14-a+1e-10 and 0<=y<=m-14+a+1e-10
            assert abs(a-(a90 if t>90 else 0 if t<90 else a))<1e-12
            if t==90:
                assert abs(a-3*x/(x+y))<1e-10
                a90=a
            residual=2*m*(temp-10)+h+float(r['exported_J'])-float(r['net_in_J'])
            assert 0<=float(r['worst_step_J']) and abs(float(r['balance_J'])-residual)<1e-9
            worst=max(worst,abs(residual),float(r['worst_step_J']))
            result.append((temp,x,y,h))
        assert len(result)==241
        series[(case,n,s)]=result
    expected={(k,64,4) for k in ('history','fast','suppressed','no_lag')}
    expected.update(('space',2**i,4) for i in range(9))
    expected.update(('time',32,2**i) for i in range(7))
    assert set(series)==expected and len(bath)==4820 and worst<2e-8
    def distance(a,b):
        return [max(abs(p[j]-q[j]) for p,q in zip(a,b)) for j in range(4)]
    metrics=dict(cold_g_rejected_J=scores,max_error_J=worst)
    for case in ('time','space'):
        selected=[(key,r) for key,r in series.items() if key[0]==case]
        metrics[case]={str(k[1:]):distance(v,selected[-1][1]) for k,v in selected[:-1]}
    metrics['final_C_gA_gB_J']={k[0]:r[-1] for k,r in series.items() if k[0] not in ('space','time')}
    return metrics

if __name__=='__main__':
    if not __debug__: raise RuntimeError('Checks required')
    v=compare(Path(sys.argv[1]))
    def close(a,b):
        if isinstance(a,dict):
            assert a.keys()==b.keys()
            for k in a:close(a[k],b[k])
        elif isinstance(a,(list,tuple)):
            assert len(a)==len(b)
            for x,y in zip(a,b):close(x,y)
        else:assert math.isclose(a,b,rel_tol=1e-9,abs_tol=1e-9)
    close(v,json.loads(Path(__file__).with_name('reference.json').read_text()))
    print(json.dumps(v,indent=2,sort_keys=True))
