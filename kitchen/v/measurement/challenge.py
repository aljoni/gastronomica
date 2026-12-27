"""Read-only prospective check. A prediction file alone contains no measurements."""
import argparse
import csv
from collections import defaultdict
import hashlib
import io
import math
from pathlib import Path
import statistics

ARMS = ('closed', 'opened')
TIMES = (0, 480, 500, 600, 1200, 1500)
KEYS = tuple(f'{a}_{s}_mm' for a in ARMS for s in (480, 600))


def number(s):
    v = float(s)
    if not math.isfinite(v) or v < 0:
        raise ValueError('Nonfinite or negative depth, time or bound')
    return v


def contrast(values):
    c0, c1, o0, o1 = values
    return (o1-o0)-(c1-c0)


def forecast(raw):
    rows = csv.DictReader(io.StringIO(raw.decode('utf-8-sig')))
    if not rows.fieldnames or len(set(rows.fieldnames)) != len(rows.fieldnames):
        raise ValueError('Missing or duplicate column')
    depths = {}
    for row in rows:
        key = (row['arm'], number(row['s']))
        if key in depths or None in row or None in row.values():
            raise ValueError('Duplicate or malformed prediction')
        depths[key] = 1000*number(row['depth_m'])
    if set(depths) != {(a, s) for a in ARMS for s in TIMES}:
        raise ValueError('Require the two registered arms and six times')
    if any(depths['closed', t] != depths['opened', t] for t in (0, 480)):
        raise ValueError('Unmatched predicted initial or pre-intervention depth')
    return contrast([depths[a, s] for a in ARMS for s in (480, 600)])


def t975(df):
    """Central Student probability via t = sqrt(df) tan(theta)."""
    if df < 1:
        raise ValueError('Insufficient independent days')

    def integral(theta):
        # Integral from zero of cos(theta)**(df-1) by reduction.
        c, s = math.cos(theta), math.sin(theta)
        value = theta if df % 2 else s
        for k in range(2 if df % 2 else 3, df, 2):
            value = (s*c**(k-1)+(k-1)*value)/k
        return value

    lo, hi = 0., math.pi/2
    target = .95*integral(hi)
    for _ in range(56):
        mid = (lo+hi)/2
        if integral(mid) < target:
            lo = mid
        else:
            hi = mid
    return math.sqrt(df)*math.tan((lo+hi)/2)


def score(path, prediction):
    with Path(__file__).with_name('pairs.csv').open(encoding='utf-8') as f:
        fields = next(csv.reader(f))
    blocks, runs, days = set(), set(), defaultdict(list)
    with path.open(encoding='utf-8-sig', newline='') as f:
        reader = csv.DictReader(f)
        if reader.fieldnames != fields:
            raise ValueError('Expected the pairs.csv header exactly')
        for row in reader:
            if None in row or any(v is None or v.strip() != v for v in row.values()):
                raise ValueError('Malformed pair or surrounding whitespace')
            block, day = row['block_id'], row['day_id']
            ids = {row['closed_run'], row['opened_run']}
            if (not day or not block or block in blocks or '' in ids or len(ids) != 2
                    or ids & runs or row['first_arm'] not in ARMS or not row['record_ref']):
                raise ValueError('Missing or repeated identity, invalid order or absent record')
            blocks.add(block)
            runs.update(ids)
            if row['status'] == 'missing' and row['reason']:
                print('Missing', block, row['reason'])
                continue
            if row['status'] != 'complete' or row['reason']:
                raise ValueError('Use complete with no reason or missing with a reason')
            values = [number(row[k]) for k in KEYS]
            delta = contrast(values)
            bound = 4*number(row['absolute_bound_per_depth_mm'])
            if bound <= 0:
                raise ValueError('Supply a positive calibrated bound')
            days[day].append((delta, bound))
            print(f'{block} baseline difference {values[2]-values[0]:+.6g} mm, '
                  f'change contrast {delta:+.6g} mm, observed minus predicted {delta-prediction:+.6g} mm')
    n = sum(map(len, days.values()))
    if not n:
        raise ValueError('No complete pairs. No physical inference.')
    day_values = [statistics.mean(d for d, _ in group) for group in days.values()]
    bound = statistics.mean(statistics.mean(b for _, b in group) for group in days.values())
    mean = statistics.mean(day_values)
    print(f'{n} complete of {len(blocks)} pairs across {len(days)} observed days')
    print(f'Equal-day mean {mean:+.6g} mm, observed minus predicted {mean-prediction:+.6g} mm')
    print(f'Worst-case instrumental bound on the mean ±{bound:.6g} mm')
    if abs(prediction) <= bound:
        print('Prediction within instrumental bound. Its sign cannot be confirmed at this resolution.')
    if n < 8 or len(days) < 4 or n < len(blocks):
        print('Exploratory only. Review missingness or insufficient replication.')
    if len({len(group) for group in days.values()}) > 1:
        print('Unequal numbers of pairs per observed day. Review precision before interpretation.')
    if len(days) < 2 or statistics.stdev(day_values) == 0:
        print('Insufficient independent variation for a sampling interval.')
        return
    h = t975(len(days)-1)*statistics.stdev(day_values)/math.sqrt(len(days))
    print(f'95% t interval for the day mean [{mean-h:+.6g}, {mean+h:+.6g}] mm')
    print('Sampling interval only. See the protocol for independence and uncertainty limits.')


def self_test():
    # Mathematical reference cases only. No fabricated paired observation file.
    for df, reference in [(1,12.706204736), (2,4.302652730), (7,2.364624252), (30,2.042272456)]:
        if abs(t975(df)-reference) > 1e-8:
            raise ArithmeticError('Student quantile')
    if contrast([1,2,5,6]) != 0 or contrast([1,2,5,8]) != 2:
        raise ArithmeticError('Contrast')
    for v in ('nan','-1','inf'):
        try:
            number(v)
        except ValueError:
            continue
        raise ArithmeticError('Nonphysical value accepted')
    print('Passed four Student reference quantiles, signed contrasts and numerical guards.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('predictions', type=Path, nargs='?')
    parser.add_argument('--pairs', type=Path)
    parser.add_argument('--registered-sha256')
    parser.add_argument('--self-test', action='store_true')
    args = parser.parse_args()
    if args.self_test:
        if args.predictions or args.pairs or args.registered_sha256:
            parser.error('Run the self-test separately')
        self_test()
    else:
        if not args.predictions or bool(args.pairs) != bool(args.registered_sha256):
            parser.error('Require predictions. For measurements supply both pairs and registered digest.')
        try:
            raw = args.predictions.read_bytes()
            digest = hashlib.sha256(raw).hexdigest()
            if args.pairs and digest != args.registered_sha256:
                raise ValueError('Wrong registered prediction digest')
            prediction = forecast(raw)
            print('Simulation SHA-256', digest)
            print(f'Predicted door contrast {prediction:+.9g} mm')
            if args.pairs:
                score(args.pairs, prediction)
            else:
                print('No physical data supplied. Simulation only.')
        except (OSError, KeyError, ValueError, csv.Error) as exc:
            parser.error(str(exc))
