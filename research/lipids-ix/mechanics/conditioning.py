"""Reversal experiment. See PLAN.md and README.md for data rights, split and limitations."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import sys
from zipfile import ZipFile

import numpy as np
from scipy.optimize import nnls

HERE = Path(__file__).resolve().parent
OLD = HERE.parents[1] / 'lipids-viii' / 'porous'
sys.path.insert(0, str(OLD))
import cycles
from sensitivity import chord_areas, compare

SCALES = (.005, .01, .02, .04, .08, .16, .32)
GROUPS = (*cycles.GROUPS, 'OHA')
OPTIONS = ('linear', 'split', 'slider', 'maxwell', 'slider-spring', 'slider-peak',
           'maxwell-spring', 'maxwell-peak')
NOTICE = ('Data adapted from Faber et al. (2026) DOI ' + cycles.DOI +
          ' CC BY 4.0 https://creativecommons.org/licenses/by/4.0/ . '
          'Selection, tare, reconstruction, fitting, holdout scoring and visualisation by Gastronomica.')


def arm(e, a, mode):
    """Stress, stored energy, dissipation per step for unit additional stiffness."""
    if (mode not in ('spring', 'peak') or not (a > 0 and math.isfinite(a))
            or e.ndim != 1 or len(e)<2 or not np.isfinite(e).all()):
        raise ValueError('Invalid extra arm')
    p = np.maximum.accumulate(abs(e)) if mode == 'peak' else abs(e)
    d = np.hypot(a, p)
    q = e * (a / d)
    # Evaluate d - a by rationalisation at small strain.
    r = p * p / (d + a)
    stored = .5 * q * e if mode == 'peak' else a * r
    loss = np.diff((a / 2) * (r * r / d)) if mode == 'peak' else np.zeros(len(e)-1)
    if not np.isfinite(q).all() or not np.isfinite(stored).all() or not np.isfinite(loss).all():
        raise ArithmeticError("Unrepresentable state")
    return q, stored, loss


def first(r):
    end = r.boundaries[1]
    return cycles.Trace(r.specimen, r.t[:end+1], r.e[:end+1], r.y[:end+1],
                        r.boundaries[:2], r.gaps[r.gaps < end], {})


def fit_all(training):
    ts = [first(r) for r in training]
    w = np.sqrt(np.concatenate([r.weights(0) for r in ts]) / len(ts))
    b = np.concatenate([r.y for r in ts]) * w
    extras = {(mode, a): np.concatenate([arm(r.e, a, mode)[0] for r in ts])
              for mode in ('spring', 'peak') for a in SCALES}
    best = {}
    for model, params in cycles.GRIDS.items():
        x = np.vstack([np.column_stack(cycles.springs(r.e, model)) for r in ts])
        candidates = [(model, '', None)]
        if params[0] is not None:
            candidates.extend((model+'-'+kind, kind, a) for kind, a in extras)
        for par in params:
            cols = [x]
            if par is not None:
                cols.append(np.concatenate([cycles.history(r.e, np.diff(r.t), model, par)[0] for r in ts]))
            for name, kind, a in candidates:
                basis = cols if not kind else cols + [extras[kind, a]]
                design = np.column_stack(basis) * w[:, None]
                k, score = nnls(design, b)
                if not np.isfinite(k).all() or k.min() < 0 or not math.isfinite(score):
                    raise ArithmeticError('Fit failed')
                if name not in best or score < best[name]['fit_Pa']:
                    best[name] = dict(fit_Pa=score, parameter=par, a=(a if k[-1] else None), stiffness_Pa=k.tolist())
    return best


def predict(r, name, fit):
    model, _, mode = name.partition('-')
    k = fit['stiffness_Pa']
    base = dict(parameter=fit['parameter'], stiffness_Pa=k[:-1] if mode else k)
    stress, work, loss = cycles.predict(r, model, base)
    if mode and k[-1]:
        q, stored, d = arm(r.e, fit['a'], mode)
        if np.min(d) < -1e-12 or np.min(stored) < 0:
            raise ArithmeticError('Nonpassive arm')
        stress += k[-1] * q
        loss += k[-1] * d
        work += k[-1] * (np.diff(stored) + d)
    if (not np.isfinite(stress).all() or not np.isfinite(work).all()
            or not np.isfinite(loss).all() or np.min(loss) < -1e-9):
        raise ArithmeticError('Invalid total')
    return stress, work, loss


def sample(r, y):
    peak_c, peak_t = [], []
    for i, j in zip(r.boundaries[:-1], r.boundaries[1:]):
        peak_c.append(float(y[i + np.argmax(r.e[i:j+1])]))
        peak_t.append(float(y[i + np.argmin(r.e[i:j+1])]))
    return dict(area=chord_areas(r, y), compression=peak_c, tension=peak_t)


def residual(r, name, fit):
    y, work, loss = predict(r, name, fit)
    mse = [float(np.sum((r.y-y)**2 * r.weights(i))) for i in range(3)]
    return dict(**sample(r,y), mse=mse, work_J_m3=work.sum(), loss_J_m3=loss.sum())


def score(details, name, unit):
    scores = []
    for specimen in unit:
        x = details[specimen]
        pred, obs = x[name], x['observed']
        item = dict(mse=pred['mse'])
        for field in ('area','compression','tension'):
            err = [a - b for a,b in zip(pred[field],obs[field]) if b is not None]
            item[field+'_MAE'] = np.mean(np.abs(err))
            for label, j in [('21',1),('32',2)]:
                if None in obs[field][j-1:j+1]:
                    continue
                dp = pred[field][j]-pred[field][j-1]
                do = obs[field][j]-obs[field][j-1]
                item[field+label+'_MAE'] = abs(dp-do)
                item[field+label+'_observed'] = do
                item[field+label+'_predicted'] = dp
                item[field+label+'_sign'] = int(np.sign(dp)==np.sign(do))
        scores.append(item)
    out = {'held_RMSE_Pa': math.sqrt(np.mean([s['mse'] for s in scores]))}
    out['area32_support'] = sum('area32_MAE' in s for s in scores)
    for k in sorted(set().union(*scores)-{'mse'}):
        out[k] = float(np.mean([s[k] for s in scores if k in s]))
    return out


def analysis(data, known=None):
    if len(data) < 3 or len(set(r.specimen for r in data)) != len(data):
        raise ValueError('Check specimen coverage')
    cut = len(data)-math.ceil(len(data)/3)
    scoring = [r.specimen for r in data[cut:]]
    fits = fit_all(data[:cut])
    details = {}
    for r in data:
        details[r.specimen] = dict(observed=sample(r, r.y), **{
            name:residual(r, name, fit) for name,fit in fits.items()})
    scores = {}
    for name, fit in fits.items():
        sc = score(details, name, scoring)
        sc['repeat_RMSE_Pa'] = float(np.sqrt(np.mean([details[r.specimen][name]['mse'][1:] for r in data[:cut]])))
        if known and name in cycles.GRIDS:
            ref = known['models'][name]
            compare(sc['held_RMSE_Pa'], ref['scores']['withheld']['mse_RMSE_Pa'])
            compare(sc['repeat_RMSE_Pa'], ref['scores']['repeat']['mse_RMSE_Pa'])
            compare(fit['fit_Pa'], ref['fit']['fit_RMSE_Pa'])
            if fit['parameter'] != ref['fit']['parameter']:
                raise AssertionError('Historical parameter selection failed')
        scores[name] = sc
    return dict(held=scoring, fits=fits, scores=scores, per_unit=details,
                protocol={r.specimen:r.info for r in data})


def rejection(z, name):
    # Diagnose a refusal. No refit and no relaxation of the old rule.
    with z.open(name) as f:
        f.readline()
        t, a, h = np.loadtxt(f, usecols=(0,1,5)).T
    e = 1-h/np.median(h[t<1])
    i = np.flatnonzero(np.diff((abs(e)>.099).astype(int))==1)[5]+1
    end = i + np.flatnonzero(e[i:]>=-.001)[0] + 1
    span = np.ptp(a[:end])
    if not np.isfinite(span) or span < .0001:
        raise ValueError('Investigate refusal')
    return dict(file=name, encoder_range_rad=float(span))


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as f:
        for block in iter(lambda:f.read(1048576), b''):
            h.update(block)
    if h.hexdigest() != cycles.DIGEST:
        raise ValueError('Wrong deposit hash')


def read_all(z, stride):
    xs = {k:[] for k in GROUPS}
    refusals = []
    for name in sorted(z.namelist()):
        if not name.startswith('data_OHA-GEL_ADA-GEL_Alg/') or not name.endswith('.txt'):
            continue
        try:
            r = cycles.read(z,name,stride)
        except ValueError as err:
            if str(err)!='Unexpected history':
                raise
            refusals.append(rejection(z,name))
            continue
        key = next((k for k in cycles.GROUPS if k+'_Alg_HBSS/' in name), None)
        if key is None:
            if '20231017_OHA_40_00_GEL_3p75-3p75_15mTG_4h_D0/' not in name:
                raise ValueError('Unexpected additional group')
            key='OHA'
        xs[key].append(r)
    if len(refusals)!=16 or any(len(rs)!=5 for rs in xs.values()):
        raise ValueError('Unexpected eligible or excluded counts')
    return xs,refusals


def run(path, stride):
    digest(path)
    base = json.loads((OLD/'cycles.json').read_text())
    with ZipFile(path) as z:
        data, refusals = read_all(z,stride)
    result = dict(source=NOTICE, SHA256=cycles.DIGEST, stride=stride, exclusions=refusals, groups={})
    for g, rs in data.items():
        historical = base['groups'].get(g) if stride==24 else None
        v = analysis(rs, historical)
        result['groups'][g] = v
        print(g, v['held'],flush=True)
        for key in OPTIONS:
            m = v['fits'][key]
            s = v['scores'][key]
            print(key,*[round(z,3) for z in [m['fit_Pa'],s['repeat_RMSE_Pa'],s['held_RMSE_Pa'],
                   s['area21_predicted'],s['area21_MAE'],s['compression21_MAE'],s['tension21_MAE']]],
                  m['a'],m['parameter'],[round(z) for z in m['stiffness_Pa']],flush=True)
    return result


def main():
    p=argparse.ArgumentParser()
    p.add_argument('archive',type=Path)
    p.add_argument('output',type=Path)
    p.add_argument('--stride',choices=[1,24],default=24,type=int)
    args=p.parse_args()
    result=run(args.archive,args.stride)
    ref=HERE/('primary.json' if args.stride==24 else 'native.json')
    if ref.exists():
        compare(result,json.loads(ref.read_text()))
        print('All scores and fitted parameters match the published reference.')
    with args.output.open('x', encoding='utf-8') as f:
        json.dump(result,f,allow_nan=False,indent=2)
        f.write('\n')


if __name__=='__main__':
    main()
