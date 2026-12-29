"""Score local transcriptions of primary measurements against PLAN.md.

Python 3.9+ standard library. No journal datasets distributed. One scatter
radius = reported SD, not a confidence interval. Use nominal table temperatures.
"""
import csv
import itertools
import json
import math
import statistics
import sys


OILS = ('canola', 'corn', 'olive', 'peanut', 'soy')


def read(stream):
    table = csv.reader(stream)
    if next(table, None) != ['series', 'T_C', 'mean', 'sd']:
        raise ValueError('Expected series,T_C,mean,sd')
    series = {}
    for name, t, mean, sd in table:
        t, mean, sd = int(t), float(mean), float(sd)
        if not (0 <= sd < mean and math.isfinite(mean + sd)):
            raise ValueError('Nonpositive value or invalid scatter')
        if t in series.setdefault(name, {}):
            raise ValueError('Duplicate temperature within a series')
        series[name][t] = (mean, sd)
    expected = {}
    for protocol in ('air', 'steam', 'mu', 'kruss', 'rame'):
        first = {'steam': 110, 'mu': 22}.get(protocol, 23)
        for oil in (('canola', 'olive') if protocol in ('air', 'steam') else OILS):
            expected[protocol + '/' + oil] = {first, *range(
                120 if protocol == 'steam' else 40, 181 if oil == 'olive' else 201, 20)}
    if {k: set(v) for k, v in series.items()} != expected:
        raise ValueError('Unexpected protocol, temperature or incomplete data')
    return series


def compare(error, *observations):
    central = error(*(x for x, s in observations))
    # Each argument of every residual below is monotone for positive inputs.
    # Shared calibrators cannot in general attain all the marginal extrema at once.
    corners = [error(*p) for p in itertools.product(*[(x-s, x+s) for x, s in observations])]
    lo, hi = min(corners), max(corners)
    return central, max(0., lo, -hi), max(abs(lo), abs(hi))


def summary(rows):
    errors, low, high = zip(*rows)

    def rms(items):
        return math.sqrt(statistics.mean(y*y for y in items))
    return dict(n=len(rows), signed=errors, bias=statistics.mean(errors),
                rms=rms(errors), rms_outer=[rms(low), rms(high)],
                max_abs=max(map(abs, errors)))


def contact(data):
    out = {}
    source = data['air/canola']
    for name in ('air/olive', 'steam/canola', 'steam/olive'):
        target = data[name]
        base, *test = sorted(set(source).intersection(target))
        out[name] = dict(
            base_C=base, test_C=test,
            fixed=summary([compare(lambda a, y: a-y, target[base], target[t]) for t in test]),
            change=summary([compare(lambda a, b, c, y: a-b+c-y, target[base], source[base],
                                    source[t], target[t]) for t in test]),
            direct=summary([compare(lambda c, y: c-y, source[t], target[t]) for t in test]))
    return out


def properties(data):
    out = {}
    for name in ('mu', 'kruss', 'rame'):
        logarithmic = name == 'mu'
        methods = ['cold', 'linear'] + (['inverse_K'] if logarithmic else [])
        group = out[name] = {k: {} for k in methods}
        pooled = {k: [] for k in methods}
        for oil in OILS:
            row = data[name + '/' + oil]
            cold, *test, hot = sorted(row)
            rows = {k: [] for k in methods}
            for t in test:
                x = (t-cold)/(hot-cold)
                # Weight in reciprocal kelvin, exactly (1/T0 - 1/T)/(1/T0 - 1/T1)
                u = x*(hot+273.15)/(t+273.15)
                diff = (lambda a, b: math.log10(a/b)) if logarithmic else (lambda a, b: a-b)
                rows['cold'].append(compare(diff, row[cold], row[t]))
                rows['linear'].append(compare(lambda a, b, y: diff((1-x)*a+x*b, y),
                                              row[cold], row[hot], row[t]))
                if logarithmic:
                    rows['inverse_K'].append(compare(
                        lambda a, b, y: (1-u)*math.log10(a)+u*math.log10(b)-math.log10(y),
                        row[cold], row[hot], row[t]))
            for key, entries in rows.items():
                group[key][oil] = dict(test_C=test, **summary(entries))
                pooled[key] += entries
        for key, entries in pooled.items():
            group[key]['all'] = summary(entries)
            if logarithmic:
                for report in group[key].values():
                    report['largest_factor'] = 10**report['max_abs']
    # Additional diagnostic. Pair nominal temperatures including endpoints.
    out['rame_minus_kruss'] = summary([
        compare(lambda a, b: a-b, data['rame/'+o][t], data['kruss/'+o][t])
        for o in OILS for t in sorted(data['rame/'+o])])
    return out


if __name__ == '__main__':
    data = read(sys.stdin)
    print(json.dumps(dict(angles=contact(data), measurements=properties(data)),
                     indent=2, allow_nan=False))
