"""Assemble the standalone Phase III inspector. Python 3.9+, standard library."""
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
work_J spring_J dissipation_J storage_J residual_J residual_kg""".split()
QUANTITIES = """low_m high_m temp_C moisture support pressure_Pa gas_m3 vapor_kg
air_kg liquid_kg activity gelatinized coagulated stiffness_Pa viscosity_Pas
stress_Pa denatured conductivity_WmK""".split()


def read(path, index, columns):
    with path.open(encoding='utf-8', newline='') as stream:
        records = csv.DictReader(stream)
        if len(set(records.fieldnames)) != len(records.fieldnames):
            raise ValueError('Repeated quantity in ' + path.name)
        by_arm = {}
        for row in records:
            key = tuple(int(row[c]) for c in index)
            values = [float(row[c]) for c in columns]
            block = by_arm.setdefault(row['arm'], {})
            if not all(map(math.isfinite, values)) or key in block:
                raise ValueError(f'Non-finite or repeated record in {path.name} at {key}')
            block[key] = values
    return by_arm


def render(dest):
    traces = dest / 'traces.csv'
    fields = dest / 'fields.csv'
    inputs = dest / 'inputs.csv'
    histories = read(traces, ['s'], CHANNELS)
    profiles = read(fields, ['s', 'cell'], QUANTITIES)
    with inputs.open(encoding='utf-8', newline='') as f:
        settings = {row['arm']: row for row in csv.DictReader(f)}
    if (set(settings) != set(histories) or set(histories) != set(profiles)
            or not {'closed', 'opened'} <= set(histories)):
        raise ValueError('The files must cover the same runs, including both door controls')

    # Keep tiny treatment differences intact. Only the local display uses binary32.
    # Offset absolute pressure before conversion so a small gauge reading is preserved.
    lo, hi, pressure = map(QUANTITIES.index, ('low_m', 'high_m', 'pressure_Pa'))
    depth = CHANNELS.index('depth_m')
    point = struct.Struct('<' + 'd' * len(CHANNELS))
    layer = struct.Struct('<' + 'f' * len(QUANTITIES))
    runs, streams = {}, {}

    def pack(data):
        # Identical repeats can share a payload while retaining independent metadata.
        return streams.setdefault(data, len(streams))

    for arm, trace in histories.items():
        sections = {}
        for (s, index), cell in sorted(profiles[arm].items()):
            cells = sections.setdefault(s, [])
            base = cells[-1][hi] if cells else 0
            if index != len(cells) or cell[hi] <= cell[lo] or abs(base - cell[lo]) > 1e-12:
                raise ValueError(f'Broken section geometry at {arm}, {s} s, cell {index}')
            cell[pressure] -= 101325
            cells.append(cell)
        for s, cells in sections.items():
            if ((s,) not in trace or len(cells) != int(settings[arm]['cells'])
                    or abs(trace[s,][depth] - cells[-1][hi]) > 1e-10):
                raise ValueError(f'Inconsistent section and history at {arm}, {s} s')
        if min(trace) != (0,) or max(trace) != (1500,) or min(sections) != 0 or max(sections) != 1500:
            raise ValueError(f'Incomplete window in {arm}')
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
    page = (DISPLAY / 'page.html.in').read_text(encoding='utf-8')
    program = (DISPLAY / 'inspector.js').read_text(encoding='utf-8')
    with (dest / 'Inspector.html').open('x', encoding='utf-8', newline='\n') as out:
        out.write(page.replace('__PROGRAM__', program).replace('__PAYLOAD__', encoded))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('recordings', type=Path, help='directory containing traces.csv, fields.csv and inputs.csv')
    render(parser.parse_args().recordings)
