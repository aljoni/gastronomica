"""Generate the offline explorer from the exact archive and the two reference reports."""
import argparse
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

import numpy as np

import cycles


def derive(archive, primary, native):
    panels = []
    for key in cycles.GROUPS:
        group = primary['groups'][key]
        for index, (ident, info) in enumerate(group['info'].items()):
            r = cycles.read(archive, info['file'], 24)
            estimates = {k:cycles.predict(r, k, group['models'][k]['fit'])[0] for k in cycles.GRIDS}
            records = []
            for cycle, (i, j) in enumerate(zip(r.boundaries[:-1], r.boundaries[1:])):
                gaps = r.gaps[(r.gaps >= i) & (r.gaps < j)]
                indices = np.unique(np.r_[np.arange(i, j, 4), j, gaps, gaps + 1])
                s = np.column_stack([r.t, r.e*100., r.y, *estimates.values()])[indices]
                records.append(dict(points=s.round(4).tolist(),
                                    breaks=np.searchsorted(indices, gaps + 1).tolist(),
                                    score={k:round(group['models'][k]['per_cycle'][ident][cycle]['mse']**.5, 1)
                                           for k in estimates}))
            areas = native['groups'][key]['native_chord_area_J_m3'][ident]
            panels.append(dict(id=ident, group=key.replace('p','.')+'%', held=index>=3,
                               records=records, area=areas, h=round(info['gap0_um']/1000., 3),
                               r=round(info['radius_m']*1000., 3)))
    return panels


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('archive', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    root = Path(__file__).parent
    primary = json.loads((root/'cycles.json').read_text())
    native = json.loads((root/'sensitivity.json').read_text())
    digest = hashlib.sha256()
    with args.archive.open('rb') as f:
        for block in iter(lambda:f.read(1048576), b''):
            digest.update(block)
    if (digest.hexdigest() != cycles.DIGEST or primary['SHA256'] != cycles.DIGEST or
            native['SHA256'] != cycles.DIGEST or primary['stride'] != 24 or primary['late_tare']):
        parser.error('Unexpected source or analysis configuration')
    with ZipFile(args.archive) as z:
        payload = json.dumps(derive(z, primary, native), separators=(',', ':'), allow_nan=False)
    template = (root/'viewer.in').read_text(encoding='utf-8')
    if template.count('@SERIES@') != 1:
        raise ValueError('Expected one series slot')
    with args.output.open('x', encoding='utf-8') as f:
        f.write(template.replace('@SERIES@', payload))


if __name__ == '__main__':
    main()
