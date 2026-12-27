"""Measure exposed and overlapping slit edges in recorded Phase V sections.

Run after the independent field audit. No solver imports or hydraulic closure.
"""
import argparse
import csv
from math import fsum, isclose, isfinite, pi
from pathlib import Path

ATM, RIM = 101325., .030
PAIRS = ('closed', 'opened', 'exposed', 'exposed_door')
FIELDS = 'inner_m outer_m low_m high_m gap_low_m gap_high_m pressure_Pa'.split()


def check(condition, message):
    if not condition:
        raise ValueError(message)


def section(rings):
    slits = {(i, j): (r['gap_low_m'], r['gap_high_m'])
             for i, ring in enumerate(rings) for j, r in enumerate(ring)
             if r['gap_high_m'] > r['gap_low_m']}
    direct = set()
    links = {key: set() for key in slits}
    volumes = {}
    area = direct_abs = 0.
    widest = (0., -1, -1, -1, 0.)
    strongest = (0., 0., -1, -1, -1)
    widest_pair = (0., 0.)
    for (i, j), (lo, hi) in slits.items():
        r = rings[i][j]
        volumes[i, j] = pi*(r['outer_m']**2-r['inner_m']**2)*(hi-lo)
        for k, radius in ((i-1, r['inner_m']), (i+1, r['outer_m'])):
            if k < 0:
                continue  # centre line
            wall = k == len(rings)
            top = RIM if wall else rings[k][-1]['high_m']
            visible = max(0., hi-max(top, lo))
            if visible > 0:
                direct.add((i, j))
                area += visible*2*pi*radius
                direct_abs = max(direct_abs, abs(r['pressure_Pa']-ATM))
                widest = max(widest, (visible, i, j, k, radius))
            hidden = max(0., min(RIM, hi)-lo) if wall else 0.
            if not wall:
                for q, n in enumerate(rings[k]):
                    a, b = n['low_m'], n['high_m']
                    g, h = n['gap_low_m'], n['gap_high_m']
                    length = min(hi, h)-max(lo, g)
                    if length > 0:
                        links[i, j].add((k, q))
                        if k > i:  # count the inner face of a pair once
                            jump = abs(r['pressure_Pa']-n['pressure_Pa'])
                            strongest = max(strongest, (jump, length, i, j, q))
                            widest_pair = max(widest_pair, (length, jump))
                    hidden += fsum(max(0., min(y, hi)-max(x, lo))
                                   for x, y in ((a, g), (g, h), (h, b)))
            check(abs(hidden+visible-(hi-lo)) < 1e-14, 'Incomplete slit face')
    for g, neighbours in links.items():
        check(all(g in links[h] for h in neighbours), 'Asymmetric adjacency')
    reachable = set(direct)
    frontier = list(direct)
    while frontier:
        fresh = links[frontier.pop()]-reachable
        frontier.extend(fresh)
        reachable.update(fresh)
    total = fsum(volumes.values())
    exposed = fsum(volumes[g] for g in sorted(direct))
    potential = fsum(volumes[g] for g in sorted(reachable))
    check(0 <= exposed <= potential <= total, 'Inconsistent geometric volumes')
    return dict(slits=len(slits), direct=len(direct), reachable=len(reachable),
                total_ml=total*1e6, direct_ml=exposed*1e6, reachable_ml=potential*1e6,
                area_mm2=area*1e6, peak_height_mm=widest[0]*1e3, from_ring=widest[1],
                cell=widest[2], next_ring=widest[3], radius_mm=widest[4]*1e3,
                direct_gauge_abs_Pa=direct_abs, pair_jump_Pa=strongest[0],
                pair_height_mm=strongest[1]*1e3, inner_ring=strongest[2],
                inner_cell=strongest[3], outer_cell=strongest[4],
                max_overlap_mm=widest_pair[0]*1e3, jump_at_max_overlap_Pa=widest_pair[1])


def self_test():
    # Manufactured intervals in a pair of annuli. No experimental observations.
    def cell(i, low, high):
        return dict(inner_m=i*.01, outer_m=(i+1)*.01, low_m=0., high_m=.04 if i == 0 else .02,
                    gap_low_m=low, gap_high_m=high, pressure_Pa=ATM+100+400*i)
    a = [cell(0, .015, .025)]
    r = section([a, [cell(1, .010, .017)]])
    check((r['direct'], r['reachable'], r['pair_jump_Pa']) == (1, 2, 400.), 'Indirect path')
    check(abs(r['area_mm2']-100*pi) < 1e-10 and abs(r['direct_ml']-pi) < 1e-12,
          'Cylinder edge or slit inventory')
    check(abs(r['pair_height_mm']-2) < 1e-12 and r['reachable_ml'] == r['total_ml'], 'Overlap')
    r = section([a, [cell(1, .010, .015)]])
    check(r['reachable'] == 1 and r['inner_ring'] == -1, 'Endpoint contact')
    r = section([[cell(0, .02, .035)]])
    check(abs(r['peak_height_mm']-5) < 1e-12 and r['next_ring'] == 1, 'Rim')


def read(path):
    with path.open(encoding='utf-8', newline='') as f:
        yield from csv.DictReader(f, strict=True)


def sample(fields, arm, t, i, j):
    row = next(fields, None)
    check(row and (row['arm'], int(row['s']), int(row['ring']), int(row['cell'])) ==
          (arm, t, i, j), 'Missing or reordered cell')
    a = {k: float(row[k]) for k in FIELDS}
    check(all(isfinite(v) for v in a.values()) and 0 <= a['inner_m'] < a['outer_m']
          and a['low_m'] <= a['gap_low_m'] <= a['gap_high_m'] <= a['high_m']
          and a['pressure_Pa'] > 0, 'Invalid slit geometry or pressure')
    return a


def run(root):
    self_test()
    traces = read(root/'traces.csv')
    fields = read(root/'fields.csv')
    result = {}
    for run in read(root/'inputs.csv'):
        arm = run['arm']
        n, m = int(run['rings']), int(run['cells'])
        check(arm not in result and 1 <= n <= 32 and 2 <= m <= 512, 'Invalid study input')
        series = result[arm] = []
        for s in range(0, 1501, 5):
            total = next(traces, None)
            check(total and (total['arm'], int(total['s'])) == (arm, s), 'Missing or reordered trace')
            if s % 20:
                continue
            rings = [[sample(fields, arm, s, i, j) for j in range(m)] for i in range(n)]
            values = section(rings)
            check(isclose(float(total['gap_m3'])*1e6, values['total_ml'], abs_tol=1e-11,
                          rel_tol=1e-12), 'Gap inventory mismatch')
            series.append(dict(arm=arm, s=s, **values))
    check(set(PAIRS) <= result.keys() and next(traces, None) is None and next(fields, None) is None,
          'Missing controls or extra records')
    text = ['Sampled geometry only. Zero-based indices. Heights in mm and pressures in Pa.',
            'arm  samples  direct_samples  indirect_samples  max_direct_height  at_s  '
            'max_direct_abs_gauge  max_pair_jump  at_s  overlap_at_jump']
    for arm, series in result.items():
        count = sum(x['direct'] > 0 for x in series)
        extra = sum(x['reachable'] > x['direct'] for x in series)
        peak = max(series, key=lambda x: x['peak_height_mm'])
        jump = max(series, key=lambda x: x['pair_jump_Pa'])
        gauge = max(x['direct_gauge_abs_Pa'] for x in series)
        text.append(f"{arm} {len(series)} {count} {extra} {peak['peak_height_mm']:.8g} "
                    f"{peak['s']} {gauge:.8g} {jump['pair_jump_Pa']:.8g} {jump['s']} "
                    f"{jump['pair_height_mm']:.8g}")
    with (root/'overlap.csv').open('x', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=list(result[PAIRS[0]][0]), lineterminator='\n')
        writer.writeheader()
        for arm in PAIRS:
            writer.writerows(result[arm])
    with (root/'overlap.txt').open('x', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(text)+'\n')
    print(f'PASS edge partitions and slit inventory in {sum(map(len, result.values()))} sections')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root', type=Path)
    run(parser.parse_args().root)
