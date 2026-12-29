"""Analysis of locally entered measurements. No third-party tables or plots shipped."""
import csv
from itertools import product
import json
import math
from statistics import mean
import sys


def require(ok):
    if not ok:
        raise ValueError('Input incomplete or unsupported. See README for format and units.')


def table(source, header):
    rows = csv.reader(source)
    require(next(rows, None) == header.split(','))
    return list(rows)


def network(source):
    rows = table(source, 'material,s,network')
    data = []
    for material, value, presence in rows:
        s = float(value)
        require(material in ('M', 'A', 'B') and 0 < s < 1 and presence in ('0','1'))
        data.append((material,s,bool(int(presence))))
    require(len(set((m,s) for m,s,_ in data)) == len(data) == 12)
    def minimum(items):
        scores = []
        for t in [1.] + [s for _,s,_ in items]:
            scores.append(sum((s >= t) != p for _,s,p in items))
        return min(scores)
    groups = {}
    for material in 'MAB':
        sample = [r for r in data if r[0] == material]
        require(len(sample) == 4 and 0 < sum(p for _,_,p in sample) < 4)
        groups[material] = minimum(sample)
    gap = max(s for _,s,p in data if not p)-min(s for _,s,p in data if p)
    return dict(min_errors_universal=minimum(data), per_material_min=groups, inversion_gap=gap)


def loss(source):
    """Reserved for Acevedo et al., disc loss as percent of initial mass."""
    data = {}
    for w,g,y,d in table(source, 'wall_C,shear_s-1,loss_pct,nmr'):
        key = float(w),float(g)
        y = float(y)
        x = math.sqrt(float(d)) if d else None
        require(key not in data and 0 <= y <= 100 and (x is None or 0 < x < math.inf))
        data[key] = y,x
    require(set(data) == set(product((-10,0,20),(0,30,240))))
    train = [k for k in data if k[0] != 20]
    test = sorted(k for k in data if k not in train)
    def score(pred):
        return scores([p-data[k][0] for k,p in zip(test,pred)])
    report = dict(pooled=score([mean(data[k][0] for k in train)]*3),
                  shear=score([mean(data[k][0] for k in train if k[1] == g) for _,g in test]))
    if all(x is not None for y,x in data.values()):
        b = sum(data[k][0]*data[k][1] for k in train)/sum(data[k][1]**2 for k in train)
        report['conditional'] = score([b*data[k][1] for k in test])
    return report


def scores(errors):
    return dict(signed=errors, rmse=math.sqrt(mean(v*v for v in errors)))


def decode(x, y):
    # 7.8 px per PDF point, crop origin x 1150 y 3040. Independent axis ticks.
    require(205 <= x <= 1195 and 66 <= y <= 952)
    s = .1 * 4**((x-205)/908)
    log10_B_nm2 = 5-3*(y-66)/886
    return s, log10_B_nm2


def test_split(markers):
    decoded = [decode(x,y) for x,y in markers]
    (s1,y1),(s2,y2) = decoded[:2]
    slope = (y2-y1)/math.log10(s2/s1)
    def kc(s):
        return math.log10((1-s)**3/s**2)
    offset = ((y1-kc(s1)) + (y2-kc(s2)))/2
    rows = decoded[2:]
    return dict(constant=[(y1+y2)/2-y for s,y in rows],
                porosity=[offset+kc(s)-y for s,y in rows],
                power=[y1+slope*math.log10(s/s1)-y for s,y in rows]), slope


def permeability(source):
    series = {g:[] for g in 'MAB'}
    for g,x,y in table(source, 'material,x,y'):
        require(g in series)
        series[g].append((float(x),float(y)))
    metrics = {name:dict(signed=[], minima=[], maxima=[]) for name in ('constant','porosity','power')}
    exponents = {}
    for g,points in series.items():
        points.sort()
        require(len(points)==(4 if g=='M' else 3))
        require(all(b[0]-a[0]>12 for a,b in zip(points,points[1:])))
        base,exponents[g] = test_split(points)
        # Independent +/- 6 px corners on each mark in both axes (2 px at 2.6).
        # Pool group extrema of sum of squared log errors, preserving shared fit.
        envelope = {k:[] for k in metrics}
        for shifts in product((-6,6), repeat=2*len(points)):
            moved = [(x+shifts[2*i],y+shifts[2*i+1]) for i,(x,y) in enumerate(points)]
            values, _ = test_split(moved)
            for k,v in values.items():
                envelope[k].append(sum(e**2 for e in v))
        for k,d in metrics.items():
            d['signed'].extend(base[k])
            d['minima'].append(min(envelope[k]))
            d['maxima'].append(max(envelope[k]))
    output = dict(calibration_exponents=exponents)
    for k,d in metrics.items():
        v = d['signed']
        output[k] = dict(**scores(v), worst_factor=10**max(map(abs,v)),
                         perturbation_rmse_range=[math.sqrt(sum(d[key])/len(v)) for key in ('minima','maxima')])
    return output


if __name__ == '__main__':
    require(len(sys.argv) == 2 and sys.argv[1] in ('network','permeability','loss'))
    cmd = {'network':network,'permeability':permeability,'loss':loss}[sys.argv[1]]
    print(json.dumps(cmd(sys.stdin), indent=2, allow_nan=False))
