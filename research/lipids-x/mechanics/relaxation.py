"""One-dimensional displacement-controlled comparisons. See PLAN.md and README.md."""
from dataclasses import dataclass
from collections import defaultdict
from itertools import combinations

import numpy as np
from scipy.optimize import nnls

TAU = tuple(2.**(i/2) for i in range(-6, 17))   # Lipids VIII, seconds
SCALES = tuple(.03 * 2**i for i in range(8))     # Lipids IX, strain
NODES, WEIGHTS = np.polynomial.legendre.leggauss(12)


@dataclass(frozen=True)
class Trial:
    t: np.ndarray
    e: np.ndarray
    y: np.ndarray
    w: np.ndarray

    def __post_init__(self):
        if (len(self.t) < 2 or any(v.shape != self.t.shape or v.ndim != 1 or
            not np.isfinite(v).all() for v in (self.t, self.e, self.y, self.w))
            or np.any(np.diff(self.t) <= 0) or self.e.max() >= 1
            or self.w.min() < 0 or abs(self.w.sum()-1) > 1.e-12):
            raise ValueError('Check history, weights, specimen thickness and time')


def transform(e, mode):
    if mode == 'split':
        return e, 1., (np.maximum(e, 0.), np.minimum(e, 0.))
    if mode == 'eng':
        return e, 1., (e,)
    if mode == 'log':
        x = -np.log1p(-e)
        return x, 1./(1.-e), (x,)
    raise ValueError('Unknown strain coordinate')


def signed(q, v, h):
    """Integral of q(z) dz over normalised time h. q(z)=q exp(-z)+v(1-exp(-z))."""
    a = -np.expm1(-h)
    rest = np.where(h < .001, (h*h/2)*(1-h/3*(1-h/4*(1-h/5*(1-h/6)))), h-a)
    return q*a + v*rest


def history(x, dt, tau):
    """Exact Maxwell state and accumulated absolute viscous strain, split at q=0."""
    if not (np.isfinite(tau) and tau > 0):
        raise ValueError('Invalid relaxation time')
    h = dt/tau
    if not np.isfinite(h).all() or h.max() > 8 or h.min() <= 0:
        raise ValueError('Refine path for work quadrature')
    v = np.diff(x)/h
    q = np.zeros(len(x))
    for i, (a,b) in enumerate(zip(np.exp(-h), -v*np.expm1(-h))):
        q[i+1] = a*q[i] + b
    cross = q[:-1] * q[1:] < 0
    z = h.copy()
    z[cross] = np.log1p(-q[:-1][cross]/v[cross])
    if not np.all((z > 0) & (z <= h)):
        raise ArithmeticError('Check sign reversal')
    before = abs(signed(q[:-1], v, z))
    after = abs(signed(0., v, h-z))
    p = np.r_[0., np.cumsum(before + after)]
    if not np.isfinite(p).all() or not np.isfinite(q).all():
        raise ArithmeticError('Unrepresentable branch state')
    return q, p, v, z, before, h


def branch(x, dt, tau, scale, audit=True):
    """Per Pa, return stress conjugate to x, potential, work and dissipation."""
    q, p, v, z, before, h = history(x, dt, tau)
    inv = 0. if scale is None else 1./scale if np.isfinite(scale) and scale > 0 else np.nan
    if not np.isfinite(inv) or (np.diff(p)*inv).max() > 2:
        raise ValueError('Invalid scale or excessive decay within step')
    g = np.exp(-p*inv)
    u = .5*g*q*q
    if not audit:
        return g*q, u, None, None
    w = np.zeros_like(v)
    d = np.zeros_like(v)

    def integrate(idx, old_q, old_p, width):
        rate = v[idx]
        for point, weight in zip(NODES, WEIGHTS):
            y = width*(1+point)/2
            r = old_q*np.exp(-y) - rate*np.expm1(-y)
            s = old_p+abs(signed(old_q, rate, y))
            part = (weight/2)*width*np.exp(-inv*s)*r
            w[idx] += part*rate
            d[idx] += part*r*(1+inv*abs(r)/2)
    integrate(slice(None), q[:-1], p[:-1], z)
    cross = z < h
    if np.any(cross):
        integrate(cross, 0., (p[:-1]+before)[cross], (h-z)[cross])
    if np.any(d < 0) or not np.isfinite([w,d]).all() or np.max(abs(w-d-np.diff(u))) > 1.e-11:
        raise ArithmeticError('Work balance')
    return g*q, u, w, d


def predict(r, f, audit=True):
    x, jac, springs = transform(r.e, f['coordinate'])
    k, times, scale = f['K_Pa'], f['tau_s'], f['scale']
    if (len(k) != len(springs)+len(times) or min(k) < 0 or not np.isfinite(k).all()
            or (scale is not None and len(times) != 1)):
        raise ValueError('Check arm count and stiffnesses')
    stress = sum(a*b for a,b in zip(k,springs))
    stored = sum(.5*a*b*b for a,b in zip(k,springs))
    work = np.diff(stored)
    loss = np.zeros_like(work)
    for a,tau in zip(k[len(springs):], times):
        s,u,w,d = branch(x,np.diff(r.t),tau,scale,audit)
        stress += a*s
        stored += a*u
        if audit:
            work += a*w
            loss += a*d
    stress *= jac
    if not np.isfinite([stress,stored]).all():
        raise ArithmeticError('Nonfinite stress or potential')
    if not audit:
        return stress, {}
    residual = work.sum() - loss.sum() - (stored[-1]-stored[0])
    if not np.isfinite(residual) or abs(residual) > 1.e-7 or np.min(loss) < 0:
        raise ArithmeticError('Energy audit failed')
    return stress, dict(work_J_m3=work.sum(),loss_J_m3=loss.sum(),
                        storage_change_J_m3=stored[-1]-stored[0],balance_J_m3=residual)


def calibrate(train, mode):
    """Equal cylinder weight. QR compress full design before repeated subset NNLS."""
    if not train:
        raise ValueError('No training specimens')
    w = np.sqrt(np.concatenate([r.w for r in train])/len(train))
    b = np.concatenate([r.y for r in train])
    paths = [transform(r.e, mode) for r in train]
    springs = np.vstack([np.column_stack([c*jac for c in cols])
                         for _,jac,cols in paths])
    fits = defaultdict(list)
    ids = list(range(springs.shape[1]))

    def reduce(arms):
        a = np.column_stack([springs,*arms,b])*w[:,None]
        return np.linalg.qr(a,mode='r')

    def estimate(name, reduced, which=(), times=(), scale=None):
        idx = ids+[len(ids)+j for j in which]
        k, err = nnls(reduced[:,idx],reduced[:,-1])
        if not np.isfinite(k).all() or min(k) < 0 or not np.isfinite(err):
            raise ArithmeticError('Bad NNLS solution')
        # Remove zero-stiffness arms and their unidentifiable times.
        keep = [(t,a) for t,a in zip(times,k[len(ids):]) if a>0]
        fits[name].append(dict(coordinate=mode, K_Pa=[*k[:len(ids)],*[a for _,a in keep]],
                               tau_s=[t for t,_ in keep],scale=scale if keep else None,fit_Pa=err))

    constant = []
    for tau in TAU:
        states = [history(x, np.diff(r.t), tau)[:2] for r,(x,_,_) in zip(train,paths)]
        q = np.concatenate([v[0]*xy[1] for v,xy in zip(states,paths)])
        p = np.concatenate([v[1] for v in states])
        constant.append(q)
        reduced = reduce([q*np.exp(-p/s) for s in SCALES])
        for j,scale in enumerate(SCALES):
            estimate('soft',reduced,[j],[tau],scale)
    reduced = reduce(constant)
    estimate('spring',reduced)
    for i,tau in enumerate(TAU):
        estimate('one',reduced,[i],[tau])
    for i,j in combinations(range(len(TAU)),2):
        estimate('two',reduced,[i,j],[TAU[i],TAU[j]])
    fits['soft'] = fits['one'] + fits['soft']
    # Resolve exact nested cases toward fewer active mechanisms.
    fits['two'] = fits['one'] + fits['two']
    out = {}
    for name,candidates in fits.items():
        minimum = min(f['fit_Pa'] for f in candidates)
        best = next(f for f in candidates if f['fit_Pa'] <= minimum+64*np.spacing(minimum))
        direct = np.sqrt(np.mean([np.sum(r.w*(predict(r,best,False)[0]-r.y)**2) for r in train]))
        if not np.isclose(direct,best['fit_Pa'],atol=1.e-8,rtol=1.e-8):
            raise ArithmeticError('QR verification failed')
        out[name] = best, [f for f in candidates if f['fit_Pa'] <= best['fit_Pa']*1.01]
    return out


def span(values):
    return [float(min(values)),float(max(values))]


def envelope(fits):
    active = [[t for t,k in zip(f['tau_s'], f['K_Pa'][len(f['K_Pa'])-len(f['tau_s']):]) if k>0]
              for f in fits]
    scales = sorted({f['scale'] for f,a in zip(fits,active) if a and f['scale'] is not None})
    return dict(trials=len(fits), active_arms=span([len(a) for a in active]),
                fastest_s=span([min(a) for a in active if a]) if any(active) else None,
                slowest_s=span([max(a) for a in active if a]) if any(active) else None,
                scale=scales, unconditioned=any(not a or f['scale'] is None for a,f in zip(active,fits)))
