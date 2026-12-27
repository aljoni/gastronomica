"""Reject malformed recordings before embedding in the offline inspector.

Use a single read of the largest mesh and make all changes in memory.
"""
import argparse
from pathlib import Path
import runpy
from tempfile import TemporaryDirectory

VIEWER = runpy.run_path(str(Path(__file__).resolve().parent.parent/'viewer.py'))


def reject(name, action, expected):
    try:
        action()
    except ValueError as error:
        if expected not in str(error):
            raise
        print('Rejected', name)
    else:
        raise ValueError(f'Accepted damaged data {name}')


def challenge(root):
    quantities = VIEWER['QUANTITIES']
    channels = VIEWER['CHANNELS']
    settings = next(VIEWER['records'](root/'inputs.csv', VIEWER['SETTINGS']))
    arm = settings['arm']
    def sample(source, names, indices):
        data = {}
        for row in VIEWER['records'](source, names+indices):
            if row['arm'] == arm:
                data[tuple(int(row[c]) for c in indices)] = tuple(float(row[c]) for c in names)
        return data
    fields = sample(root/'fields.csv', quantities, ['s', 'ring', 'cell'])
    trace = sample(root/'traces.csv', channels, ['s'])

    def check(section=fields, history=trace, parameters=settings):
        VIEWER['verify'](arm, section, history, parameters)
    check()
    reject('invalid vent flag', lambda: check(parameters=dict(settings, exposed='2')), 'Invalid mesh')
    reject('invalid ring count', lambda: check(parameters=dict(settings, rings='0')), 'Invalid mesh')
    reject('missing time', lambda: check(history={k:v for k,v in trace.items() if k!=(5,)}),
           'Incomplete history')
    reject('missing cell', lambda: check(section={k:v for k,v in fields.items() if k!=(0,0,0)}),
           'Incomplete mesh')
    for name, replacement in [('inner_m', -1), ('outer_m', 0), ('high_m', 0),
                              ('gap_low_m', -1), ('gap_high_m', 1), ('dispersed', 1.2),
                              ('broken', 2), ('detached', 2), ('liquid_kg', -1), ('gas_m3', 1),
                              ('support', 2), ('pressure_Pa', 0), ('contact_m2', -1)]:
        section = fields.copy()
        damaged = list(section[0,0,0])
        damaged[quantities.index(name)] = replacement
        section[0,0,0] = tuple(damaged)
        reject('fields '+name, lambda: check(section=section), 'Inconsistent')
    for name in ('depth_m','axis_m','rim_m','gap_m3','contact_m2','gas_m3','peak_dispersed',
                 'free_m2','mass_kg','largest_gap_m','broken','detached'):
        history = trace.copy()
        damaged = list(history[0,])
        damaged[channels.index(name)] += 1
        history[0,] = tuple(damaged)
        reject('traces '+name, lambda: check(history=history), 'Inconsistent '+name)
    with TemporaryDirectory() as folder:
        path = Path(folder)/'traces.csv'
        with (root/'traces.csv').open(encoding='utf-8') as file:
            header, first = next(file), next(file)
        read = VIEWER['read']
        path.write_text(header+first+first, encoding='utf-8')
        reject('duplicate timestamp', lambda: read(path, ['s'], channels), 'Duplicate record')
        path.write_text(header+first.rstrip().rsplit(',', 1)[0]+',NaN\n', encoding='utf-8')
        reject('nonfinite stream', lambda: read(path, ['s'], channels), 'Invalid input')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('recordings', type=Path)
    challenge(parser.parse_args().recordings)
