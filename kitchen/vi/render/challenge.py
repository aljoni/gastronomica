"""Independent rejection checks for the section exporter on the matched VI pair."""
import argparse
from copy import deepcopy
from decimal import Decimal
from pathlib import Path
import runpy

render = runpy.run_path(str(Path(__file__).with_name('render.py')))


def expect(message, fn, *args):
    try:
        fn(*args)
    except ValueError as e:
        if message not in str(e):
            raise
        print('Rejected', message)
        return
    raise AssertionError('Accepted '+message)


def run():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('recordings', type=Path)
    fields, traces, events = render['samples'](parser.parse_args().recordings, 'VI')
    marks, _ = render['schedule'](fields, traces, events)
    key = 'closed', Decimal(1200)
    if key not in fields or key[1] not in marks:
        raise AssertionError('Missing removal')
    inspect = render['inspect']
    original, totals = fields[key], traces[key]
    expected = inspect(key, original, totals, 'VI')
    cell = next(k for k, c in original.items() if c['gap_high_m'] > c['gap_low_m'])
    changes = (
        ('Broken mesh', (1, 0), 'inner_m', .001),
        ('Inverted edge', (0, 1), 'high_m', .00001),
        ('Cell outside bounds', (0, 1), 'dispersed', 1.5),
        ('Illegal damage state', cell, 'broken', 0),
        ('Invalid component', cell, 'group', -1),
        ('wet_m2 failed', (3, 1), 'contact_m2', .1),
        ('gas_m3 failed', cell, 'gas_m3', .1),
        ('mass_kg failed', (0, 1), 'dry_kg', .1),
    )
    for message, where, column, value in changes:
        altered = deepcopy(original)
        altered[where][column] = value
        expect(message, inspect, key, altered, totals, 'VI')
    missing = dict(original)
    del missing[cell]
    expect('Incomplete section', inspect, key, missing, totals, 'VI')
    expect('slits_m3 failed', inspect, key, original, dict(totals, gap_m3=.1), 'VI')
    expect('Component count disagrees', inspect, key, original, dict(totals, components=99), 'VI')
    expect('Duplicate event', render['schedule'], fields, traces, events+events[:1])
    without_peak = [r for r in events if r[2] != 'peak']
    expect('Inconsistent event', render['schedule'], fields, traces, without_peak)
    if inspect(key, original, totals, 'VI') != expected:
        raise AssertionError('Clean repeat differs')
    print('Clean inspection identical after 13 rejected modifications')


if __name__ == '__main__':
    run()
