"""Exercise inspector rejection on damaged temporary copies only."""
import argparse
import csv
import io
from pathlib import Path
import runpy
from tempfile import TemporaryDirectory

VIEWER = runpy.run_path(str(Path(__file__).resolve().parent.parent/'viewer.py'))


def changed(text, target, field, value):
    rows = text[target].splitlines()
    if field == 'missing':
        rows.pop(len(rows)//2)
    elif field == 'repeated':
        rows.append(rows[1])
    else:
        header, first = list(csv.reader(rows[:2]))
        first[header.index(field)] = value
        out = io.StringIO()
        csv.writer(out, lineterminator='\n').writerow(first)
        rows[1] = out.getvalue().rstrip('\n')
    return '\n'.join(rows)+'\n'


def challenge(root):
    raw = {name:(root/(name+'.csv')).read_text(encoding='utf-8')
           for name in ('traces', 'fields', 'inputs')}
    for target, field, value, reason in (
        ('inputs', 'repeated', '', 'Repeated arm'),
        ('inputs', 'missing', '', 'same runs'),
        ('inputs', 'instant_rewet', '2', 'Invalid transport flag'),
        ('inputs', 'plane_only', '2', 'Invalid transport flag'),
        ('inputs', 'fixed_channels', '-1', 'Invalid transport flag'),
        ('traces', 'missing', '', 'Incomplete'),
        ('traces', 'repeated', '', 'Duplicate record'),
        ('traces', 'depth_m', '100', 'Inconsistent depth'),
        ('traces', 'gap_m3', '100', 'Inconsistent gap'),
        ('traces', 'largest_gap_m', '100', 'Inconsistent largest'),
        ('traces', 'contact_m2', '100', 'Inconsistent contact'),
        ('traces', 'broken_bands', '100000', 'Inconsistent broken'),
        ('fields', 'missing', '', 'Incomplete mesh'),
        ('fields', 'pressure_Pa', 'NaN', 'Invalid input'),
        ('fields', 'gap_low_m', '-1', 'Inconsistent geometry'),
        ('fields', 'gap_high_m', '1', 'Inconsistent geometry'),
        ('fields', 'void', '1.1', 'Inconsistent geometry'),
        ('fields', 'detached', '2', 'Inconsistent geometry'),
        ('fields', 'fracture_J', '100', 'Inconsistent interface')):
        with TemporaryDirectory() as folder:
            d = Path(folder)
            for file, payload in raw.items():
                if file == target:
                    payload = changed(raw, target, field, value)
                (d/(file+'.csv')).write_bytes(payload.encode('utf-8'))
            try:
                VIEWER['render'](d)
            except ValueError as error:
                if reason not in str(error) or (d/'Inspector.html').exists():
                    raise
                print('Rejected', target, field)
            else:
                raise ValueError(f'Accepted invalid {target} {field}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('recordings', type=Path)
    challenge(parser.parse_args().recordings)
