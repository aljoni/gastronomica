"""Post-hoc near-holds around axial reversals. See Posthoc.md."""
import numpy as np
import conditioning as c
import slip


def window(r, i, sign, threshold):
    a,b=r.boundaries[i:i+2]
    x=sign*r.e[a:b+1]
    k=np.argmax(x)
    outside=x[k]-x>threshold
    start=np.flatnonzero(outside[:k])
    end=np.flatnonzero(outside[k+1:])
    lo=a+(start[-1]+1 if len(start) else 0)
    hi=a+(k+end[0] if len(end) else b-a)
    dt=r.t[hi]-r.t[lo]
    if dt<1 or np.any((r.gaps>=lo)&(r.gaps<hi)):
        return None
    return int(lo),int(hi)


def meaning(r, lo, hi, series):
    def average(t):
        times=r.t[(r.t>t)&(r.t<t+.25)]
        x=np.r_[t,times,t+.25]
        return np.trapezoid(np.interp(x,r.t,series), x)/.25
    return average(r.t[hi]-.25)-average(r.t[lo])


def measure(data, primary, followup, extended=None):
    out={}
    for r in data:
        stress={model:c.predict(r,model,primary['fits'][model])[0]
                for model in ('slider','slider-peak','maxwell','maxwell-peak')}
        stress['slip']=slip.predict(r,followup['fit'])[0]
        if extended:
            stress.update(extended(r))
        result={}
        for sense,sign in [('compression',1),('tension',-1)]:
            for width in [1,2,4]:
                rows=[]
                for i in range(3):
                    idx=window(r,i,sign,width*1e-4)
                    if idx is None:
                        rows.append(None)
                        continue
                    lo,hi=idx
                    change=lambda x: meaning(r,lo,hi,x)
                    rows.append(dict(start_s=r.t[lo],duration_s=r.t[hi]-r.t[lo],
                                     delta_strain=change(r.e),observed_Pa=change(r.y),
                                     predicted_Pa={k:change(y) for k,y in stress.items()}))
                result[sense+str(width)]=rows
        out[r.specimen]=result
    return out


def describe(groups, refs):
    for g,data in groups.items():
        print(g)
        held=refs[g]['held']
        for label in ['compression2','tension2','compression1','tension1','compression4','tension4']:
            units=[r for name,v in data.items() if name in held for r in v[label] if r is not None]
            if not units:
                print(label,'no eligible intervals')
                continue
            obs=np.array([x['observed_Pa'] for x in units])
            err={k:round(float(np.mean(abs(obs-[x['predicted_Pa'][k] for x in units]))),2)
                 for k in units[0]['predicted_Pa']}
            print(label,len(units),'mean',round(float(obs.mean()),2),'MAE',err,flush=True)
