"""Five-second extrema and the unchanged, unmatched Phase III graph-reading challenge."""
import csv
import itertools
import math
from pathlib import Path
import sys


def write(path, fields, rows):
    with path.open('x', newline='', encoding='utf-8') as stream:
        out = csv.writer(stream, lineterminator='\n')
        out.writerow(fields.split())
        for row in rows:
            out.writerow([format(x, '.12g') if isinstance(x, float) else x for x in row])


def run(dest):
    with (Path(__file__).resolve().parents[1]/'iii/reference/analogue.csv').open(encoding='utf-8') as f:
        previous = {r['arm']:r for r in csv.DictReader(f) if r['graph_gain_mm']}
    summary, analogue = [], []
    with (dest/'traces.csv').open(encoding='utf-8') as f:
        for arm, rows in itertools.groupby(csv.DictReader(f), lambda r:r['arm']):
            data = [{k:float(v) for k,v in row.items() if k!='arm'} for row in rows]
            if [r['s'] for r in data]!=list(range(0,1501,5)):
                raise ValueError(arm)
            start, challenge, bake, rest = (data[i] for i in (0,120,240,300))
            area = start['total_m3']/start['depth_m']
            peak = max(data, key=lambda r:r['depth_m'])
            def mm(r):
                return 1000*r['depth_m']
            def change(key):
                return (bake[key]-start[key])*1e6
            gas = change('gas_m3')
            condensed = change('total_m3')-gas
            summary.append([arm,mm(start),mm(peak),peak['s'],mm(challenge),mm(bake),mm(rest),
                            gas,condensed,1000*bake['mass_kg'],bake['centre_C'],bake['support'],
                            bake['contact_m2']*1e4,1000*max(r['gap_m3'] for r in data)/area,
                            max(r['largest_gap_m'] for r in data)*1000,
                            max(r['peak_Pa'] for r in data)-101325,rest['broken_bands'],
                            rest['detached_bands'],rest['interface_J']])
            if arm in previous:
                r = previous[arm]
                mean = math.fsum(v['air_C']*(.5 if v['s'] in (0,600) else 1)
                                 for v in data[:121])/120
                if abs(mean-float(r['mean_air_C']))>1e-6 or r['t_s']!='600':
                    raise ValueError('Unmatched schedule')
                gain = mm(challenge)-mm(start)
                delta = gain-float(r['graph_gain_mm'])
                allowance = float(r['graph_read_mm'])
                analogue.append([arm,600,r['target_C'],mean,r['analogue_oven_C'],r['graph_gain_mm'],
                                 allowance,r['gain_mm'],gain,delta,delta-allowance,delta+allowance])
    if len(analogue)!=3 or len(summary)!=32:
        raise ValueError('Incomplete programme')
    write(dest/'summary.csv',
          'arm initial_mm peak_mm peak_s depth_600_mm bake_mm rest_mm delta_gas_bake_ml '
          'delta_condensed_bake_ml bake_g centre_bake_C support_bake contact_side_bake_cm2 '
          'peak_sum_gap_mm peak_single_gap_mm peak_gauge_Pa broken_bands detached_bands interface_J',summary)
    write(dest/'analogue.csv',
          'arm seconds oven_C mean_air_C graph_oven_C graph_gain_mm read_mm phase_III_mm phase_IV_mm '
          'IV_minus_graph_mm lower_mm upper_mm',analogue)


if __name__=='__main__':
    run(Path(sys.argv[1]))
