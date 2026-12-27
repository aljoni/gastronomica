"""Make one support diagnostic, leaving the archived paired sections untouched."""
import argparse
import csv
import math
from pathlib import Path
import subprocess

G = 9.80665
ARMS = ('inherited', 'closed')


def check(test, message):
    if not test:
        raise ValueError(message)


def numeric(row):
    result = {k: float(v) for k, v in row.items() if k != 'arm'}
    check(all(math.isfinite(x) for x in result.values()), 'Nonfinite record')
    return result


def column(rows):
    out = {}
    for r in rows:
        k = (int(r['ring']), int(r['cell']))
        check(k not in out, 'Duplicate cell')
        out[k] = numeric(r)
    check(set(out) == {(i, j) for i in range(4) for j in range(16)}, 'Incomplete section')
    return out


def profile(rows, phase, folder):
    # Verify the two archived stills' source tables independently of the face probe.
    original = {}
    with (folder/phase/'geometry.csv').open(encoding='utf-8') as f:
        for r in csv.DictReader(f):
            if r['arm'] == 'closed' and float(r['s']) == 1200:
                original[int(r['ring']),int(r['cell'])] = numeric(r)
    check(original.keys() == rows.keys(), 'Archive differs')
    for key, r in rows.items():
        ref = original[key]
        for k in ('inner','outer','low','high','gap_low','gap_high'):
            check(abs(r[k+'_m']*1000 - ref[k+'_mm']) < 1e-10, 'Section coordinates differ')
        for k in ('pressure_Pa','dry_kg','liquid_kg','contact_m2'):
            check(r[k] == ref[k], 'Archived state differs')
    check(all(r['contact_m2'] == 0 for r in rows.values()), 'Wall force assumption changed')

    rings, solid = [], []
    edge = 0
    for i in range(4):
        basal = rows[i,0]
        a,b = basal['inner_m'],basal['outer_m']
        area = math.pi*(b*b-a*a)
        check(a == edge and b > a, 'Nonconforming radius')
        edge = b
        gauge = basal['pressure_Pa']-101325
        height = weight = 0
        for j in range(16):
            r = rows[i,j]
            l,p,q,h = (r[k+'_m'] for k in ('low','gap_low','gap_high','high'))
            check(l == height and l <= p <= q <= h and h > l, 'Nonconforming elevations')
            check(r['inner_m'] == a and r['outer_m'] == b, 'Ring shifts through thickness')
            if j == 0:
                check(q > p and abs((p-l)-(h-q)) < 1e-15, 'Basal face absent or asymmetric')
            weight += G*(r['dry_kg']+r['liquid_kg'])*(.5 if j == 0 else 1)
            for u,v in ((l,p),(q,h)):
                if u < v:
                    solid.append((i,u,v))
            height = h
        rings.append((a*1000,b*1000,area*1e6,gauge/1000,area*gauge,weight))
    check(abs(edge-.032) < 1e-15, 'Bore differs')
    # Purely geometric flood from z=0. All coincident vertical faces count, even
    # at broken but closed sites. Corner-only radial intersections do not count.
    seen = {(i,u,v) for i,u,v in solid if u == 0}
    while True:
        more = {(i,u,v) for i,u,v in solid if any(
            (i == j and (x == v or u == y)) or
            (abs(i-j) == 1 and min(v,y) > max(u,x)) for j,x,y in seen)} - seen
        if not more:
            break
        seen.update(more)
    connected = [any(i == j and u == rows[i,0]['gap_high_m'] for j,u,_ in seen) for i in range(4)]
    check(connected == [phase == 'VI']*4, 'Basal route changed')
    offset = rows[2,0]['gap_low_m']-rows[3,0]['gap_high_m']
    check((offset > 0) == (phase == 'VI'), 'Basal overlap changed')
    # Suppress raster seams only at exactly shared endpoints. Preserve all
    # openings, including positive gaps that project to less than one pixel.
    intervals = []
    for i,u,v in solid:
        reached = int((i,u,v) in seen)
        if intervals and (i,u,reached) == (intervals[-1][0],intervals[-1][2],intervals[-1][3]):
            intervals[-1][2] = v
        else:
            intervals.append([i,u,v,reached])
    return rings, offset*1000, [(i,u*1000,v*1000,w) for i,u,v,w in intervals]


def mechanical(path, rows):
    with path.open(encoding='utf-8') as f:
        base = [numeric(r) for r in csv.DictReader(f) if r['arm']=='closed' and int(r['cell'])==0]
    check(sorted(r['ring'] for r in base) == list(range(4)), 'Incomplete face probe')
    names = ('spring_Pa','viscous_Pa','lateral_Pa','dead_Pa','reaction_Pa','mechanical_gauge_Pa')
    for r in base:
        c=rows[int(r['ring']),0]
        area=math.pi*(c['outer_m']**2-c['inner_m']**2)
        check(abs(area-r['post_area_m2']) < 1e-15 and r['pre_area_m2'] > 0, 'Area differs')
        check(abs((c['gap_high_m']-c['gap_low_m'])*area-r['gap_m3']) < 1e-16, 'Volume differs')
        check(abs(c['pressure_Pa']-101325-r['final_gauge_Pa']) < 1e-6, 'Final pressure differs')
        check(abs(c['face_stress_Pa']-r['spring_Pa']) < 1e-6, 'Spring term differs')
        check(abs(sum(r[k] for k in names[:4])-r['reaction_Pa']-r['mechanical_gauge_Pa']) < 1e-6,
              'Face identity failed')
    return [sum(r[k]*r['pre_area_m2'] for r in base) for k in names]


def run():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('results', type=Path)
    parser.add_argument('stills', type=Path)
    args = parser.parse_args()
    check(not (args.stills/'Support.png').exists(), 'Choose a fresh output location')
    selected = {arm: [] for arm in ARMS}
    with (args.results/'fields.csv').open(encoding='utf-8') as f:
        for r in csv.DictReader(f):
            if r['arm'] in ARMS and float(r['s']) == 1200:
                selected[r['arm']].append(r)
    data = []
    for arm, phase in zip(ARMS, ('V','VI')):
        rows = column(selected[arm])
        rings, offset, solid = profile(rows, phase, args.stills)
        data.extend(rings)
        data.append([offset,len(solid)])
        data.extend(solid)
    data.append(mechanical(args.results/'face-loads.csv', rows))
    stream='\n'.join(' '.join(map(str,row)) for row in data)+'\n'
    subprocess.run(['java','-Djava.awt.headless=true','-Xmx380m','--source','21',
                    str(Path(__file__).with_name('Support.java')),str(args.stills)],
                   input=stream,text=True,check=True)


if __name__ == '__main__':
    run()
