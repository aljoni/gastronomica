"""Test a dissipative series element against the printed frequency fits, without fitting amplitude."""
import json
import math
import runpy
import sys
from pathlib import Path

# Preserve the eight previous slope and uncertainty rows. Also test Table 4's
# loss / storage prefactor ratio at 1 Hz, and the radians-per-second alternative.
SLOPES = runpy.run_path(str(Path(__file__).resolve().parents[1]/'lipids-iii/halloumi.py'))['SLOPES']
K = {6.53:(72050,22223), 6.41:(79864,23693), 5.97:(68229,21015),
     5.82:(66229,21056), 5.48:(54259,16461), 5.33:(40666,13231),
     4.69:(208576,76326), 4.40:(215525,78731)}
F0, F1 = .1, 100.
BAND = F1/F0


def check(ok, msg):
    if not ok:
        raise ArithmeticError(msg)


def series(alpha, x, f):
    # G* / Gs via dimensionless complex compliance
    if not (0 < alpha < 1 and x > 0 and F0 <= f <= F1):
        raise ValueError('invalid element or frequency')
    return 1 / (1 + (1j * f/F0)**(-alpha)/x)


def match(p, q):
    """Construct an element matching the two endpoint ratios. No uniqueness claim."""
    if not 0 < q < p < 1:
        raise ValueError('series candidate requires decreasing loss tangent')
    r = BAND**(q-p)
    def point(a):
        c = math.cos(math.pi*a/2)
        x = c*(1-r)/(r*BAND**a-1)
        loss = series(a,x,F1).imag / series(a,x,F0).imag
        return x, math.log(loss)/math.log(BAND)
    low, high = p, .999
    check(low < high and point(low)[1] < q < point(high)[1], 'no bracket')
    for _ in range(60):
        mid = (low+high)*.5
        if point(mid)[1] < q:
            low = mid
        else:
            high = mid
    x = point(mid)[0]
    first, last = [series(mid,x,f) for f in (F0,F1)]
    check(abs(last.real/first.real-BAND**p)<1e-11, 'storage mismatch')
    check(abs(last.imag/first.imag-BAND**q)<1e-11, 'loss mismatch')
    return mid, x


def evaluate(ph,p,sp,q,sq):
    a,x = match(p,q)
    tau = 1000.  # Design time, far outside the frequency band.
    initial = series(a,x,F0)
    penalty = [0., 0.]
    max_diff = 0.
    for i in range(49):
        f = F0 * BAND**(i/48)
        m = series(a,x,f)
        magnitude = x*(f/F0)**a
        u = magnitude*math.cos(math.pi*a/2)
        v = magnitude*math.sin(math.pi*a/2)
        check(abs(m-complex(u+magnitude*magnitude,v)/(1+2*u+magnitude*magnitude))<1e-14,
              'closed form discrepancy')
        slow = 1/(1/m + 1/(1j*math.tau*f*tau))
        check(min(m.real, m.imag, slow.real, slow.imag)>0, 'passivity')
        change = abs(m-slow)/abs(m)
        check(change<=1/(math.tau*f*tau), 'hidden dashpot bound')
        max_diff = max(change,max_diff)
        for j,r in enumerate((m.real/initial.real/(f/F0)**p, m.imag/initial.imag/(f/F0)**q)):
            penalty[j] = max(penalty[j],abs(r-1))
    unit = series(a,x,1)
    tan = unit.imag/unit.real
    k,l = K[ph]
    boxes = [(p+s*(sp+.0001), q+t*(sq+.0001)) for s in (-1,1) for t in (-1,1)]
    corners = [match(j,h)[0] for j,h in boxes if j>h]
    return dict(pH=ph, p=p,q=q, alpha=a, x_at_0p1Hz=x,
                compatible_sensitivity_corners=len(corners), corner_alpha=corners,
                tan_1Hz=tan, fit_tan_1Hz_if_Hz=l/k, fit_tan_1Hz_if_rad_s=l/k*math.tau**(q-p),
                relative_error_Hz=tan*k/l-1, relative_error_rad_s=tan*k/l/math.tau**(q-p)-1,
                max_relative_curve_departure=penalty, max_relative_dashpot_change=max_diff)


def run():
    rows = [evaluate(*s) for s in SLOPES]
    check(len(rows)==8, 'source inventory')
    for pq in ((.1,.1),(.1,.2),(.1,0)):
        try:
            match(*pq)
        except ValueError:
            continue
        raise ArithmeticError('invalid slopes accepted')
    return dict(version='halloumi-series/1',role='DERIVED',source='10.1016/j.fochx.2025.103341 Table 4',
                frequency_Hz=[F0,F1],sweep_C=25,strain=.001,comparison_points=49,
                design_time_s=1000,rows=rows,
                scope='Endpoint ratios of fitted laws only. No raw data, fit covariance or validation.')


if __name__ == '__main__':
    with (Path(sys.argv[1])/'cheese-iv.json').open('x') as output:
        print(json.dumps(run(),allow_nan=False,indent=2,sort_keys=True),file=output)
