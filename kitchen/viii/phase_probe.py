"""Postprocess chamber snapshots. This isolated energy test never edits the moving trajectory."""
import csv
from collections import defaultdict
from math import exp, sqrt
from pathlib import Path
import sys

RA, RV = 287.05, 461.5
CVA, CVV = 1006 - RA, 1735 - RV


def require(condition, message):
    if not condition:
        raise ValueError(message)


def psat(t):
    # Same IAPWS supplementary saturation equation as Core MoistureLaw.
    require(273.16 <= t < 647.096, 'saturation curve range')
    z = 1 - t / 647.096
    return 22064000 * exp(647.096 / t * (-7.85951783*z + 1.84408259*z*sqrt(z)
        - 11.7866497*z**3 + 22.6807411*z**3.5 - 15.9618719*z**4 + 1.80122502*z**7.5))


def gas_u(t, a, v):
    return a*(1006*(t-273.15)-RA*t) + v*(2674400+1735*(t-373.15)-RV*t)


def flash(t, a, v, volume):
    """Dry carrier, pure-water condensate, fixed volume, no wall heat or boundary work."""
    ratio = v * RV * t / (volume * psat(t))
    if ratio <= 1:
        return ratio, 0., t, 0.
    initial = gas_u(t, a, v)

    def trial(k):
        vapour = min(v, psat(k)*volume/(RV*k))
        return gas_u(k, a, vapour) + (v-vapour)*4180*(k-273.15) - initial, vapour

    lo, hi = t, min(t+100, 646.)
    require(trial(lo)[0] < 0 < trial(hi)[0], 'energy bracket')
    for _ in range(70):
        k = (lo+hi)/2
        if trial(k)[0] < 0:
            lo = k
        else:
            hi = k
    k = (lo+hi)/2
    residual, vap = trial(k)
    require(0 < vap < v and abs(residual) < 1e-10, 'adiabatic energy or mass')
    require(abs(vap*RV*k/volume - psat(k)) < 1e-6, 'final water pressure')
    return ratio, v-vap, k, ((a*RA+vap*RV)*k-(a*RA+v*RV)*t)/volume


def checks():
    require(abs(psat(373.15)-101418) < 2, 'boiling reference')
    t, volume = 345., 1e-6
    v = psat(t)*volume/(RV*t)
    require(flash(t, 1e-6, v/2, volume)[1:] == (0.,t,0.), 'unsaturated invariance')
    r, dm, tf, dp = flash(t, 1e-6, 2*v, volume)
    require(abs(r-2) < 1e-10 and 0 < dm < v and tf > t, 'warm on condensation')
    b = flash(t, 2e-6, 4*v, 2*volume)
    require(abs(b[1]-2*dm)<1e-16 and abs(tf-b[2])<1e-8 and abs(dp-b[3])<1e-6, 'scale')


def run(dst):
    checks()
    groups = defaultdict(list)
    with (dst/'pockets.csv').open() as f:
        for p in csv.DictReader(f):
            t = float(p['gas_C'])+273.15
            a, v = float(p['air_kg']),float(p['vapor_kg'])
            volume = (RA*a+RV*v)*t/float(p['pressure_Pa'])
            ratio, dm, tf, dp = flash(t,a,v,volume)
            groups[p['variant'],p['ms']].append((ratio,dm,tf-t,dp,int(p['id'])))
    with (dst/'phase.csv').open('x',newline='') as f:
        w = csv.writer(f,lineterminator='\n')
        w.writerow('variant ms pockets above_sat peak_id max_ratio isolated_liquid_mg max_warming_K min_dp_Pa max_dp_Pa'.split())
        for key,g in groups.items():
            values=[max(g)[0],sum(row[1] for row in g)*1e6,max(row[2] for row in g),
                    min(row[3] for row in g),max(row[3] for row in g)]
            w.writerow([*key,len(g),sum(row[0]>1 for row in g),max(g)[4],*[format(x,'.10g') for x in values]])
    print('Screened',sum(map(len,groups.values())),'gas states. Equilibrium challenge only.')


if __name__=='__main__':
    run(Path(sys.argv[1]))
