"""Create a standalone inspector of Phase IV recordings. Python 3.9+, standard library."""
import argparse
import base64
import csv
import hashlib
import json
import math
from pathlib import Path
import struct

DISPLAY = Path(__file__).resolve().parent / 'display'
CHANNELS = """depth_m total_m3 gas_m3 pressure_Pa peak_Pa centre_C top_C mean_C support
gelatinized coagulated mass_kg liquid_kg vapor_kg air_kg vent_air_kg vent_vapor_kg
in_air_kg in_vapor_kg evap_kg condensed_kg air_C wall_C tin_C heat_J out_J in_J
work_J spring_J dissipation_J storage_J residual_J residual_kg
gap_m3 contact_m2 free_m2 broken_bands detached_bands interface_J through_air_kg
through_vapor_kg peak_void largest_gap_m""".split()
QUANTITIES = """low_m high_m temp_C moisture support pressure_Pa gas_m3 vapor_kg air_kg
liquid_kg activity gelatinized coagulated stiffness_Pa viscosity_Pas stress_Pa
denatured conductivity_WmK gap_low_m gap_high_m broken detached contact_m2 free_m2
void fracture_J""".split()
SETTINGS = """cells hz oven_C initial_C gas_fraction batch_kg area_m2 permeability_m2
diffusivity_m2_s separation_Jm2 adhesion_Jm2 open_sinv bands plane_only fixed_channels instant_rewet""".split()


def records(path, required):
    with path.open(encoding='utf-8', newline='') as stream:
        reader = csv.DictReader(stream)
        names = reader.fieldnames or []
        if len(names) != len(set(names)) or not set(['arm', *required]).issubset(names):
            raise ValueError('Unexpected header in '+path.name)
        for row in reader:
            if None in row or not all(row.values()) or not all(
                    math.isfinite(float(v)) for k, v in row.items() if k not in ('arm', 'fluid')):
                raise ValueError(f'Invalid input in {path.name} line {reader.line_num}')
            yield row


def read(path, index, columns):
    by_arm = {}
    for row in records(path, index+columns):
        key = tuple(int(row[c]) for c in index)
        block = by_arm.setdefault(row['arm'], {})
        if key in block:
            raise ValueError(f'Duplicate record in {path.name} at {key}')
        block[key] = [float(row[c]) for c in columns]
    return by_arm


def geometry(arm, profile, trace, settings):
    n = int(settings['cells'])
    area = float(settings['area_m2'])
    bands = int(settings['bands'])
    if bands < 1 or n % bands or n < 2 or area <= 0 or sorted(trace) != [(s,) for s in range(0, 1501, 5)]:
        raise ValueError(f'Incomplete or invalid history in {arm}')
    if sorted(profile) != [(s, i) for s in range(0, 1501, 20) for i in range(n)]:
        raise ValueError(f'Incomplete mesh in {arm}')
    span = n//bands
    sections = {}
    for s in range(0, 1501, 20):
        cells = sections[s] = [profile[s, i] for i in range(n)]
        height = gas = aperture = contact = free = cost = peak = largest = 0.
        broken = detached = 0
        for i, values in enumerate(cells):
            row = dict(zip(QUANTITIES, values))
            lo, hi = row['low_m'], row['high_m']
            a, b = row['gap_low_m'], row['gap_high_m']
            if not (abs(lo-height) < 1e-12 and hi > lo and lo-1e-12 <= a <= b <= hi+1e-12
                    and row['broken'] in (0, 1) and row['detached'] in (0, 1)
                    and (row['broken'] or a == b) and 0 <= row['void'] <= 1
                    and row['free_m2'] >= 0 and row['contact_m2'] >= 0
                    and area*(b-a)-1e-15 <= row['gas_m3'] <= area*(hi-lo)+1e-15):
                raise ValueError(f'Inconsistent geometry in {arm} at {s} s, cell {i}')
            if not i % span:
                broken += row['broken']
                detached += row['detached']
                zone = (row['broken'], row['detached'])
                found = False
            elif zone != (row['broken'], row['detached']) or row['fracture_J'] != 0:
                raise ValueError(f'Inconsistent band in {arm} at {s} s')
            if b > a and found:
                raise ValueError(f'Second gap in a band in {arm} at {s} s')
            found |= b > a
            cost += row['fracture_J']
            height = hi
            if hi-lo <= b-a or not math.isclose(row['void'], row['gas_m3']/(area*(hi-lo)),
                                                   abs_tol=1e-10):
                raise ValueError(f'Inconsistent gas volume in {arm} at {s} s, cell {i}')
            peak = max(peak, row['void'])
            gas += row['gas_m3']
            aperture += b-a
            largest = max(largest, b-a)
            contact += row['contact_m2']
            free += row['free_m2']
        state = dict(zip(CHANNELS, trace[s,]))
        for key, value in [('depth_m', height), ('total_m3', height*area), ('gas_m3', gas),
                           ('gap_m3', aperture*area), ('contact_m2', contact), ('free_m2', free),
                           ('broken_bands', broken), ('detached_bands', detached), ('interface_J', cost),
                           ('peak_void', peak), ('largest_gap_m', largest)]:
            if not math.isclose(state[key], value, rel_tol=1e-10, abs_tol=1e-14):
                raise ValueError(f'Inconsistent {key} in {arm} at {s} s')
    return sections


def render(dest):
    traces = dest / 'traces.csv'
    fields = dest / 'fields.csv'
    inputs = dest / 'inputs.csv'
    settings = {}
    for row in records(inputs, SETTINGS):
        if row['arm'] in settings:
            raise ValueError('Repeated arm in inputs')
        if any(row[flag] not in ('0', '1') for flag in ('plane_only', 'fixed_channels', 'instant_rewet')):
            raise ValueError('Invalid transport flag')
        settings[row['arm']] = row
    histories = read(traces, ['s'], CHANNELS)
    profiles = read(fields, ['s', 'cell'], QUANTITIES)
    if (set(settings) != set(histories) or set(histories) != set(profiles)
            or not {'closed', 'opened'} <= set(histories)):
        raise ValueError('The files must cover the same runs, including both door controls')

    # Keep even subpixel apertures and gauge offsets intact for the numeric probes.
    point = struct.Struct('<' + 'd' * len(CHANNELS))
    layer = struct.Struct('<' + 'd' * len(QUANTITIES))
    runs, streams = {}, {}

    def pack(data):
        return streams.setdefault(data, len(streams))

    for arm, trace in histories.items():
        sections = geometry(arm, profiles[arm], trace, settings[arm])
        runs[arm] = dict(
            settings=settings[arm],
            times=[s for s, in sorted(trace)],
            snapshots=sorted(sections),
            t=pack(b''.join(point.pack(*trace[k]) for k in sorted(trace))),
            f=pack(b''.join(layer.pack(*cell) for cells in sections.values() for cell in cells))
        )
    payload = dict(channels=CHANNELS, quantities=QUANTITIES, runs=runs,
                   streams=[base64.b64encode(s).decode('ascii') for s in streams],
                   hashes={p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in (traces, fields, inputs)})
    encoded = json.dumps(payload, allow_nan=False, separators=(',', ':')).replace('<', r'\u003c')
    page = (DISPLAY/'page.html.in').read_text(encoding='utf-8')
    program = (DISPLAY/'inspector.js').read_text(encoding='utf-8')
    with (dest/'Inspector.html').open('x', encoding='utf-8', newline='\n') as out:
        out.write(page.replace('__PROGRAM__', program).replace('__PAYLOAD__', encoded))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('recordings', type=Path, help='directory containing traces.csv, fields.csv and inputs.csv')
    render(parser.parse_args().recordings)
