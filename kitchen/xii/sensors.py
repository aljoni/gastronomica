"""Local observability at a specified launch. Prospective scales, no experimental data."""
import csv
import math
from pathlib import Path

PARAMS = ('film_access', 'film_speed', 'drop_access', 'drop_speed', 'radius',
          'conductivity', 'leak', 'capacity')
CHANNELS = dict(gauge_Pa=250, gas_C=1, film_C=1, drop_C=1, drop_mg=.05,
                film_mg=.05, air_in_mg=.05, vapor_out_mg=.05)
TIMES = (.05, .1, .25, .5, 1., 2., 5., 10.)


def demand(ok, message):
    if not ok:
        raise ValueError(message)


def singular_values(matrix):
    """Small one-sided Jacobi SVD. Check convergence and preservation of trace."""
    columns = [list(c) for c in zip(*matrix)]
    def dot(x, y):
        return math.fsum(a*b for a, b in zip(x, y))
    energy = sum(dot(u, u) for u in columns)
    for _ in range(100):
        complete = True
        for i, u in enumerate(columns):
            for v in columns[i+1:]:
                a, b, c = dot(u, u), dot(v, v), dot(u, v)
                if min(a, b) < energy*1e-26 or abs(c) < 1e-13*math.sqrt(a*b):
                    continue
                complete = False
                tau = (b-a)/(2*c)
                t = math.copysign(1., tau)/(abs(tau)+math.sqrt(1+tau*tau))
                x = 1/math.sqrt(1+t*t)
                y = t*x
                for j, (f, g) in enumerate(zip(u, v)):
                    u[j], v[j] = x*f-y*g, y*f+x*g
        if complete:
            break
    demand(complete, 'Rotation limit')
    values = sorted((math.sqrt(dot(u, u)) for u in columns), reverse=True)
    demand(abs(sum(s*s for s in values)-energy)<1e-9*energy, 'Spectrum discrepancy')
    return values


def analyse(dest):
    # Singular values 5 and 0 for rank one, then 4 and 3 for perpendicular columns.
    for rows, expected in [([[1.8, 2.4], [2.4, 3.2]], (5, 0)),
                           ([[0, 4], [3, 0]], (4, 3))]:
        demand(all(abs(x-y)<1e-12 for x, y in zip(singular_values(rows), expected)), 'Benchmark')
    observations = {}
    with (dest/'perturbations.csv').open(encoding='utf8') as data:
        for row in csv.DictReader(data):
            key = (float(row['dt_us']), float(row['relative_increment']), row['parameter'],
                   float(row['factor']), round(float(row['ms']), 4))
            demand(key not in observations, 'Duplicate sample')
            observations[key] = {key: float(row[key]) for key in CHANNELS}
    demand(len(observations)==1176, 'Perturbation grid missing')
    with (dest/'design.csv').open('x', newline='', encoding='utf8') as f, \
         (dest/'derivatives.csv').open('x', newline='', encoding='utf8') as g:
        spec = csv.writer(f, lineterminator='\n')
        derivatives = csv.writer(g, lineterminator='\n')
        spec.writerow(['dt_us','epsilon','schedule','samples','local_rank','above_scale',
                       'peak_product_defect','peak_radius_defect','raw_first_forbidden']+['gain_'+str(j+1) for j in range(8)])
        derivatives.writerow(['dt_us','epsilon','ms','field','scale']+list(PARAMS))
        for dt in (5., .625, .15625):
            for eps in (.015625, .00390625, .0009765625):
                jacobian, unconstrained = {}, {}
                mismatch, product = [], []
                for time in TIMES:
                    for key, unit in CHANNELS.items():
                        def diff(parameter):
                            def get(sign):
                                return observations[dt, eps, parameter, 1+sign*eps, time][key]
                            return (get(1)-get(-1))/(2*eps)
                        raw = list(map(diff, PARAMS))
                        derivatives.writerow([dt, eps, time, key, unit]+raw)
                        unconstrained[time,key] = [.1*v/unit for v in raw]
                        a, b, c, d, r, h, p, w = raw
                        product.append(.1*max(abs(a-b),abs(c-d))/unit)
                        mismatch.append(abs(r+d+2*h)*.1/unit)
                        # Chain rule for products. Avoid promoting O(eps^2)
                        # truncation error in the radius column to a sixth signal.
                        jacobian[time, key] = [.1*v/unit for v in (b,b,d,d,-d-2*h,h,p,w)]
                demand(max(product)<1e-8,'Product derivative sensitivity')
                for name, times, channels, extras in [
                        ('pressure_1ms', (1.,), 1, []),
                        ('pressure_late', (5.,10.), 1, []),
                        ('pressure_series', TIMES, 1, []),
                        ('gas_and_film', TIMES, 3, []),
                        ('drop_thermal', TIMES, 4, []),
                        ('mass_and_leak', TIMES, 8, []),
                        ('plus_radius', TIMES, 8, [4]),
                        ('plus_access', TIMES, 8, [4,0,2])]:
                    matrix = [jacobian[t,k] for t in times for k in list(CHANNELS)[:channels]]
                    raw_matrix = [unconstrained[t,k] for t in times for k in list(CHANNELS)[:channels]]
                    # One independent 10% determination of each specified quantity.
                    for index in extras:
                        matrix.append([float(i==index) for i in range(8)])
                    raw_sv = singular_values(raw_matrix+matrix[len(raw_matrix):])
                    forbidden = raw_sv[5+len(extras)] if len(extras)<3 else 0.
                    sv = singular_values(matrix)
                    rank = sum(s>1e-7*sv[0] for s in sv)
                    demand(rank<=5+len(extras), 'Unexpected independent sensitivity')
                    spec.writerow([dt, eps, name, len(matrix), rank, sum(s>1 for s in sv),
                                   '%.7g'%max(product),'%.7g'%max(mismatch),'%.7g'%forbidden]+[('%.7g'%s if s>1e-10 else '0') for s in sv])
