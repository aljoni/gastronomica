"""R2 Table 1. Conditional mechanism checks, no butter coefficients or assumed dwell time."""
import itertools
import json
import math

TABLE = [(9.5,50,51.5,3.0),(9.5,80,76.5,3.7),(.2,50,87.3,3.2),(.2,80,89.6,2.8)]


def serial(u, v):  # initial lipid normalised to 1, accessible u, conditional collection v
    if not (0 <= u <= 1 and 0 <= v <= 1):
        raise ValueError('invalid stage recovery')
    ledger = dict(inaccessible=1-u, accessible_uncollected=u*(1-v), receiver=u*v)
    if min(ledger.values()) < 0 or abs(math.fsum(ledger.values())-1)>1e-15:
        raise ArithmeticError(ledger)
    return ledger


def assay(grind, temp, percent, se):
    r=percent/100
    # Any u in [r,1] gives exactly the same endpoint with v=r/u.
    pairs=[serial(r,1),serial(math.sqrt(r),math.sqrt(r)),serial(1,r)]
    if any(abs(p['receiver']-r)>1e-15 for p in pairs):
        raise ArithmeticError(pairs)
    return dict(setting_mm=grind, extraction_C=temp, yield_pct_initial_fat=percent, se_pp=se,
                limiting_and_symmetric_witnesses=pairs)


def contrast(a,b,c,d):
    return (d-c)-(b-a)


def determinant(a,b,c,d):
    return a*d-b*c


def box(f):
    # A stress test on a rectangle of means ± one printed SE. No covariance assumed.
    bounds = [(y-e,y+e) for _,_,y,e in TABLE]
    possible = [f(*corner) for corner in itertools.product(*bounds)]
    return [min(possible),max(possible)]


centre = [row[2] for row in TABLE]
if not (math.isclose(contrast(*centre), -22.7) and box(contrast)[1] < 0 and box(determinant)[1]<0):
    raise ArithmeticError('recheck contrasts')
if serial(1,0)['accessible_uncollected']!=1 or serial(0,1)['inaccessible']!=1:
    raise ArithmeticError('limits')
for invalid in [-.01,1.01,math.nan]:
    try:
        serial(invalid,0)
    except ValueError:
        continue
    raise ArithmeticError('invalid stage accepted')
print(json.dumps(dict(schema='R2-endpoint/1', category='DERIVED',
           source='https://doi.org/10.1093/ps/80.4.496', table=1,
           reported_means_and_witnesses=[assay(*row) for row in TABLE],
           interaction_pp=contrast(*centre), determinant_pp_squared=determinant(*centre),
           one_SE_box_contrast_pp=box(contrast), one_SE_box_determinant_pp_squared=box(determinant),
           scope='Endpoint algebra only. Rectangle is a perturbation test, no confidence coverage. No rate or validation.'),
           allow_nan=False, sort_keys=True, indent=2))
