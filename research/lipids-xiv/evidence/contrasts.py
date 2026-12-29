"""Reproduce RELEASE-PLAN.md and CREEP-PLAN.md with local input, plus a unit check.

All digitised readings are for comparative assessment. No model parameters.
"""
import csv
import itertools
import json
import math
import statistics
import sys


def assess(cases):
    central, *variations = cases
    rms = [math.sqrt(statistics.mean(y*y for y in trial)) for trial in (central, *variations)]
    return dict(signed=central, rms=rms[0], sensitivity=[min(rms), max(rms)])


def perturb(values, widths):
    yield values
    for shifts in itertools.product((-1, 1), repeat=len(values)):
        yield [v + s*w for v, s, w in zip(values, shifts, widths)]


def creep(source):
    reader = csv.reader(source)
    if next(reader, None) != 'group,hardness,J0,Jsum,eta,err_J0,err_Jsum,err_eta'.split(','):
        raise ValueError('Incorrect header')
    rows = list(reader)
    if [r[0] for r in rows] != ['rapid', 'slow', 'alnarp'] or any(len(r) != 8 for r in rows):
        raise ValueError('Require rapid, slow, alnarp, each with seven numbers')
    x = [[float(y) for y in r[1:]] for r in rows]
    if any(not 0 < y < math.inf for r in x for y in r) or any(
            r[k] <= r[k+3] or r[k] <= 0.5 for r in x for k in range(1, 4)) or min(r[0] for r in x) <= .5:
        raise ValueError('Invalid number or perturbation would alter sign')
    report = {}
    # Printed precision of Harnett Tables 6.2 and 6.3. No extra trailing zeros.
    half_units = [(.05, .05, .05), (.5, .5, .05), (.5, .5, .5)]
    for j, name in enumerate(('J0', 'Jsum', 'eta'), 1):
        h = [row[0] for row in x]
        y = [row[j] for row in x]
        radius = [row[3+j] for row in x]
        scores = report[name] = {}
        for k in (0, 1 if name == 'eta' else -1):
            def errors(observed):
                a, b, c, p, q, r = observed
                return [(b/a)**k*p/q-1, (c/a)**k*p/r-1]
            scores['scale' if k else 'keep'] = dict(
                rounding=assess(errors(z) for z in perturb(h+y, [.5]*3+list(half_units[j-1]))),
                printed=assess(errors(z) for z in perturb(h+y, [0]*3+radius)))
    return report


def jar(raw):
    # First blue edge in PMC12391954 Figure 1. Zero-based pixel coordinates.
    # Six columns per bar away from the printed error whisker.
    if len(raw) != 827*311*3:
        raise ValueError('Require original RGB figure at 827 × 311, 8 bits per channel')
    heights = []
    for center in (124, 218, 312, 405, 499, 593, 686, 780):
        def blue(y):
            idx = [3*(827*y+center+k) for k in (-11, -9, -7, 7, 9, 11)]
            return sum(raw[i+2]-raw[i] for i in idx) >= 108*6
        edge = next((y for y in range(208) if blue(y)), None)
        if edge is None or edge < 2 or not all(blue(y) for y in range(edge, 207)):
            raise ValueError('Could not isolate the eight blue columns')
        heights.append(209-edge)
    answer = {}
    for same_index in (False, True):
        def score(h):
            factor = 25/204  # two grid lines 204 pixels apart
            return [factor*((h[i] if same_index else statistics.mean(h[:4])) - h[i+4])
                    for i in range(4)]
        answer['matched' if same_index else 'pooled'] = assess(
            score(v) for v in perturb(heights, [1]*8))
    return answer


def unit_check():
    # Mohamed et al. Figure 2, origin and crops documented in README.
    def calc(y):
        a, c, low, high = y
        modulus = 10**((67-a)/208)*1e6
        stress = 10**(-1+(169-c)*3/457)*1e6
        return (modulus*.001, stress, stress/(modulus*.001), (high-low)*10/563)
    center, *tests = [calc(trial) for trial in perturb([259, 319, 317, 480], [2, 2, 2, 2])]
    return dict(zip(('Gprime_times_strain_Pa', 'axis_reading_Pa', 'ratio', 'd_log10_Gprime_35_over_40'),
                    ([c, min(v), max(v)] for c, v in zip(center, zip(*tests)))))


if __name__ == '__main__':
    if sys.argv[1:] == ['creep']:
        result = creep(sys.stdin)
    elif sys.argv[1:] == ['jar']:
        result = jar(sys.stdin.buffer.read())
    elif sys.argv[1:] == ['units']:
        result = unit_check()
    else:
        raise SystemExit('Choose creep, jar or units. See README for source details.')
    print(json.dumps(result, indent=2, allow_nan=False))
