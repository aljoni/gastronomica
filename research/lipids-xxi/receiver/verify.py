"""Prospective local check. Python 3.9+, stdlib only. See Protocol.md."""
import csv
import hashlib
import importlib.util
import json
import math
from pathlib import Path
import subprocess
import sys
from typing import NamedTuple


def require(test, reason):
    if not test:
        raise AssertionError(reason)


def oracle(path):
    digest = '9d24b6c2774e3105654b0ba0b7fa53d973fd2c6f15e27b5631b79bb3bec36f21'
    require(hashlib.sha256(path.read_bytes()).hexdigest() == digest, 'XX oracle changed')
    spec = importlib.util.spec_from_file_location('strip_xx', path)
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


class Case(NamedTuple):
    family: str
    area: float
    ratio: object
    n: int
    start: float
    masses: tuple
    z: tuple

    def line(self, scale=1, reverse=False):
        fields = [self.area / scale, self.start, self.n]
        rows = list(zip(self.masses, self.z))
        for m, z in (reversed(rows) if reverse else rows):
            fields.extend([m / scale, z])
        return ' '.join(map(str, fields)) + '\n'


def matrix(xx):
    def old(key, a, r, n=1):
        p = xx.case(a, r)
        return Case(key, p.area, r, n, p.start, p.masses, p.z)
    for a in (4, .4, .04, .008, .004, .002):
        for r in (0, 1, 1e-12):
            yield old('area', a, r)
    for r in (1, .001, 1e-6, 1e-9, 1e-12, 0):
        yield old('trace', .004, r)
    for a in (.004, .002):
        for r in (0, 1):
            for power in range(11):
                yield old('time', a, r, 2**power)
    for area in (1e-10, 1e-12, 1e-13):
        for r in (0, 1, 1e-12):
            yield Case('stiff', area, r, 1, 0., (xx.M, xx.M * r), xx.Z)
    m = tuple(xx.M * k for k in (1, .4, .8, .25))
    z = (.0105, .004, .002, .002)
    yield Case('multi', 1e-9, '', 1, .0005, m, z)
    yield Case('inactive', 1e-9, '', 1, .0005, m + (2 * xx.M, 0.), z + (.00025, .015))


def rk4(case, n):
    """Independent positive-part ODE integration. No active-set or event formula."""
    dt = .25 / n
    gain = 2.5e-5 * 900 * 9.81
    coefficients = [gain * m for m in case.masses]
    b = 900 * case.area
    q = [0.] * len(case.masses)

    def slope(arrived):
        h = case.start + math.fsum(arrived) / b
        return [(c - gain * u) * max(z - h, 0.) for c, u, z in zip(coefficients, arrived, case.z)]

    def shift(derivative, t):
        return [u + t * v for u, v in zip(q, derivative)]

    events = []
    low = case.start
    for j in range(n):
        a = slope(q)
        r = slope(shift(a, dt * .5))
        s = slope(shift(r, dt * .5))
        t = slope(shift(s, dt))
        q = [v + dt * (w + 2 * x + 2 * y + z) / 6 for v, w, x, y, z in zip(q, a, r, s, t)]
        high = case.start + math.fsum(q) / b
        for level in sorted(set(case.z)):
            if low < level <= high:
                events.append((level, j * dt, (j + 1) * dt))
        low = high
    return q, events


def java(cases, classes):
    lines = []
    for c in cases:
        lines.extend([c.line(), c.line(reverse=True)])
        if c.area / 2 >= 1e-13:
            lines.append(c.line(scale=2))
    p = subprocess.run(['java', '-cp', classes, 'ReceiverProbe'], input=''.join(lines),
                       text=True, stdout=subprocess.PIPE, check=True)
    rows = p.stdout.splitlines()
    require(len(rows) == len(lines), 'Java response count')
    out = iter(map(json.loads, rows))
    for c in cases:
        s, reverse = next(out), next(out)
        for k in ('q', 'left'):
            require(s[k] == reverse[k][::-1], (c, 'order', k))
        for k in ('h', 'loss', 'stops'):
            require(s[k] == reverse[k], (c, 'order', k))
        if c.area / 2 >= 1e-13:
            half = next(out)
            for k in ('q', 'left'):
                require(s[k] == [2 * x for x in half[k]], (c, 'half', k))
            for k in ('h', 'stops'):
                require(s[k] == half[k], (c, 'half', k))
            require(s['loss'] == 2 * half['loss'], (c, 'half work'))
        yield s


def message(*args):
    print(*args, file=sys.stderr)


def short(x):
    return format(x, '.12g')


def joined(values):
    return '|'.join(map(short, values))


def multi_check(c, s):
    require([a[2] for a in s['stops']] == [2, 1], 'incorrect groups')
    refs, errors = [], []
    for n in (65536, 131072):
        ref, events = rk4(c, n)
        refs.append(ref)
        require(len(events) == 2, 'RK4 stop count')
        for (t, h, _), (level, lo, hi) in zip(s['stops'], events):
            require(h == level and lo - 1e-10 <= t <= hi + 1e-10, (c, n, 'event time'))
        error = max(abs(x - y) for x, y in zip(ref, s['q']))
        errors.append(error)
        require(error <= 1e-16, (c, n, 'RK4'))
    diff = max(abs(x - y) for x, y in zip(*refs))
    require(diff <= 1e-16, 'RK4 grids')
    message(c.family, 'RK4 worst per donor by grid (kg)', joined(errors), 'grid difference (kg)', short(diff))
    return refs[-1]


def audit(xx, classes):
    cases = list(matrix(xx))
    require(len(cases) == 79, 'matrix size')
    results = list(java(cases, classes))
    out = csv.writer(sys.stdout, lineterminator='\n')
    out.writerow('family area_mm2 lower_ratio steps delivered_kg reference_kg signed_kg origin_L1_kg '
                 'height_mm loss_J max_mass_kg max_work_J stop_s stop_mm group_size'.split())
    worst, relative, mass, work = 0., 0., 0., 0.
    trace = {}
    for c, s in zip(cases, results):
        if len(c.z) == 2:
            ref = xx.reference(xx.Strip(c.area, c.masses, c.z, c.start))
            for x, y in zip(s['q'], ref):
                err = abs(x - y)
                worst = max(worst, err)
                if y:
                    relative = max(relative, err / y)
                    require(err <= 2e-18 and err / y <= 2e-10, (c, x, y, 'origin'))
                else:
                    require(x == 0, (c, 'zero origin'))
            if c.family == 'trace':
                trace[c.ratio] = s
        else:
            ref = multi_check(c, s)
        mass = max(mass, s['mass'])
        work = max(work, s['work'])
        l1 = math.fsum(abs(x - y) for x, y in zip(s['q'], ref))
        signed = math.fsum(s['q']) - math.fsum(ref)
        out.writerow([c.family, short(c.area * 1e6), c.ratio, c.n, joined(s['q']), joined(ref),
                      short(signed), short(l1), short(s['h'] * 1e3), short(s['loss']),
                      short(s['mass']), short(s['work']), joined(t for t, _, _ in s['stops']),
                      joined(h * 1e3 for _, h, _ in s['stops']), joined(k for _, _, k in s['stops'])])
    a, b = results[-2:]
    for k in ('q', 'left'):
        require(a[k] == b[k][:4], 'inactive donor invariance')
    for k in ('h', 'loss', 'stops'):
        require(a[k] == b[k], 'inactive donor invariance')
    require(b['q'][4:] == [0., 0.], 'inactive delivery')
    # Continue from the actual four-source state and require exact dropout.
    next_case = cases[-2]._replace(start=a['h'], masses=tuple(a['left']))
    continuation = next(java([next_case], classes))
    require(continuation['q'][0] > 0 and continuation['q'][1:] == [0.] * 3, 'late delivery')
    change = abs(trace[0]['q'][0] - trace[1e-12]['q'][0])
    require(change <= xx.M * 1e-12, 'trace response')
    require(trace[1]['q'][1] > 0 and len(trace[1]['stops']) == 1, 'lost early flow')
    common = [xx.integrate(xx.case(.004, r), 1, 'common')[0].arrived[0] for r in (0, 1e-12)]
    endpoint = xx.integrate(xx.case(.004, 1), 1, 'endpoint')[0].arrived[1]
    require(abs(common[0] - common[1]) > xx.M * 1e-12 and endpoint == 0, 'negative controls')
    message('Old controls. Common high change (kg)', short(abs(common[0] - common[1])),
            'endpoint low (kg)', short(endpoint))
    message('Event step. High change (kg)', short(change), 'early low (kg)', short(trace[1]['q'][1]))
    message('77 two-donor trials. Max absolute (kg)', short(worst), 'max relative', short(relative))
    message('79 trials. Max ledger residuals (kg, J)', short(mass), short(work))
    message('PASS. Replay, midpoint, order, half-strips where supported, stops and continuation.')


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('python3 -IB verify.py CLASS_DIRECTORY PATH_TO_XX_STRIP_PY')
    audit(oracle(Path(sys.argv[2])), sys.argv[1])
