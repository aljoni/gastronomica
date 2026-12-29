"""Post-hoc time-dependent controls for stress at near-holds. See Posthoc.md."""
from pathlib import Path
import argparse
import json
from zipfile import ZipFile
import numpy as np
from scipy.optimize import nnls

import conditioning as c
import dwell
import slip
from run import compact

TAU=c.cycles.GRIDS['maxwell']
LIMITS=c.cycles.GRIDS['slider']


def fit(train):
    """QR compression for exact least-squares equivalence across many nested models."""
    rows=[c.first(r) for r in train]
    w=np.sqrt(np.concatenate([r.weights(0) for r in rows])/len(rows))
    b=np.concatenate([r.y for r in rows])
    maxwell=lambda r,t:c.cycles.history(r.e,np.diff(r.t),'maxwell',t)[0]
    base=np.vstack([np.column_stack([*c.cycles.springs(r.e,'slider'),
                                     *[maxwell(r,t) for t in TAU]]) for r in rows])
    best={}
    for limit in LIMITS:
        def components(r):
            q=c.cycles.history(r.e,np.diff(r.t),'slider',limit)[0]
            return np.column_stack([q,*[slip.branch(r.e,q,limit,x)[0] for x in slip.SCALES]])
        cols=np.vstack([components(r) for r in rows])
        data=np.column_stack([base,cols,b])
        data*=w[:,None]
        reduced=np.linalg.qr(data,mode='r')
        offset=base.shape[1]
        for i,tau in enumerate(TAU):
            for j,scale in enumerate([None,*slip.SCALES]):
                name='dual' if j==0 else 'combined'
                idx=[0,1,offset,*([offset+j] if j else []),2+i]
                k,score=nnls(reduced[:,idx],reduced[:,-1])
                if not np.isfinite(k).all() or k.min()<0 or not np.isfinite(score):
                    raise ArithmeticError('Invalid fit')
                if name not in best or score<best[name]['fit_Pa']:
                    if not j:
                        k=np.insert(k,3,0.)
                    best[name]=dict(fit_Pa=score,limit=(limit if k[2]+k[3] else None),
                                    scale=(scale if k[3] else None),tau_s=(tau if k[4] else None),
                                    stiffness_Pa=k.tolist())
    # Independent first-cycle evaluation on original (uncompressed) observations.
    for v in best.values():
        mse=np.mean([np.sum(r.weights(0)*(r.y-predict(r,v)[0])**2) for r in rows])
        if not np.isclose(np.sqrt(mse),v['fit_Pa'],atol=1e-8,rtol=1e-8):
            raise ArithmeticError('Check QR reduction')
    return best


def predict(r,f):
    k=f['stiffness_Pa']
    if (f['limit'] is None)!=(k[2]+k[3]==0) or (f['tau_s'] is None)!=(k[4]==0):
        raise ValueError('Inactive branch ambiguity')
    if (f['scale'] is None)!=(k[3]==0):
        raise ValueError('Scale on inactive arm')
    if k[2] or k[3]:
        stress,w,d,_=slip.predict(r,dict(stiffness_Pa=k[:4],limit=f['limit'],scale=f['scale']))
    else:
        stress,w,d=c.cycles.predict(r,'split',dict(stiffness_Pa=k[:2],parameter=None))
    if k[4]:
        s,wm,dm=c.cycles.predict(r,'maxwell',dict(stiffness_Pa=[0.,0.,k[4]],parameter=f['tau_s']))
        stress+=s
        w+=wm
        d+=dm
    if (not np.isfinite(stress).all() or not np.isfinite(w).all()
            or not np.isfinite(d).all() or d.min() < -1e-9):
        raise ArithmeticError('Nonpassive parallel response')
    return stress,w,d


def evaluate(records,p,prior):
    train=[r for r in records if r.specimen not in p['held']]
    fits=fit(train)
    extra={}
    for r in records:
        extra[r.specimen]=dict(observed=c.sample(r,r.y))
        for key,f in fits.items():
            s,w,d=predict(r,f)
            mse=[np.sum((s-r.y)**2*r.weights(i)) for i in range(3)]
            extra[r.specimen][key]=dict(**c.sample(r,s),mse=mse,work_J_m3=w.sum(),loss_J_m3=d.sum())
    scores={k:c.score(extra,k,p['held']) for k in fits}
    for name,v in scores.items():
        v['repeat_RMSE_Pa']=np.sqrt(np.mean([extra[r.specimen][name]['mse'][1:] for r in train]))
    def extended(r):
        return {name:predict(r,f)[0] for name,f in fits.items()}
    measured=dwell.measure(records,p,prior,extended)
    return dict(fits=fits,per_unit=extra,scores=scores,dwells=measured)


def run(archive, dest):
    c.digest(archive)
    with ZipFile(archive) as z:
        data,_=c.read_all(z,1)
    out=dict(source=c.NOTICE, SHA256=c.cycles.DIGEST)
    followup=json.loads((c.HERE/'slip.json').read_text())
    for name in ['primary','native']:
        refs=json.loads((c.HERE/(name+'.json')).read_text())['groups']
        out[name]={}
        for g,records in data.items():
            rs=records if name=='native' else [compact(r) for r in records]
            results=evaluate(rs,refs[g],followup[name][g])
            out[name][g]=results
            for kind,f in results['fits'].items():
                s=results['scores'][kind]
                print(name,g,kind,f,*(round(s[k],2) for k in
                     ('held_RMSE_Pa','area21_predicted','area21_MAE','compression21_MAE')),flush=True)
        dwell.describe({g:v['dwells'] for g,v in out[name].items()},refs)
    ref=c.HERE/'coupled.json'
    if ref.is_file():
        c.compare(out,json.loads(ref.read_text()))
        print('Near-holds and time-dependent alternatives reproduced.')
    with dest.open('x') as f:
        json.dump(out,f,indent=2,allow_nan=False)
        f.write('\n')


if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('archive',type=Path)
    parser.add_argument('dest',type=Path)
    args=parser.parse_args()
    run(args.archive,args.dest)
