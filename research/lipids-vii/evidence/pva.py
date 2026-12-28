"""Optional held-out checks for Schelkow et al., DOI 10.5281/zenodo.21333840.

Pass the unchanged Stress_relaxation_data.xlsx (v1) as the sole argument,
or pipe the original bytes on stdin. No downloader or spreadsheet engine.
"""
from argparse import ArgumentParser
import hashlib
import io
import json
import math
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile

SHA256 = "70cfe35e93ee1421fc5ae4c752f61d11fe83972ae36d2d4321d8e511feeb470f"
SIZE = 220025
TAUS = tuple(2 ** (n / 8) for n in range(-16, 49))
START_S = 6.1
SPLIT_S = 21


def require(condition, message):
    if not condition:
        raise ValueError(message)


def workbook(data):
    """Fixed, digest-checked reader. Reads only numeric cells and targeted labels."""
    require(len(data) == SIZE and hashlib.sha256(data).hexdigest() == SHA256,
            'Expected original v1 Stress_relaxation_data.xlsx, check size and SHA-256')
    with ZipFile(io.BytesIO(data)) as z:
        def xml(name):
            return ET.fromstring(z.read('xl/' + name + '.xml'))

        strings = [''.join(s.itertext()) for s in xml('sharedStrings').findall('{*}si')]

        def sheet(n):
            table = {}
            for cell in xml('worksheets/sheet' + str(n)).findall('.//{*}c'):
                value = cell.findtext('{*}v')
                if value is None:
                    continue
                key = cell.get('r')
                table[key] = strings[int(value)] if cell.get('t') == 's' else value
            return table

        setup = sheet(1)
        require([float(setup['C' + str(r)]) for r in range(3, 7)] == [0.5, 3, 30, 30],
                'unexpected preload, displacement, rate or hold time')
        sizes = sheet(2)
        for specimen in range(1, 4):
            length = float(sizes['C' + str(2 + specimen)])
            diameter = float(sizes['D' + str(2 + specimen)])
            table = sheet(2 + specimen)
            cycles = []
            for cycle, columns in enumerate(('CDE', 'HIJ', 'MNO'), 1):
                require(table[columns[0]+'1'] == 'Cycle ' + str(cycle), 'unexpected cycle')
                require([table[c+'3'] for c in columns] == ['s', 'mm', 'N'], 'units')
                rows = sorted(int(k[1:]) for k in table if k[0] == columns[0] and int(k[1:]) >= 4)
                require(rows == list(range(4, rows[-1]+1)), 'incomplete time column')
                series = [tuple(float(table[c+str(i)]) for c in columns) for i in rows]
                require(all(math.isfinite(v) for row in series for v in row), 'invalid trace')
                require(all(a[0] < b[0] for a, b in zip(series, series[1:])), 'time ordering')
                # S1/C1 includes one reading beyond 36 s. Keep its measured time.
                stop = 36.02409638554212 if (specimen, cycle) == (1, 1) else 36
                require(series[0][0] == 0 and abs(series[-1][0]-stop) < 1e-6, 'time range')
                cycles.append(series)
            yield specimen, length, diameter, cycles


def model(t, law):
    offset, amplitude, tau = law
    return offset + amplitude * math.exp(-(t - START_S)/tau)


def weights(trace):
    """Trapezoid time weights normalized on the observed interval."""
    require(len(trace) > 1, 'interval too short')
    times = [r[0] for r in trace]
    span = times[-1] - times[0]
    return [(times[min(i+1, len(trace)-1)] - times[max(i-1, 0)]) / (2*span)
            for i in range(len(trace))]


def mse(trace, w, law, scale=1):
    return math.fsum(wi * (scale*model(t, law) - F)**2
                     for wi, (t, _, F) in zip(w, trace))


def fit(trace):
    """Fit a plateau and one decaying mode by constrained weighted least squares."""
    w = weights(trace)
    mean = math.fsum(wi*r[2] for wi, r in zip(w, trace))
    baseline = (max(0, mean), 0, 1)
    candidates = [baseline]
    for tau in TAUS:
        x = [math.exp(-(r[0] - START_S)/tau) for r in trace]
        mx = math.fsum(wi*xi for wi, xi in zip(w, x))
        xx = math.fsum(wi*(xi-mx)**2 for wi, xi in zip(w, x))
        xf = math.fsum(wi*(xi-mx)*(r[2]-mean) for wi, xi, r in zip(w, x, trace))
        A = xf / xx
        B = mean - A*mx
        if A >= 0 and B >= 0:
            candidates.append((B, A, tau))
        # Active constraint B = 0. The A = 0 boundary is the plateau baseline.
        boundary_A = math.fsum(wi*xi*r[2] for wi, xi, r in zip(w, x, trace)) / (xx + mx*mx)
        candidates.append((0, max(0, boundary_A), tau))
    return baseline, min(candidates, key=lambda law: mse(trace, w, law))


def score(trace, baseline, law, anchor=False):
    w = weights(trace)
    result = {
        'n': len(trace), 'first_s': trace[0][0], 'last_s': trace[-1][0],
        'max_sampling_interval_s': max(b[0]-a[0] for a, b in zip(trace, trace[1:])),
        'plateau_rmse_N': math.sqrt(mse(trace, w, baseline)),
        'one_mode_rmse_N': math.sqrt(mse(trace, w, law)),
        'one_mode_end_prediction_minus_observed_N': model(trace[-1][0], law) - trace[-1][2],
    }
    if anchor:
        # Secondary test using the first hold reading of a new cycle.
        scale = trace[0][2] / model(trace[0][0], law)
        result['first_reading_scale'] = scale
        result['rescaled_one_mode_rmse_N'] = math.sqrt(mse(trace, w, law, scale))
    return result


def analyse(specimen, length, diameter, cycles):
    holds = [[r for r in cycle if r[0] >= START_S] for cycle in cycles]
    start = [r for r in holds[0] if r[0] <= SPLIT_S]
    end = [r for r in holds[0] if r[0] > SPLIT_S]
    baseline, law = fit(start)
    return {
        'specimen': specimen,
        'nominal_crosshead_displacement_over_length': 3 / length,
        'initial_area_mm2': math.pi * (diameter/2)**2,
        'max_hold_deviation_from_setpoint_mm': max(abs(r[1]-3) for data in holds for r in data),
        'fit': {'plateau_N': baseline[0], 'one_mode_asymptote_N': law[0],
                'amplitude_N': law[1], 'tau_s': law[2] if law[1] else None},
        'cycle_1_train': score(start, baseline, law),
        'cycle_1_late_test': score(end, baseline, law),
        'cycle_2_test': score(holds[1], baseline, law, True),
        'cycle_3_test': score(holds[2], baseline, law, True),
    }


def report(raw):
    return {
        'derived_from': 'Schelkow, Peyrow Hedayati, Doß & Böhm, v1, DOI 10.5281/zenodo.21333840',
        'source_license': 'https://creativecommons.org/licenses/by/4.0/',
        'source_sha256': SHA256,
        'fit_window_s': [START_S, SPLIT_S],
        'classification': 'Retrospective within-specimen transfer. No hydraulic parameter inference.',
        'specimens': [analyse(*sample) for sample in workbook(raw)]
    }


def tidy(x):
    if isinstance(x, float):
        return float(format(x, '.8g'))
    if isinstance(x, dict):
        return {k: tidy(v) for k, v in x.items()}
    if isinstance(x, list):
        return [tidy(v) for v in x]
    return x


if __name__ == '__main__':
    parser = ArgumentParser(description=__doc__)
    parser.add_argument('xlsx', type=Path, nargs='?')
    arg = parser.parse_args()
    if arg.xlsx:
        with arg.xlsx.open('rb') as stream:
            data = stream.read(SIZE+1)
    else:
        data = sys.stdin.buffer.read(SIZE+1)
    print(json.dumps(tidy(report(data)), allow_nan=False, indent=2, sort_keys=True))
