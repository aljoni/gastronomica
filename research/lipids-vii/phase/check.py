"""Lipids VII. Can a whole-lot phase curve follow selective withdrawal?

A bookkeeping counterexample. Dimensionless imposed extraction exposure,
no physical kinetic law, no extrapolation and no changes to scientific solvers.
"""
import csv
import json
import math
from pathlib import Path
import sys

# Same published AMF-2024/dsc/1 knots as the unchanged Lipids I reference.
KNOTS = ((10, .4240, .4907), (20, .1389, .1487),
         (30, .0271, .0110), (35, .0023, .0001))
SCALE_J_G = 61.96
EXPOSURE = 5.0
SPLITS = (1, 2, 4, 16, 64, 256, 1024)
TOL = 2e-12


def require(test, reason):
    if not test:
        raise ValueError(reason)


def trial(solid, exposure, n, reset):
    """One mass unit, initially partitioned and tagged. No conversion allowed.

    The intentionally rejected reset case reimposes the parent solid
    fraction on the residue after each sub-transfer. Never use for release.
    """
    require(0 <= solid <= 1 and 0 <= exposure <= EXPOSURE, 'invalid challenge')
    require(isinstance(n, int) and n >= 1, 'invalid partition count')
    take = -math.expm1(-exposure/n)
    liquid = 1 - solid
    c, l, collected = solid, liquid, 0.
    worst_mass = 0.
    for _ in range(n):
        out = l * take
        l -= out
        collected += out
        if reset:
            remaining = c + l
            c, l = solid * remaining, liquid * remaining
        require(min(c, l, collected) >= 0, 'negative ledger')
        worst_mass = max(worst_mass, abs(math.fsum((l, c, collected)) - 1))
    expected = -math.expm1(n * math.log1p(-take*liquid)) if reset else -liquid*math.expm1(-exposure)
    require(abs(collected - expected) < TOL, 'series disagreement')
    require(worst_mass < TOL, 'total mass failed')
    if not reset:
        require(c == solid and abs(l+collected-liquid) < TOL, 'phase transfer failed')
    # A common specific excess Q for all withdrawn mass would hide this
    # mistake in the excess energy sum as well. The normalized residual
    # with that purely algebraic witness equals the total mass residual.
    return {'fraction_out': collected, 'crystal_deficit': solid-c,
            'worst_total_mass_residual': worst_mass}


def challenge(temp, solid, dsc):
    x = 1 - solid
    Q = SCALE_J_G*(KNOTS[0][2]-dsc)
    correct = [trial(solid, EXPOSURE, n, False) for n in SPLITS]
    failed = [trial(solid, EXPOSURE, n, True) for n in SPLITS]
    limit = -math.expm1(-x*EXPOSURE)
    require(abs(correct[0]['fraction_out'] - failed[0]['fraction_out']) < TOL,
            'first extraction must match')
    require(abs(failed[0]['crystal_deficit'] - solid*failed[0]['fraction_out']) < TOL,
            'hidden conversion check failed')
    require(all(a['fraction_out'] < b['fraction_out'] for a,b in zip(failed, failed[1:])),
            'reset trend')
    require(failed[-1]['fraction_out'] < limit, 'reset limit')
    require(abs(failed[-1]['fraction_out'] - limit) <
            abs(failed[-2]['fraction_out'] - limit), 'refinement')
    return {
        'temperature_C': temp,
        'initial_liquid_per_initial_lipid': x,
        'valid_frozen_phase_out': correct[0]['fraction_out'],
        'valid_max_mass_error': max(v['worst_total_mass_residual'] for v in correct),
        'rejected_reset_results_by_split': failed,
        'rejected_reset_out_limit': limit,
        'reset_limit_minus_all_initial_liquid': limit-x,
        'reset_limit_exposure_at_all_initial_liquid': -math.log(solid)/x,
        'initial_lot_excess_J_per_g_lipid': Q,
        'max_common_excess_energy_residual_J_per_g_initial': Q * max(
            v['worst_total_mass_residual'] for v in failed),
        # Instantaneous split on the initial lot only. Never recur the
        # alternative witness as a constitutive law on a changed composition.
        'VI_liquid_excess_witness_gap_J_per_g_drawn_at_first_split': Q/x-Q,
    }


def audit():
    if len(sys.argv) == 2:
        with Path(sys.argv[1]).open(encoding='utf-8', newline='') as src:
            rows = csv.reader(src)
            require(next(rows) == ['C', 'pNMR', 'DSC'], 'wrong archived header')
            require(tuple(tuple(map(float, row)) for row in rows) == KNOTS, 'baseline mismatch')
    elif len(sys.argv) != 1:
        raise ValueError('supply at most one Lipids I paths.csv')
    for n in SPLITS:
        for f in (0, 1, .25):
            for reset in (False, True):
                require(trial(f, 0, n, reset)['fraction_out'] == 0, 'no withdrawal')
        for f in (0, 1):
            a = trial(f, EXPOSURE, n, False)
            b = trial(f, EXPOSURE, n, True)
            require(abs(a['fraction_out'] - b['fraction_out']) < TOL, 'pure inventory')
    for args in ((-.1, 1, 1), (1.1, 1, 1), (.2, -1, 1), (.5, 1, 0)):
        try:
            trial(*args, False)
        except ValueError:
            continue
        raise AssertionError('invalid domain accepted')
    rows = [challenge(*r) for r in KNOTS]
    require([r['reset_limit_minus_all_initial_liquid'] > 0 for r in rows] ==
            [True, True, True, False], 'exhaustion check')
    return {'classification': 'analytical transfer challenge, not material release data',
            'units': 'mass per initial lipid mass except where specified',
            'dimensionless_exposure': EXPOSURE, 'subdivisions': SPLITS,
            'rows': rows}


if __name__ == '__main__':
    print(json.dumps(audit(), sort_keys=True, indent=2, allow_nan=False))
