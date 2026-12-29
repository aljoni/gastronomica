"""Chronological challenge using Zhang et al. 2013, CC BY 3.0. See README."""
import csv
import math
import json
from pathlib import Path

# n, half-width, K (/min**n), half-width (Table 3, 10 C)
PUBLISHED = {"PS": (.8871, .0110, .1032, .0099), "PO": (1.0943, .0189, .0302, .0012)}


def read(path):
    out = {tag: [] for tag in PUBLISHED}
    with open(path,encoding="utf-8") as f:
        for r in csv.DictReader(f):
            rows = out[r["fraction"]]
            t, y = int(r["t_min"]), float(r["SFC_pp"])
            if not (0 < t and 0 <= y <= 100) or (rows and t <= rows[-1][0]):
                raise ValueError("input must be ordered percentages")
            rows.append((t,y))
    return out


def fit(train, shapes):
    """Constrained least squares for amplitude at each pair of grid points."""
    t0,y0=train[0]
    times=[t-t0 for t,y in train[1:]]
    dy=[y-y0 for t,y in train[1:]]
    best=(math.inf,)
    for n in shapes:
        powers=[t**n for t in times]
        for i in range(401):
            tau=10**(i/160)
            k=tau**(-n)
            x=[-math.expm1(-k*z) for z in powers]
            a=sum(u*v for u,v in zip(dy,x))/sum(v*v for v in x)
            bounded=min(100-y0,max(0,a))
            cost=sum((u-bounded*v)**2 for u,v in zip(dy,x))
            best=min(best,(cost,n,tau,bounded,a!=bounded))
    cost,n,tau,inc,edge=best
    return dict(t0_min=t0, start_pp=y0, asymptote_pp=y0+inc,
                n=n,tau_min=tau,amplitude_constrained=edge,
                rmse_fit_pp=(cost/len(times))**.5)


def predict(m, t):
    if t < m["t0_min"]:
        raise ValueError("cannot extrapolate before conditioning")
    u=(t-m["t0_min"])/m["tau_min"]
    return m["start_pp"]+(m["asymptote_pp"]-m["start_pp"])*-math.expm1(-u**m["n"])


def challenge(tag, data):
    """Fit from the second marker to 60% of displayed time. Test on the suffix."""
    tmax=data[-1][0]
    rows=data[1:]
    train=[p for p in rows if 5*p[0]<=3*tmax]
    test=rows[len(train):]
    # Pressure on the concavity assumption without any fit.
    t1,t2,t3=(4,12,20) if tag=="PS" else (6,18,30)
    y=dict(data)
    sec=y[t1]-2*y[t2]+y[t3]
    n,dn,k,dk=PUBLISHED[tag]
    # The largest possible SFC with SFC(infinity) <= 100. Minute 2 is in both panels.
    upper=100*-math.expm1(-(k+dk)*2**(n+dn))
    out=dict(t_min=[t1,t2,t3],second_difference_pp=sec,
             min_second_difference_after_2px_each_pp=sec-8*90/421,
             min_uniform_ordinate_error_for_concavity_pp=sec/4,
             t2min_minus_published_upper_incl_spreads_pp=y[2]-upper,
             n_fit=len(train)-1,n_test=len(test),fit_through_min=train[-1][0])
    for key,shapes in (("constant",[1]),("age",[i/40 for i in range(20,201)])):
        m=fit(train,shapes)
        m["rmse_test_pp"]=(sum((predict(m,t)-v)**2 for t,v in test)/len(test))**.5
        m["last_error_pp"]=predict(m,tmax)-y[tmax]
        out[key]=m
    return out


def rounded(x):
    if isinstance(x,dict):
        return {key:rounded(v) for key,v in x.items()}
    return round(x,7) if isinstance(x,float) else x


if __name__ == "__main__":
    dataset=read(Path(__file__).with_name("palm.csv"))
    print(json.dumps(rounded({k:challenge(k,v) for k,v in dataset.items()}),
                     indent=2,sort_keys=True,allow_nan=False))
