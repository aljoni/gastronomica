"""Axial reversal benchmark against open mechanical records. See PLAN.md and README.md."""
from __future__ import annotations

import argparse
from dataclasses import dataclass
import hashlib
import json
from pathlib import Path
import re
from zipfile import ZipFile

import numpy as np
from scipy.optimize import nnls

DOI = '10.5281/zenodo.18171138'
DIGEST = '640cd0b3745083fe3a3e38f018d1ca448dc479bb6ff8397e1ae5026148b26621'
GROUPS = ('1p2', '0p6', '0p3')
GRIDS = {'linear': [None], 'split': [None],
         'maxwell': [2. ** (n / 2) for n in range(-6, 17)],
         'slider': [.005, .01, .02, .04, .06, .08, .10, .12, .14]}


@dataclass
class Trace:
    specimen: str
    t: np.ndarray
    e: np.ndarray
    y: np.ndarray
    boundaries: np.ndarray
    gaps: np.ndarray
    info: dict

    def weights(self, cycle):
        lo, hi = self.boundaries[cycle:cycle + 2]
        dt = np.diff(self.t)
        dt[:lo] = dt[hi:] = dt[self.gaps] = 0
        w = (np.r_[0., dt] + np.r_[dt, 0.]) / 2
        return w / w.sum()


def read(archive, name, stride, late_tare=False):
    specimen = re.search(r'B\d+-S\d+', name).group()
    geometry = archive.read(name[:-4] + '_geom.yaml').decode()
    radius = float(re.fullmatch(r'type: Cylinder\s+radius:\s*([.\dEe+-]+)\s*', geometry)[1])
    with archive.open(name) as f:
        if f.readline().split() != b'Time (s) Encoder (rad) Torque (Nm) Marker Normal force (N) Gap (um)'.split():
            raise ValueError('Unknown source format')
        t, a, force, h = np.loadtxt(f, usecols=(0, 1, 4, 5)).T
    h0 = np.median(h[t < 1])
    e = 1 - h / h0
    edges = np.flatnonzero(np.diff((abs(e) > .099).astype(int)) == 1)[:6] + 1
    if not np.array_equal(np.sign(e[edges]), [1, -1, 1, -1, 1, -1]):
        raise ValueError('Expected three alternating excursions')
    bounds = np.array([np.flatnonzero(e > .001)[0],
                       *[i + np.flatnonzero(e[i:] >= 0)[0] for i in edges[[1, 3]]],
                       edges[5] + np.flatnonzero(e[edges[5]:] >= -.001)[0]])
    stop = bounds[-1] + 1
    initial = (t < 1) if not late_tare else ((t >= t[bounds[0]] - 1.5) & (t < t[bounds[0]] - .5))
    f0 = np.median(force[initial])
    dt = np.diff(t[:stop])
    if (not np.isfinite([t[:stop], h[:stop], force[:stop], a[:stop]]).all()
            or not np.all(dt > 0) or np.ptp(a[:stop]) >= .0001 or not radius > 0
            or not (.149 < -np.min(e[:stop]) < .151 and .149 < np.max(e[:stop]) < .151)):
        raise ValueError('Unexpected history')
    gaps = np.flatnonzero(dt > .005)
    idx = np.unique(np.r_[np.arange(0, stop, stride), gaps, gaps + 1, bounds])
    info = dict(file=name, radius_m=radius, gap0_um=h0, tare_N=f0, times_s=t[bounds].tolist(),
                gap_intervals_s=[[t[i], dt[i], e[i+1]-e[i]] for i in gaps],
                encoder_range_rad=float(np.ptp(a[:stop])), native_rows=int(stop))
    return Trace(specimen, t[idx], e[idx], (force[idx] - f0) / (np.pi * radius**2),
                 np.searchsorted(idx, bounds), np.searchsorted(idx, gaps), info)


def history(e, dt, model, parameter):
    """Dimensionless branch strain, per-step work and dissipation per Pa of stiffness."""
    de = np.diff(e)
    q = np.zeros_like(e, dtype=float)
    if model == 'maxwell':
        tau = parameter
        a = -np.expm1(-dt / tau)
        v = de / dt
        b = tau * v * a
        for i, (decay, drive) in enumerate(zip(1 - a, b)):
            q[i + 1] = decay * q[i] + drive
        work = v * tau * (q[:-1] * a + v * (dt - tau * a))
        diss = work - np.diff(q**2) / 2
    elif model == 'slider':
        limit = parameter
        for i, inc in enumerate(de):
            # Ideal Coulomb return map. The plastic slip is explicitly accounted below.
            q[i+1] = max(-limit, min(limit, q[i] + inc))
        diss = limit * abs(de - np.diff(q))
        work = np.diff(q**2) / 2 + diss
    else:
        raise ValueError('Unknown memory model')
    return q, work, diss


def springs(e, model):
    if model == 'linear':
        return [e]
    return [np.maximum(e, 0.), np.minimum(e, 0.)]


def design(r, model, param):
    cols = springs(r.e, model)
    if param is not None:
        cols.append(history(r.e, np.diff(r.t), model, param)[0])
    return np.column_stack(cols)


def fit(train, model):
    # Restrict all calibration inputs and responses to the first cycle.
    x = [Trace(r.specimen, r.t[:n+1], r.e[:n+1], r.y[:n+1], r.boundaries[:2],
               r.gaps[r.gaps < n], {}) for r in train for n in [r.boundaries[1]]]
    w = np.sqrt(np.concatenate([r.weights(0) for r in x]) / len(x))
    b = np.concatenate([r.y for r in x]) * w
    candidates = []
    for param in GRIDS[model]:
        a = np.vstack([design(r, model, param) for r in x]) * w[:, None]
        k, error = nnls(a, b)
        candidates.append(dict(parameter=param, stiffness_Pa=k.tolist(), fit_RMSE_Pa=error))
    return min(candidates, key=lambda c: c['fit_RMSE_Pa']), candidates


def predict(r, model, params):
    k = params['stiffness_Pa']
    s = springs(r.e, model)
    stress = sum(a*b for a,b in zip(k,s))
    stored = sum(a*b**2 / 2 for a,b in zip(k,s))
    work = np.diff(stored)
    loss = np.zeros_like(work)
    if params['parameter'] is not None:
        q, w, d = history(r.e, np.diff(r.t), model, params['parameter'])
        stored += k[-1] * q**2 / 2
        stress += k[-1] * q
        work += k[-1] * w
        loss += k[-1] * d
    if np.min(loss) < -1e-9 or abs(work.sum() - stored[-1] + stored[0] - loss.sum()) > 1e-7:
        raise ValueError('Energy audit failed')
    return stress, work, loss


def assess(r, model, params, cycle):
    stress, work, loss = predict(r, model, params)
    i,j = r.boundaries[cycle:cycle+2]
    de = np.diff(r.e)
    dt = np.diff(r.t)
    intervals = np.zeros_like(de, dtype=bool)
    intervals[i:j] = True
    intervals[r.gaps] = False
    w = r.weights(cycle)
    comp = (np.abs(r.e[1:])+np.abs(r.e[:-1])) / 2
    outward = np.diff(abs(r.e)) > 0
    err = (stress-r.y)**2
    def segment(mask):
        m = intervals & mask
        return np.average(((err[1:] + err[:-1])/2)[m], weights=dt[m])
    obs_work = np.sum((((r.y[1:] + r.y[:-1]) / 2) * de)[intervals])
    pred_work = np.sum(work[intervals])
    return dict(mse=np.sum(err*w), out=segment((comp < .149) & outward),
                back=segment((comp < .149) & ~outward), tip=segment(comp >= .149),
                observed_work=obs_work, predicted_work=pred_work,
                modeled_loss=loss[i:j].sum(), complete=bool(intervals[i:j].all()))


def summary(rows):
    out = {key + '_RMSE_Pa':float(np.sqrt(np.mean([r[key] for r in rows])))
           for key in ('mse','out','back','tip')}
    full = [r for r in rows if r['complete']]
    out.update(cycles=len(rows), complete=len(full),
               work_MAE_J_m3=np.mean([abs(r['observed_work']-r['predicted_work']) for r in full]),
               mean_observed_work_J_m3=np.mean([r['observed_work'] for r in full]),
               mean_model_loss_J_m3=np.mean([r['modeled_loss'] for r in full]))
    return out


def evaluate(archive, group, stride=24, late_tare=False):
    names = sorted(n for n in archive.namelist() if n.startswith('data_OHA-GEL_ADA-GEL_Alg/')
                   and group+'_Alg_HBSS/' in n and n.endswith('.txt'))
    data = [read(archive,name,stride,late_tare) for name in names]
    if len(data) != 5 or len({r.specimen for r in data}) != 5:
        raise ValueError('Unexpected specimen coverage')
    experiments = {}
    for model in GRIDS:
        best, profile = fit(data[:3], model)
        rows = {'train':[], 'repeat':[], 'withheld':[]}
        detail = {}
        for i,r in enumerate(data):
            detail[r.specimen] = []
            for cycle in range(3):
                m = assess(r, model, best, cycle)
                subset = 'withheld' if i >= 3 else ('train' if cycle == 0 else 'repeat')
                rows[subset].append(m)
                detail[r.specimen].append(m)
        experiments[model] = dict(fit=best, grid=profile, scores={k:summary(v) for k,v in rows.items()},
                                  per_cycle=detail)
    return dict(info={r.specimen:r.info for r in data}, models=experiments)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('archive', type=Path)
    p.add_argument('output',type=Path)
    p.add_argument('--stride',type=int,default=24,help='1 for native cadence')
    p.add_argument('--late-tare',action='store_true')
    args = p.parse_args()
    if not 1 <= args.stride <= 100:
        p.error('Only strides 1–100 supported')
    h = hashlib.sha256()
    with args.archive.open('rb') as f:
        for block in iter(lambda: f.read(1048576), b''):
            h.update(block)
    if h.hexdigest() != DIGEST:
        p.error('Source archive checksum mismatch')
    with ZipFile(args.archive) as z:
        data = {g:evaluate(z,g,args.stride,args.late_tare) for g in GROUPS}
    for g,v in data.items():
        for key, model in v['models'].items():
            print(g, key, model['fit']['parameter'],
                  *(round(s['mse_RMSE_Pa'],2) for s in model['scores'].values()))
    result = dict(source='Derived by Gastronomica from Faber et al. (2026) ' + DOI +
                  ' licensed CC BY 4.0, https://creativecommons.org/licenses/by/4.0/',
                  SHA256=DIGEST, stride=args.stride, late_tare=args.late_tare, groups=data)
    with args.output.open('x', encoding='utf-8') as f:
        json.dump(result, f, allow_nan=False, indent=2)
        f.write('\n')


if __name__ == '__main__':
    main()
