"""Post-hoc control for cumulative slip. No additional observations used for fitting."""
import numpy as np
from scipy.optimize import nnls

from conditioning import cycles, first, sample, score

SCALES = (.03,.06,.12,.24,.48,.96,1.92,3.84)


def branch(e, q, limit, scale):
    """Resistance decays only with accumulated plastic travel, per Pa."""
    if (e.ndim != 1 or q.shape != e.shape or len(e)<2 or q[0]!=0
            or not np.isfinite(e).all() or not np.isfinite(q).all() or
            not (np.isfinite([limit, scale]).all() and limit>0 and scale>0)):
        raise ValueError('Scale, strain and yield must be admissible')
    trial = q[:-1]+np.diff(e)
    dp = np.maximum(0., np.abs(trial)-limit)
    if not np.allclose(q[1:], trial-np.sign(trial)*dp, rtol=0., atol=1e-12):
        raise ValueError('Slider strain inconsistent with update')
    p = np.r_[0.,np.cumsum(dp)]
    g = np.exp(-p/scale)
    removed = -g[:-1]*np.expm1(-dp/scale)
    storage = .5*g*q*q
    work = .5*g[:-1]*np.diff(q*q) + limit*scale*removed
    loss = limit*(.5*limit+scale)*removed
    if not (np.isfinite(work).all() and np.min(loss)>=0 and
            np.max(abs(work-loss-np.diff(storage)))<1e-12):
        raise ArithmeticError('Slip branch work check')
    return g*q, work, loss, storage


def fit(train):
    samples = [first(r) for r in train]
    w = np.sqrt(np.concatenate([r.weights(0) for r in samples])/len(samples))
    target = np.concatenate([r.y for r in samples])*w
    cols = np.vstack([np.column_stack(cycles.springs(r.e,'slider')) for r in samples])
    candidates = {}
    for limit in cycles.GRIDS['slider']:
        history = [(r.e, cycles.history(r.e,np.diff(r.t),'slider',limit)[0]) for r in samples]
        q = np.concatenate([m[1] for m in history])
        for scale in SCALES:
            b = np.concatenate([branch(e,v,limit,scale)[0] for e,v in history])
            basis = np.column_stack([cols,q,b])
            k,error = nnls(basis*w[:,None], target)
            if not np.isfinite(k).all() or k.min()<0 or not np.isfinite(error):
                raise ArithmeticError('Invalid fit')
            if scale not in candidates or error<candidates[scale]['fit_Pa']:
                candidates[scale] = dict(fit_Pa=error,limit=limit,
                                         scale=scale,stiffness_Pa=k.tolist())
    profiles = list(candidates.values())
    best = min(profiles,key=lambda p:p['fit_Pa']).copy()
    if best['stiffness_Pa'][-1] == 0:
        best['scale'] = None
    return best, profiles


def predict(r, params):
    k=params['stiffness_Pa']
    limit=params['limit']
    raw=dict(parameter=limit,stiffness_Pa=k[:3])
    stress,work,loss=cycles.predict(r,'slider',raw)
    q=cycles.history(r.e, np.diff(r.t), 'slider', limit)[0]
    stored=.5*(k[0]*np.maximum(r.e,0)**2+k[1]*np.minimum(r.e,0)**2+k[2]*q**2)
    if k[3]:
        b,w,d,u=branch(r.e,q,limit,params['scale'])
        stress += k[3]*b
        work += k[3]*w
        loss += k[3]*d
        stored += k[3]*u
    balance = work.sum()-stored[-1]+stored[0]-loss.sum()
    if not (abs(balance)<1e-7 and loss.min()>=0 and np.isfinite(stress).all()):
        raise ArithmeticError('Total work check')
    return stress, work, loss, float(balance)


def assess(data, held, params):
    results={}
    for r in data:
        y,work,loss,balance=predict(r,params)
        mse=[np.sum((y-r.y)**2*r.weights(i)) for i in range(3)]
        values=dict(**sample(r,y),mse=mse,work_J_m3=work.sum(),loss_J_m3=loss.sum(),balance_J_m3=balance)
        results[r.specimen]=dict(observed=sample(r,r.y),slip=values)
    scores=score(results,'slip',held)
    scores['repeat_RMSE_Pa']=np.sqrt(np.mean([v['slip']['mse'][1:] for k,v in results.items() if k not in held]))
    return scores, results


def extend(data, primary):
    held=primary['held']
    train=[r for r in data if r.specimen not in held]
    best, profiles=fit(train)
    scores, results=assess(data,held,best)
    subset=[r for r in data if r.specimen in held]
    # Purposefully keep profile diagnostics separate from model selection.
    for p in profiles:
        rows=[]
        for r in subset:
            y=predict(r,p)[0]
            rows.append((np.mean([np.sum((r.y-y)**2*r.weights(i)) for i in range(3)]),
                         np.diff(sample(r,y)['area'][:2])[0]))
        p['held_Pa']=np.sqrt(np.mean([v[0] for v in rows]))
        p['held_change_J_m3']=np.mean([v[1] for v in rows])
    return dict(fit=best,profiles=profiles,scores=scores,per_unit=results)
