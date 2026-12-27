"""Build a self-contained offline viewer from Phase V numerical recordings."""
import argparse
import base64
import csv
import hashlib
import json
import math
from pathlib import Path
import struct

DISPLAY = Path(__file__).resolve().parent / 'display'
CHANNELS = """air_C tin_C door depth_m axis_m rim_m mass_kg liquid_kg vapor_kg air_kg
gas_m3 gap_m3 contact_m2 free_m2 peak_Pa mean_C support broken detached max_move_m
interface_J shape_J radial_heat_J radial_liquid_kg radial_air_kg radial_vapor_kg heat_J
out_J in_J work_J storage_J residual_J residual_kg peak_dispersed largest_gap_m wall_load_Pa
in_air_kg in_vapor_kg out_air_kg out_vapor_kg evap_kg condensed_kg dissipation_J defect_J
shape_loss_J max_correction_K""".split()
QUANTITIES = """inner_m outer_m low_m high_m gap_low_m gap_high_m temp_C moisture
pressure_Pa stress_Pa support gelatinized coagulated broken detached contact_m2
free_m2 gas_m3 dry_kg liquid_kg air_kg vapor_kg conductivity_WmK dispersed""".split()
SETTINGS = """rings cells hz bands oven_C initial_C gas_fraction area_m2 flour_kg egg_kg
fluid_kg tin_C set_Pa permeability_m2 diffusivity_m2_s separation_Jm2 adhesion_Jm2 open_sinv
shear_Pa viscosity_Pas radial_scale bridge_m damping_s instant_rewet exposed""".split()


def records(path, required):
    with path.open(encoding='utf-8', newline='') as stream:
        reader = csv.DictReader(stream)
        names = reader.fieldnames or []
        if len(names) != len(set(names)) or not set(['arm', *required]).issubset(names):
            raise ValueError('Unexpected header in '+path.name)
        for row in reader:
            if None in row or not all(row.values()) or not all(
                    math.isfinite(float(row[k])) for k in required):
                raise ValueError(f'Invalid input in {path.name} line {reader.line_num}')
            yield row


def read(path, index, columns):
    by_arm = {}
    for row in records(path, index+columns):
        key = tuple(int(row[c]) for c in index)
        block = by_arm.setdefault(row['arm'], {})
        if key in block:
            raise ValueError(f'Duplicate record in {path.name} at {key}')
        block[key] = tuple(float(row[c]) for c in columns)
    return by_arm


def configuration(row):
    n, r, bands = (int(row[k]) for k in ('cells', 'rings', 'bands'))
    if not (2 <= n <= 512 and 1 <= r <= 32 and 1 <= bands <= n and n % bands == 0
            and int(row['hz']) > 0 and float(row['area_m2']) > 0
            and row.get('fluid') and row['exposed'] in ('0', '1')
            and row['instant_rewet'] in ('0', '1')):
        raise ValueError('Invalid mesh or timing')
    return n, r, bands


def verify(arm, profile, trace, settings):
    n, rings, bands = configuration(settings)
    span = n//bands
    area = float(settings['area_m2'])
    if sorted(trace) != [(s,) for s in range(0, 1501, 5)]:
        raise ValueError(f'Incomplete history in {arm}')
    if len(profile) != rings*n*76:
        raise ValueError(f'Incomplete mesh in {arm}')
    for s in range(0, 1501, 20):
        axis = rim = previous = peak = total = aperture = largest = contact = free = gas = mass = 0.
        broken = detached = 0
        for ring in range(rings):
            height = 0.
            for layer in range(n):
                if (s, ring, layer) not in profile:
                    raise ValueError(f'Incomplete mesh in {arm}')
                cell = dict(zip(QUANTITIES, profile[s, ring, layer]))
                lo, hi = cell['low_m'], cell['high_m']
                a, b = cell['gap_low_m'], cell['gap_high_m']
                if layer == 0:
                    inner, outer = cell['inner_m'], cell['outer_m']
                    footprint = math.pi*(outer-inner)*(outer+inner)
                if not (abs(lo-height) < 1e-12 and hi > lo and lo-1e-12 <= a <= b <= hi+1e-12
                        and abs(previous-inner) < 1e-12 and 0 <= inner < outer
                        and cell['inner_m'] == inner and cell['outer_m'] == outer
                        and cell['broken'] in (0, 1) and cell['detached'] in (0, 1)
                        and (cell['broken'] or a == b) and 0 <= cell['dispersed'] <= 1
                        and cell['free_m2'] >= 0 and cell['contact_m2'] >= 0
                        and (cell['contact_m2'] == 0 or ring == rings-1 and not cell['detached'])
                        and cell['pressure_Pa'] > 0 and 0 <= cell['support'] <= 1
                        and 0 <= cell['moisture'] <= 1 and hi-lo > b-a
                        and all(cell[k] >= 0 for k in ('liquid_kg', 'air_kg', 'vapor_kg', 'dry_kg'))):
                    raise ValueError(f'Inconsistent geometry in {arm} at {s} s, ring {ring}, cell {layer}')
                if not layer % span:
                    broken += cell['broken']
                    detached += cell['detached']
                    flags = cell['broken'], cell['detached']
                    found = False
                elif flags != (cell['broken'], cell['detached']):
                    raise ValueError(f'Inconsistent band in {arm} at {s} s')
                if b > a and found:
                    raise ValueError(f'Second gap in a band in {arm} at {s} s')
                found |= b > a
                volume = footprint*(hi-lo)
                gap = footprint*(b-a)
                if not math.isclose(gap+cell['dispersed']*(volume-gap), cell['gas_m3'],
                                    rel_tol=1e-10, abs_tol=1e-16):
                    raise ValueError(f'Inconsistent gas inventory in {arm} at {s} s')
                height = hi
                total += volume
                gas += cell['gas_m3']
                mass += cell['dry_kg']+cell['air_kg']+cell['liquid_kg']+cell['vapor_kg']
                contact += cell['contact_m2']
                free += cell['free_m2']
                aperture += gap
                peak = max(peak, cell['dispersed'])
                largest = max(largest, b-a)
            previous = outer
            if not ring:
                axis = height
            rim = height
        if not math.isclose(math.pi*previous**2, area, rel_tol=1e-11):
            raise ValueError('Incomplete footprint')
        state = dict(zip(CHANNELS, trace[s,]))
        for key, value in [('depth_m', total/area), ('axis_m', axis), ('rim_m', rim),
                           ('gap_m3', aperture), ('contact_m2', contact), ('free_m2', free),
                           ('broken', broken), ('detached', detached), ('gas_m3', gas),
                           ('peak_dispersed', peak), ('largest_gap_m', largest), ('mass_kg', mass)]:
            if not math.isclose(state[key], value, rel_tol=1e-10, abs_tol=1e-14):
                raise ValueError(f'Inconsistent {key} in {arm} at {s} s, {value} != {state[key]}')


def render(dest):
    traces, fields, inputs = [dest/name for name in ('traces.csv', 'fields.csv', 'inputs.csv')]
    settings = {}
    for row in records(inputs, SETTINGS):
        if row['arm'] in settings:
            raise ValueError('Repeated arm in inputs')
        configuration(row)
        settings[row['arm']] = row
    histories = read(traces, ['s'], CHANNELS)
    profiles = read(fields, ['s', 'ring', 'cell'], QUANTITIES)
    if (set(settings) != set(histories) or set(histories) != set(profiles)
            or not {'closed', 'opened'} <= set(histories)):
        raise ValueError('The files must cover the same runs, including both door controls')

    # Preserve binary64 values, also for apertures far below a display pixel.
    runs, streams = {}, {}

    def pack(block, names):
        row = struct.Struct('<' + 'd' * len(names))
        data = b''.join(row.pack(*block[key]) for key in sorted(block))
        return streams.setdefault(data, len(streams))

    for arm, trace in histories.items():
        profile = profiles.pop(arm)
        verify(arm, profile, trace, settings[arm])
        runs[arm] = dict(settings=settings[arm], times=list(range(0, 1501, 5)),
                         snapshots=list(range(0, 1501, 20)),
                         t=pack(trace, CHANNELS), f=pack(profile, QUANTITIES))
    payload = dict(channels=CHANNELS, quantities=QUANTITIES, runs=runs,
                   streams=[base64.b64encode(s).decode('ascii') for s in streams],
                   hashes={p.name: hashlib.sha256(p.read_bytes()).hexdigest()
                           for p in (traces, fields, inputs)})
    encoded = json.dumps(payload, allow_nan=False, separators=(',', ':')).replace('<', r'\u003c')
    page = (DISPLAY/'page.html.in').read_text(encoding='utf-8')
    program = (DISPLAY/'inspector.js').read_text(encoding='utf-8')
    with (dest/'Inspector.html').open('x', encoding='utf-8', newline='\n') as out:
        out.write(page.replace('__PROGRAM__', program).replace('__PAYLOAD__', encoded))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('recordings', type=Path, help='directory containing traces.csv, fields.csv and inputs.csv')
    render(parser.parse_args().recordings)
