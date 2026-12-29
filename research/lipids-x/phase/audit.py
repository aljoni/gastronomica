"""Independent closed-form partial-cycle audit plus legacy IX full-cycle fixture."""
import csv
import json
import math
from pathlib import Path
import sys

MODES = ("constant", "delayed", "noLag", "arrested", "reversible")
DRAWS = ("intact", "base", "half", "first", "low", "high", "blind", "slowHalf")
G = 5.702
L = 20*61.96*.342/G


def demand(x):
    if not x:
        raise ValueError("numerical or structural check failed")


def estimate(a, b, err=0.0):
    """Apparent first-band mass and its untruncated range if both energies carry ±err."""
    if err < 0 or min(a,b) < -1e-8 or not all(math.isfinite(x) for x in [a,b,err]):
        raise ValueError("invalid diagnostic")
    if a <= max(err,1e-8):
        return None
    ends=[G*(1-(b+i)/(a+j)) for i in (-err,err) for j in (-err,err)]
    return [G*(1-b/a),min(ends),max(ends)]


def exact_g(t,d,mode="constant",offset=0.,high=10.):
    """Grams crystallised for a uniformly removed mass d repeated on each quantile."""
    demand(0<=d<=G and t>=0 and 0<=offset<high<=10)
    lo=max(offset,0 if mode=="noLag" else 2)
    if t==0 or mode=="arrested":
        return 0.
    if mode=="reversible":
        return (G-d)*(high-offset)/10
    if high<=lo:
        return 0.
    a=.002*(t*t/100 if mode=="delayed" else t)
    lag=0 if mode=="noLag" else 2
    e=math.exp(-a*(lo-lag))
    return (G-d)/10*((high-lo)+e*math.expm1(-a*(high-lo))/a)


def profile(n,key,d):
    # Fractional interval overlap in mass coordinates, independent of the Java draw loop.
    removed=dict(intact=0., base=0., half=.5*d, slowHalf=.5*d,
                 first=d, high=d, low=d, blind=min(d, G*(int(.2*n+.5)/n)))[key]
    retained=[]
    for i in range(n):
        m=G/n
        if key in ("high","low","blind"):
            start=G-removed if key=="high" else 0
            m-=max(0,min((i+1)*m,start+removed)-max(i*m,start))
        else:
            m-=removed/n
        retained.append(m)
    return removed,retained


def number(v):
    if isinstance(v,dict):
        return {k:number(w) for k,w in v.items()}
    if isinstance(v,list):
        return [number(w) for w in v]
    return float(f"{v:.9g}") if type(v) is float else v


def check(p):
    ledger=json.loads((p/"ledger.json").read_text())
    n,d=ledger["n"],ledger["draw_g"]
    demand(ledger["holds"]==28001 and ledger["heat_error_J"]<2e-8 and
           ledger["mass_error_kg"]<1e-14 and ledger["entropy_error_J_K"]<1e-11 and
           ledger["minimum_generation_J_K"]>=0)
    records={}
    with (p/"records.csv").open() as f:
        for r in csv.DictReader(f):
            key=r["return"],r["draw"],r["protocol"],int(r["step"]),int(r["second"])
            demand(key not in records)
            row={k:float(v) for k,v in list(r.items())[5:]}
            demand(all(math.isfinite(v) for v in row.values()))
            records[key]=row
    demand(len(records)==28000)
    max_diff=max_g=blind_q=blind_g=delayed_q=0.
    scores={}
    for mode in MODES:
        metrics={}
        for key in DRAWS:
            removed,m=profile(n,key,d)
            total=20-(0 if key=="intact" else d)
            for i in range(1,101):
                x=records[mode,key,"partial",1,i]
                age=i*i/100 if mode=="delayed" else i
                k=.001 if key=="slowHalf" else .002
                h=0 if mode=="noLag" else 2
                if mode=="reversible":
                    solid=G-removed
                elif mode=="arrested":
                    solid=0
                else:
                    solid=math.fsum(v*(1-math.exp(-k*age*max(0,(j+.5)*10/n-h))) for j,v in enumerate(m))
                max_diff=max(max_diff,abs(x["Q_phase_J"]+L*solid),abs(x["Q_J"]+20*total+L*solid),
                             abs(x["packet_J"]-20*(20-total)-L*removed),
                             abs(x["excess_J"]-L*(G-removed-solid)))
                max_g=max(max_g,abs(x["liquid_g"]-(total-2.778-solid)),
                          abs(x["draw_first_g"]-removed))
            ctrl=records[mode,"intact","partial",1,100]
            val=estimate(-ctrl["Q_phase_J"],-x["Q_phase_J"],1)
            metrics[key]=dict(true_g=removed,estimate_and_1J_box_g=val,return_J=-x["Q_phase_J"])
            for protocol,order in [("partial",[10,20,10]),("full",[35,10,35,10])]:
                for si,temp in enumerate(order,1):
                    for t in range(1,101):
                        r=records[mode,key,protocol,si,t]
                        demand(r["C"]==temp and 0<=r["liquid_g"]<=total+1e-11)
                        if mode=="delayed" and t==100:
                            a=records["constant",key,protocol,si,t]
                            delayed_q=max(delayed_q,abs(r["Q_J"]-a["Q_J"]))
                        if key=="blind" and mode in ("constant","delayed","arrested"):
                            a=records[mode,"base",protocol,si,t]
                            blind_q=max(blind_q,abs(r["Q_J"]-a["Q_J"]))
                            blind_g=max(blind_g,abs(r["liquid_g"]-a["liquid_g"]))
        scores[mode]=metrics
    demand(max_diff<2e-8 and max_g<1e-10 and blind_q<2e-8 and blind_g<1e-10 and delayed_q<2e-8)
    if n==64 and d==3:
        path=Path(__file__).resolve().parent.parent.parent/"lipids-ix"/"phase"/"reference.json"
        reference=json.loads(path.read_text())["cold_g_rejected_J"]
        for mode,alias in [("constant","KINETIC"),("reversible","REVERSIBLE"),("arrested","ONE_WAY")]:
            for key,name in [("first","band1"),("base","base")]:
                x=records[mode,key,"full",2,100]
                g,q=reference[alias+"_"+name]
                demand(abs(g-x["liquid_g"])<1e-10 and abs(q+x["Q_J"])<2e-8)
    convergence=[]
    for nn in [8,16,32,64,128,256,512,1024,2048,4096]:
        frac=min(d,G*int(.2*nn+.5)/nn)
        approx=math.fsum(-L*G/nn*math.expm1(-.2*max(0,(i+.5)*10/nn-2)) for i in range(nn))
        convergence.append([nn,abs(approx-exact_g(100,0)*L),abs(frac-min(d,.2*G))])
    result=dict(fold="A",draw_g=d,n=n,records=len(records),
                error_vs_closed_J=max_diff,error_vs_closed_g=max_g,
                blind_max_dQ_J=blind_q,blind_max_dliquid_g=blind_g,
                delayed_endpoint_max_dQ_J=delayed_q,paired=scores,
                n_abs_Q_error_J_abs_blind_mass_error_g=convergence,
                constant_control_limit_J=exact_g(100,0)*L,
                constant_vs_delayed_half_time_dQ_J=(
                    records["delayed","intact","partial",1,50]["Q_J"]-
                    records["constant","intact","partial",1,50]["Q_J"]))
    return number(result)


if __name__=="__main__":
    print(json.dumps(check(Path(sys.argv[1])),indent=2,sort_keys=True,allow_nan=False))
