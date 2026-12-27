#!/usr/bin/env python3
"""Independent optional audit. Run python3 verify_fit.py SWEEP_DIRECTORY with NumPy.

Use the complex Maxwell modulus and direct SVD least squares on every nonempty
active subset. No production model, fitting code or normal equations are used.
The data are from Berk et al. (2026), doi:10.17113/ftb.64.02.26.9220,
Table 1 and digitised Figure 1b (CC BY 4.0). See Viscoelasticity.md for details.
"""
import argparse
import csv
import json
import platform
from pathlib import Path
import numpy as np


def rows(root, name, model=None):
    with (root / (name+'.csv')).open(newline='', encoding='utf-8') as f:
        return [r for r in csv.DictReader(f) if model is None or r['model'] == model]


def col(data, *keys):
    return np.array([[float(r[k]) for k in keys] for r in data]).T


def check(actual, expected, description, limit=1e-9):
    """Strict support and maximum relative difference. Zeros must agree exactly."""
    a, b = (np.asarray(x, dtype=float) for x in (actual, expected))
    if a.shape != b.shape or not np.isfinite(a).all() or not np.isfinite(b).all():
        raise ValueError(f'Invalid dimensions or value in {description}')
    if np.any((a == 0) != (b == 0)):
        raise ValueError(f'Zero mismatch in {description}')
    rel = np.max(np.abs((a-b)[b != 0]/b[b != 0]), initial=0.)
    if rel > limit:
        raise ValueError(f'{description} maximum relative error {rel:g} > {limit:g}')
    return rel


def kernel(w, tau):
    z = 1j * np.outer(w, tau)
    h = z/(1+z)
    return np.vstack((h.real, h.imag))


def design(w, tau, y):
    if not (y > 0).all():
        raise ValueError('The relative fit requires positive storage and loss')
    return kernel(w, tau) / y.reshape(-1, 1)


def kkt(a, g):
    # Gradient for 0.5 ||Ag-1||² in column-normalised coordinates.
    if not np.isfinite(g).all() or np.min(g) < 0:
        raise ValueError('Nonphysical spectrum')
    grad = a.T @ (a @ g - 1)
    d = grad / np.linalg.norm(a, axis=0)
    good = g > 0
    defect = max(np.max(np.abs(d[good]), initial=0.),
                 np.max(-d[~good], initial=0.), np.max(np.abs(g*grad)))
    if not np.isfinite(defect) or defect > 1e-10:
        raise ArithmeticError(f'KKT violation {defect:g}')
    return defect


def solve(a):
    n = a.shape[1]
    best = np.inf
    target = np.ones(a.shape[0])
    for mask in range(1, 1 << n):
        use = [j for j in range(n) if mask & (1 << j)]
        sub = a[:, use]
        g, _, rank, singular = np.linalg.lstsq(sub, target, rcond=None)
        if rank != len(use):
            raise ArithmeticError('Rank deficient active subset')
        if np.any(g < 0):
            continue
        residual = np.linalg.norm(sub @ g - target)
        if residual < best:
            best = residual
            weights = np.zeros(n)
            weights[use] = g
            condition = singular[0]/singular[-1]
    if not np.isfinite(best):
        raise ArithmeticError('No feasible solution')
    return weights, kkt(a, weights), condition


def rms(predicted, observed):
    return 100*np.sqrt(np.mean((predicted/observed-1)**2))


def verify(root):
    print(f'Independent complex-modulus SVD audit, Python {platform.python_version()}, NumPy {np.__version__}')
    omega = np.logspace(-1, 1, 81)
    table = np.array([36e3*omega**.277, 17e3*omega**.18])
    marks = sorted(rows(root, 'markers'), key=lambda r: float(r['omegaRadS']))
    w = omega[::4]
    check(col(marks, 'omegaRadS')[0], w, 'marker frequencies', 1e-12)
    y = 1e5*10**((1390.5-col(marks, 'storageY', 'lossY'))/419.5)
    check(y, col(marks, 'storagePa', 'lossPa'), 'marker scale', 1e-12)
    bands = np.minimum(np.arange(len(w))//4, 4)
    for model, slots, filename in (('five', 5, 'spectrum'), ('nine', 9, 'spectrum9')):
        tau = np.logspace(-2, 2, slots)
        a = design(omega, tau, table)
        g, defect, condition = solve(a)
        archived_tau, archived_g = col(rows(root, filename), 'tauS', 'modulusPa')
        check(tau, archived_tau, 'time grid', 1e-12)
        archived_defect = kkt(a, archived_g)
        g_gap = check(g, archived_g, 'Table 1 weights')
        record = json.loads((root/'coefficients.json').read_text(encoding='utf-8'))[model]
        check(tau, record['tauS'], 'JSON times', 1e-12)
        check(g, record['moduliPa'], 'JSON coefficients')
        freq = sorted(rows(root, 'frequencies', model), key=lambda r: float(r['omegaRadS']))
        check(omega, col(freq, 'omegaRadS')[0], 'sweep frequencies', 1e-12)
        check(table, col(freq, 'fitStoragePa', 'fitLossPa'), 'Table 1', 1e-12)
        fit = (kernel(omega, tau) @ g).reshape(2, -1)
        gap = check(fit, col(freq, 'storagePa', 'lossPa'), 'Table 1 response')
        check(fit[0]/fit[1], col(freq, 'ratio')[0], 'storage to loss ratio')
        print(f'{model}   active={np.count_nonzero(g)}/{slots}  cond2={condition:.3g}  '
              f'KKT(SVD, archived)=({defect:.3g}, {archived_defect:.3g})')
        print(f'  max relative modulus-coefficient gap={g_gap:.3g}  response gap={gap:.3g}')
        pred = sorted(rows(root, 'predictions', model), key=lambda r: float(r['omega']))
        check(w, col(pred, 'omega')[0], 'test frequency', 1e-12)
        check(bands, col(pred, 'block')[0], 'test band')
        check(y, col(pred, 'actualStoragePa', 'actualLossPa'), 'test observations', 1e-12)
        held = np.empty_like(y)
        for band in range(5):
            test = bands == band
            a = design(w[~test], tau, y[:, ~test])
            refit, defect, condition = solve(a)
            held[:, test] = (kernel(w[test], tau) @ refit).reshape(2, -1)
            print(f'  band={band}  train={sum(~test)}  test={sum(test)}  '
                  f'active={np.count_nonzero(refit)}  cond2={condition:.3g}  KKT={defect:.3g}')
        delta = check(held, col(pred, 'predictedStoragePa', 'predictedLossPa'), 'held-out modulus')
        print(f'  max relative held-out prediction gap={delta:.3g} over {held.size} moduli')
        for name, observed, calculated in (('metrics', table, fit), ('figure', y, fit[:, ::4]),
                                          ('markerPooled', y, held)):
            value = rms(calculated, observed)
            check([value], col(rows(root, name, model), 'bothRMSpercent')[0], name)
            print(f'  {name} joint RMS = {value:.8f}%')
    print('PASS   12 fits, 3252 active subsets, 84 held-out modulus predictions')


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('sweep', type=Path)
    verify(cli.parse_args().sweep)
