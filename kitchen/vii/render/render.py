"""Regenerate the paired release atlas from three sets of numerical recordings."""
import argparse
import csv
import json
import runpy
import subprocess
import tempfile
from collections import defaultdict
from math import fsum, pi
from pathlib import Path

HERE = Path(__file__).resolve().parent
PREV = HERE.parents[1] / 'vi/render'
vi = runpy.run_path(str(PREV / 'render.py'))
require, digest, save = (vi[k] for k in ['require', 'digest', 'save'])
ARMS = ('closed', 'opened')
AGES = (0, 1, 5, 10)
STATE = 'displacement_m velocity_ms base_N pressure_N shear_N weight_N'.split()
ids = 'ring cell half body lower upper left right broken'.split()
table = {
    'sections': 'ring cell half body inner_m outer_m low_m high_m temp_C moisture support '.split()+STATE,
    'chambers': 'ring cell lower upper low_m high_m pressure_Pa area_m2 thrust_N contact_N air_kg vapor_kg'.split(),
    'bridges': 'left right radius_m area_m2 shear_Pa force_N broken'.split(),
}


def read(folder, name):
    blocks = defaultdict(list)
    with (folder / (name+'.csv')).open(encoding='utf-8', newline='') as f:
        data = csv.DictReader(f, strict=True)
        require(set(['arm', 's', 'ms']+table[name]) <= set(data.fieldnames), 'Missing '+name+' fields')
        for source in data:
            key = (source['arm'], float(source['s']), float(source['ms']))
            r = vi['numbers'](source, table[name])
            for k in r.keys() & set(ids):
                require(r[k] == int(r[k]) and r[k] >= 0, 'Nonintegral or negative identifier')
                r[k] = int(r[k])
            blocks[key].append(r)
    return blocks


def verify(key, sections, chambers, bonds, original):
    """Check each half independently. Geometric overlap alone never adds a bond."""
    errors = defaultdict(float)

    def near(k, x, y, tol=1e-11):
        e = abs(x-y)
        require(e <= tol, f'{key} {k} error {e} exceeds {tol}')
        errors[k] = max(errors[k], e)

    rows = sorted(sections, key=lambda r: (r['ring'], r['cell'], r['half']))
    expected = [(i, j, h) for i in range(4) for j in range(16) for h in (0, 1)]
    require([(r['ring'], r['cell'], r['half']) for r in rows] == expected, 'Missing or unordered halves')
    spans = {(r['ring'], r['cell']): r for r in chambers}
    openings = {ij for ij, r in original.items() if r['gap_high_m'] > r['gap_low_m']}
    require(set(spans) == openings and len(spans) == len(chambers), 'Mismatched chamber census')
    bodies = {}
    initial = defaultdict(list)
    pressures, shear = defaultdict(float), defaultdict(float)
    translated = []
    volume, source_volume = [], []
    for n, r in enumerate(rows):
        i, j, h = expected[n]
        prev = original[i,j]
        ri, ro = r['inner_m'], r['outer_m']
        lo, hi = r['low_m'], r['high_m']
        require(0 <= ri < ro and hi > lo >= -1e-11, 'Nonpositive slab or penetration of floor')
        for edge in ('inner_m', 'outer_m'):
            near('radii_m', r[edge], prev[edge])
        near('temp_C', r['temp_C'], prev['temp_C'], 1e-7)
        for k in ('moisture','support'):
            near(k, r[k], prev[k], 1e-9)
        bottom, top = (prev['gap_high_m'], prev['high_m']) if h else (prev['low_m'], prev['gap_low_m'])
        dz = r['displacement_m']
        if key[2] == 0:
            near('launch_m', dz, 0.)
        near('translation_m', lo, bottom+dz)
        near('translation_m', hi, top+dz)
        area = pi*(ro-ri)*(ro+ri)
        volume.append(area*(hi-lo))
        source_volume.append(pi*(prev['outer_m']**2-prev['inner_m']**2)*(top-bottom))
        bid = r['body']
        initial[bid].extend((bottom,top))
        state = [i, *[r[k] for k in STATE]]
        require(state == bodies.setdefault(bid, state), 'Contradictory body fields')
        following = rows[n+1] if n % 32 != 31 else None
        gap = spans.get((i, j)) if h == 0 else None
        if gap is None and following:
            near('contiguous_m', hi, following['low_m'])
        if gap is not None:
            require(gap['lower'] == bid and gap['upper'] == following['body'] != bid, 'Wrong opposed bodies')
            near('aperture_m', gap['low_m'], hi)
            near('aperture_m', gap['high_m'], following['low_m'])
            require(following['low_m'] >= hi-1e-11 and gap['pressure_Pa'] > 0, 'Inverted opening')
            if key[0] == 'zero':
                require(gap['area_m2'] == 0, 'The zero-area control cannot carry gas thrust')
            else:
                require(0 < gap['area_m2'] <= area+1e-13, 'Loaded area outside face')
            require(gap['air_kg']>=0 and gap['vapor_kg']>=0, 'Negative inventory')
            pressures[gap['lower']] -= gap['thrust_N']
            pressures[gap['upper']] += gap['thrust_N']
            near('pressure_force_N', gap['thrust_N'], (gap['pressure_Pa']-101325)*gap['area_m2'], 1e-6)
        q = dict(arm=key[0], s=key[1], ms=key[2], ring=i, cell=j, half=h, body=bid,
                 inner_mm=ri*1000, outer_mm=ro*1000, low_mm=lo*1000, high_mm=hi*1000,
                 next_mm=(following['low_m'] if gap else hi)*1000,
                 gauge_kPa=(gap['pressure_Pa']-101325)/1000 if gap else '',
                 displacement_mm=dz*1000, temp_C=r['temp_C'], support=r['support'], moisture=r['moisture'])
        translated.append(q)
    near('matrix_m3', fsum(volume), fsum(source_volume), 1e-13)
    seen = set()
    for b in bonds:
        l, r = b['left'], b['right']
        require(l in bodies and r in bodies and bodies[l][0]+1 == bodies[r][0], 'Bad ring pair')
        require((l,r) not in seen and b['area_m2'] > 0 and b['broken'] in (0,1), 'Bad bond')
        seen.add((l,r))
        near('bridge_radius_m', b['radius_m'], original[bodies[l][0],0]['outer_m'])
        height = min(max(initial[l]),max(initial[r])) - max(min(initial[l]),min(initial[r]))
        near('bridge_area_m2', b['area_m2'], 2*pi*b['radius_m']*height, 1e-13)
        shear[l] += b['force_N']
        shear[r] -= b['force_N']
        require(not b['broken'] or b['force_N'] == 0, 'Failed bond transmitting traction')
        near('shear_force_N', b['force_N'], b['area_m2']*b['shear_Pa'], 1e-6)
    for bid, state in bodies.items():
        near('body_pressure_N', state[4], pressures[bid], 1e-6)
        near('body_shear_N', state[5], shear[bid], 1e-6)
    return translated, bodies, errors


def inputs(paths):
    for phase, folder in zip(['V','VI','VII'], paths):
        sources = list(vi['BASE'])
        if phase == 'VI':
            sources += list(vi['EVENTS'])
        elif phase == 'VII':
            sources = [f+'.csv' for f in table]
        for name in sources:
            yield digest(folder/name)+'  '+phase+'/'+name


def history(folder, phase):
    fields, traces, events = vi['samples'](folder, phase)
    marks, _ = vi['schedule'](fields, traces, events)
    marks = {float(t): title for t, title in marks.items() if t != 160.25}
    recorded = []
    for key in sorted(fields):
        a, s = key
        if (phase == 'V' and s == 1200) or (phase == 'VI' and s in marks):
            for r in vi['inspect'](key, fields[key], traces[key], phase)[0]:
                recorded.append(dict(phase=phase, **{k:r[k] for k in vi['VOLUME']}))
    return fields, traces, marks, recorded


def export(paths, dest):
    _, _, _, old = history(paths[0], 'V')
    fields, traces, marks, past = history(paths[1], 'VI')
    controls = old+past
    save(dest/'controls.csv', controls[0].keys(), controls)
    sections, chambers, bonds = [read(paths[2], name) for name in table]
    keys = {(arm, t, ms) for arm in ARMS for t in marks for ms in AGES}
    require(set(sections) == keys and set(chambers) <= keys and set(bonds) <= keys, 'Missing or extra release')
    worst = defaultdict(float)
    frames, geometry, body_rows, records = [], [], [], []
    for key in sorted(keys):
        arm, t, ms = key
        rows, bodies, errors = verify(key, sections[key], chambers[key], bonds[key], fields[arm,t])
        geometry.extend(rows)
        for k, err in errors.items():
            worst[k] = max(worst[k], err)
        trace = traces[arm,t]
        h = [r['high_mm'] for r in rows if r['cell'] == 15 and r['half'] == 1]
        avg = fsum(r['high_mm']*(r['outer_mm']**2-r['inner_mm']**2)/32**2 for r in rows
                   if r['cell'] == 15 and r['half'] == 1)
        if ms == 0:
            require(abs(avg/1e3-trace['depth_m']) < 1e-11, 'Depth at launch')
        frames.append(dict(arm=arm, s=t, ms=ms, plate='%02d'%(list(marks).index(t)+1), title=marks[t],
                           source_mm=trace['depth_m']*1000, mean_top_mm=avg, centre_mm=h[0], rim_mm=h[-1],
                           edges=int(trace['edges']), bodies=len(bodies), chambers=len(chambers[key]),
                           bonds=len(bonds[key]), broken=sum(r['broken'] for r in bonds[key]),
                           base_N=fsum(v[3] for v in bodies.values()),
                           max_shift_mm=max(abs(v[1]) for v in bodies.values())*1000))
        for bid, vals in bodies.items():
            body_rows.append(dict(arm=arm, s=t, ms=ms, body=bid, ring=vals[0], **dict(zip(STATE, vals[1:]))))
        records.append(dict(frame=frames[-1],bodies=bodies, bonds=bonds[key], gas=chambers[key],
                            cells=[[r[k] for k in 'ring cell half body inner_mm outer_mm low_mm high_mm temp_C'.split()]
                                   for r in rows]))
    save(dest/'geometry.csv', geometry[0].keys(), geometry)
    save(dest/'frames.csv', frames[0].keys(), frames)
    save(dest/'bodies.csv', body_rows[0].keys(), body_rows)
    for name, data in [('bridges', bonds), ('chambers', chambers)]:
        save(dest/(name+'.csv'), ['arm','s','ms']+table[name],
             [dict(arm=a,s=t,ms=ms,**r) for (a,t,ms) in sorted(keys) for r in data[a,t,ms]])
    summary = [f'{len(keys)} release snapshots, {len(geometry)} half slabs', 'Largest absolute reconstruction errors']
    summary += [f'{k} {v:.12g}' for k,v in sorted(worst.items())]
    (dest/'audit.txt').write_text('\n'.join(summary+['Source SHA-256', *inputs(paths)])+'\n',encoding='utf-8')
    return records


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('V', 'VI', 'VII', 'stills'):
        parser.add_argument(name, type=Path)
    parser.add_argument('--preview', action='store_true')
    args = parser.parse_args()
    dest = args.stills
    dest.mkdir(parents=True, exist_ok=False)
    records = export([args.V, args.VI, args.VII], dest)
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(['javac','--release','21','-encoding','UTF-8','-Xlint:all','-Werror',
                        '-d',tmp,str(PREV/'Cup.java'),str(HERE/'ReleaseAtlas.java')], check=True)
        subprocess.run(['java','-Djava.awt.headless=true','-Xmx480m','-cp',tmp,'ReleaseAtlas',
                        str(dest),'preview' if args.preview else 'native'], check=True)
    source = (HERE/'inspector.html').read_text(encoding='utf-8')
    payload = json.dumps(records, separators=(',',':'), allow_nan=False).replace('<',r'\u003c')
    (dest/'Inspector.html').write_text(source.replace('/*DATA*/[]',payload).replace('/*TRIAL*/false',
                                        'true' if args.preview else 'false'),encoding='utf-8')
    files = sorted(f for f in dest.rglob('*') if f.is_file())
    (dest/'SHA256SUMS').write_text(''.join(f'{digest(f)}  {f.relative_to(dest).as_posix()}\n' for f in files),
                                  encoding='utf-8')


if __name__ == '__main__':
    main()
