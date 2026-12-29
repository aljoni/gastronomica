"""Exploratory hold-only analysis. Uses a measured response as an initial condition."""
from pathlib import Path
import argparse
import itertools

import numpy as np
from scipy.optimize import nnls
import pva
from relaxation import TAU


def means(t,y):
    # Integrate piecewise linearly at workbook cadence, exact half-second boundaries.
    if t[0] > 6. or t[-1] < 36.-1.e-8:
        raise ValueError('Missing hold')
    def mean(a):
        x = np.r_[a,t[(t>a)&(t<a+.5)],a+.5]
        return np.trapezoid(np.interp(x,t,y),x)*2
    return np.array([mean(a) for a in np.arange(6.,36.,.5)])


def fit(data,n):
    if n not in (1,2) or data.ndim!=2 or data.shape[1]!=60 or np.any(data[:,0]<=0):
        raise ValueError('Expected 60 bins and positive anchors')
    target = (data[:,1:]/data[:,0,None]-1).ravel()
    best = None
    for times in itertools.combinations(TAU,n):
        x = np.expm1(-np.arange(1,60)[:,None]*.5/np.array(times))
        basis = np.tile(x,(len(data),1))
        k,_ = nnls(basis,target)
        if k.sum() > 1:
            # Restrict to the simplex border, then solve the 1-D edge problem.
            if n==1:
                k = np.ones(1)
            else:
                v = basis[:,0]-basis[:,1]
                lam = np.dot(v,target-basis[:,1])/np.dot(v,v)
                if lam<=0:
                    k = np.array([0.,1.])
                elif lam>=1:
                    k = np.array([1.,0.])
                else:
                    k = np.array([lam,1-lam])
        err = np.sqrt(np.mean((target-basis@k)**2))
        if not np.isfinite(err) or k.min()<0 or k.sum()>1:
            raise ArithmeticError('Invalid relaxation fit')
        if best is None or err < best['fit']:
            best = dict(tau_s=times, amplitude=k.tolist(), fit=err,
                        shape=np.r_[1.,1+x@k].tolist())
    return best


def run(path):
    trials,_ = pva.read(path)
    curves = {name:means(r.t,r.y) for name,r in trials.items()}
    training = np.array([curves[name] for name in ('S1.1','S2.1')])
    fits = dict(one=fit(training,1),two=fit(training,2),
                empirical=dict(shape=(training/training[:,0,None]).mean(axis=0).tolist()),
                constant=dict(shape=[1.]*60))
    scores = {}
    for name,obs in curves.items():
        scores[name] = dict(measured_Pa=obs.tolist(),
                            observed_early_late_Pa=np.diff(obs[[0,10,50]]).tolist())
        for law,f in fits.items():
            y = np.asarray(f['shape'])*obs[0]
            scores[name][law] = dict(RMSE_Pa=np.sqrt(np.mean((y[1:]-obs[1:])**2)),
                                     early_late_Pa=np.diff(y[[0,10,50]]).tolist())
        print(name,{k:round(scores[name][k]['RMSE_Pa'],1) for k in fits})
    return dict(source=pva.NOTICE,SHA256=pva.DIGEST,fits=fits,records=scores)


if __name__=='__main__':
    p = argparse.ArgumentParser()
    p.add_argument('workbook',type=Path)
    p.add_argument('output',type=Path)
    args = p.parse_args()
    pva.save(args.output,run(args.workbook),'hold.json')
