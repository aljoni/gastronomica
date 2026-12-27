"""External scale challenge for Phase III, without adjusting model inputs.

The three independent graph readings are explained in Measurements.md.
Numerical integrity is checked here. Agreement with unmatched experiments
is never a software pass criterion.
"""
import argparse
import csv
import math
from pathlib import Path

# Shiratori & Matsumoto (1979), p. 234, Fig. 7. The *measured* oven
# temperatures do not coincide with knob settings (see their Table 1).
# Estimated graph-reading allowance only, excluding specimen variability.
REFERENCE = {150: (150, 10), 200: (200, 43), 240: (250, 59)}
READING_MM = 2
FAMILIES = ('plain', 'popover')
FIELDS = ('s', 'air_C', 'mass_kg', 'depth_m', 'total_m3', 'gas_m3')
COLUMNS = ('arm', 'target_C', 't_s', 'mean_air_C', 'gain_mm', 'gas_change_mL',
           'net_mass_loss_g', 'peak_gain_mm', 'first_peak_s', 'post_rest_gain_mm',
           'analogue_oven_C', 'target_minus_analogue_K', 'graph_gain_mm',
           'graph_read_mm', 'gain_difference_mm', 'difference_minus_read_mm',
           'difference_plus_read_mm')


def read(path):
    arms = {f'{family}_{target}': {} for family in FAMILIES for target in REFERENCE}
    with path.open(encoding='utf-8', newline='') as stream:
        reader = csv.DictReader(stream)
        for row in reader:
            arm = row['arm']
            if arm not in arms:
                continue
            record = {k: float(row[k]) for k in FIELDS}
            s = record['s']
            if not all(map(math.isfinite, record.values())) or s in arms[arm]:
                raise ValueError(f'Invalid or duplicate record for {arm} at {s}')
            if not (0 <= record['gas_m3'] < record['total_m3']
                    and record['mass_kg'] > 0 and record['depth_m'] > 0):
                raise ValueError(f'Invalid specimen at {s} in {arm}')
            arms[arm][s] = record
    for arm, records in arms.items():
        if not set(range(0, 1501, 5)) <= records.keys():
            raise ValueError('Missing observations for '+arm)
    return arms


def calculate(records, arm, target):
    # Sample a fixed grid even when there are extra records at event boundaries.
    def gain(s):
        return 1000 * (records[s]['depth_m'] - records[0]['depth_m'])

    change = gain(600)
    peak = max(range(0, 1201, 5), key=gain)
    average = math.fsum(records[s]['air_C'] * (.5 if s in (0, 600) else 1)
                        for s in range(0, 601, 5)) / 120
    loss = (records[0]['mass_kg'] - records[600]['mass_kg']) * 1000
    gas = (records[600]['gas_m3'] - records[0]['gas_m3']) * 1e6
    result = [arm, target, 600, average, change, gas, loss, gain(peak), peak, gain(1500)]
    if arm.startswith('plain_'):
        oven, estimated = REFERENCE[target]
        delta = change - estimated
        result += [oven, target - oven, estimated, READING_MM, delta,
                   delta - READING_MM, delta + READING_MM]
    else:
        result += [None] * 7
    return result


def run(directory):
    arms = read(directory/'traces.csv')
    values = [calculate(arms[f'{f}_{t}'], f'{f}_{t}', t)
              for f in FAMILIES for t in REFERENCE]
    with (directory/'analogue.csv').open('x', encoding='utf-8', newline='') as stream:
        out = csv.writer(stream, lineterminator='\n')
        out.writerow(COLUMNS)
        for row in values:
            out.writerow([format(x, '.10g') if isinstance(x, float) else x for x in row])
    with (directory/'analogue.txt').open('x', encoding='utf-8', newline='\n') as stream:
        print('Unmatched scale challenge at 600 s. No calibration or validation.', file=stream)
        print('Shiratori & Matsumoto (1979), Fig. 7. https://doi.org/10.11428/jhej1951.30.231', file=stream)
        print('Simulated depth minus starting depth, compared with observed apparent rise.', file=stream)
        print('The graph allowance covers reading uncertainty only. See Measurements.md.', file=stream)
        for row in values[:3]:
            print(f'{row[0]}   calculated {row[4]:.3f} mm   graph {row[12]} ± {row[13]} mm'
                  f' at {row[10]} °C   difference {row[14]:+.3f} mm', file=stream)
        print('The hottest simulation has a 240 °C target. The comparison is at 250 °C.', file=stream)
        print('No corresponding graph reported for the milk blend. Its comparison cells are blank.', file=stream)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory', type=Path)
    run(parser.parse_args().directory)
