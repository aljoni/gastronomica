"""Inspect paired spatial recordings without network access or a graphical desktop."""
import argparse
import csv
from decimal import Decimal
from hashlib import sha256
from math import pi, fsum, isfinite
from pathlib import Path
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
ARMS = ('closed', 'opened')
BASE = ('fields.csv', 'traces.csv')
EVENTS = ('events.csv', 'events-fields.csv', 'events-traces.csv')
BOUNDS = ('inner_m', 'outer_m', 'low_m', 'high_m', 'gap_low_m', 'gap_high_m')
STATE = ('temp_C', 'moisture', 'pressure_Pa', 'dispersed', 'support', 'broken', 'detached',
         'contact_m2', 'free_m2', 'gas_m3', 'dry_kg', 'liquid_kg', 'air_kg', 'vapor_kg')
TOTALS = ('depth_m', 'mass_kg', 'gas_m3', 'gap_m3', 'contact_m2', 'free_m2', 'broken', 'detached',
          'axis_m', 'rim_m', 'mean_C', 'peak_Pa', 'peak_dispersed', 'support')
VOLUME = ('arm', 's', 'ring', 'cell', *(k[:-2]+'_mm' for k in BOUNDS), *STATE,
          'group', 'cell_m3', 'slit_m3', 'matrix_m3', 'gas_fraction')
FACES = ('reaction_Pa', 'face_stress_Pa', 'face_J')
GRAPH = ('components', 'edges')
RADIUS, RIM = .032, .030


def require(condition, why):
    if not condition:
        raise ValueError(why)


def records(path):
    with path.open(encoding='utf-8', newline='') as f:
        table = csv.DictReader(f, strict=True)
        require(table.fieldnames and len(set(table.fieldnames)) == len(table.fieldnames), 'Invalid header')
        for r in table:
            if r['arm'] not in ARMS:
                continue
            require(None not in r and all(r.values()), 'Incomplete row in '+path.name)
            t = Decimal(r['s'])
            require(t.is_finite() and 0 <= t <= 1500, 'Bad time in '+path.name)
            yield (r['arm'], t), r


def numbers(r, keys):
    result = {k: float(r[k]) for k in keys}
    require(all(isfinite(v) for v in result.values()), 'Nonfinite record')
    return result


def digest(path):
    h = sha256()
    with path.open('rb') as f:
        for data in iter(lambda: f.read(1 << 20), b''):
            h.update(data)
    return h.hexdigest()


def save(path, keys, rows):
    with path.open('x', newline='', encoding='utf-8') as f:
        w = csv.DictWriter(f, fieldnames=keys, lineterminator='\n')
        w.writeheader()
        w.writerows(rows)


def merge(a, b):
    for key in a.keys() & b.keys():
        require(a[key] == b[key], 'Disagreement at coincident event '+str(key))
    a.update(b)


def samples(path, phase):
    fields, traces = {}, {}
    for (arm, s), raw in records(path/'fields.csv'):
        row = numbers(raw, BOUNDS+STATE+(FACES if phase == 'VI' else ()))
        col = int(raw['ring']), int(raw['cell'])
        block = fields.setdefault((arm, s), {})
        require(col not in block, 'Duplicate cell')
        row['group'] = int(raw['group']) if phase == 'VI' else -1
        block[col] = row
    for key, raw in records(path/'traces.csv'):
        require(key not in traces, 'Duplicate trace')
        traces[key] = numbers(raw, TOTALS+(GRAPH if phase == 'VI' else ()))
    require(set(fields) == {(a, s) for a in ARMS for s in range(0, 1501, 20)}, 'Incomplete regular sections')
    require(set(traces) == {(a, s) for a in ARMS for s in range(0, 1501, 5)}, 'Incomplete regular traces')
    events = []
    if phase == 'VI':
        extra, values = {}, {}
        for key, raw in records(path/'events-fields.csv'):
            row = numbers(raw, BOUNDS+STATE+(FACES if phase == 'VI' else ()))
            col = int(raw['ring']), int(raw['cell'])
            block = extra.setdefault(key, {})
            row['group'] = int(raw['group'])
            require(col not in block or block[col] == row, 'Conflicting event cell')
            block[col] = row
        for key, raw in records(path/'events-traces.csv'):
            row = numbers(raw, TOTALS+(GRAPH if phase == 'VI' else ()))
            require(key not in values or values[key] == row, 'Conflicting event trace')
            values[key] = row
        for (arm, s), r in records(path/'events.csv'):
            events.append((arm, s, r['event']))
        expected = {(a, s) for _, s, _ in events for a in ARMS}
        require(set(extra) == set(values) == expected and expected, 'Unpaired events')
        merge(fields, extra)
        merge(traces, values)
    return fields, traces, events


def inspect(key, block, trace, phase):
    """Integrate the full solids of revolution again using exported lengths."""
    arm, t = key
    n, m = max(i for i, _ in block)+1, max(j for _, j in block)+1
    require(set(block) == {(i, j) for i in range(n) for j in range(m)}, 'Incomplete section')
    rows = []
    previous = contact = exposed = 0.
    errors = {}
    def compare(k, value, reference, tolerance):
        require(abs(value-reference) <= tolerance, f'{key} {k} failed at {value} vs {reference}')
        errors[k] = max(errors.get(k, 0.), abs(value-reference))
    for i in range(n):
        z = 0.
        for j in range(m):
            c = block[i, j]
            a, b, lo, hi, p, q = (c[k] for k in BOUNDS)
            require(0 <= a < b and 0 <= lo <= p <= q <= hi and hi-lo > q-p, 'Inverted edge')
            require(a == previous and b == block[i, 0]['outer_m'] and z == lo, 'Broken mesh')
            require(c['broken'] in (0, 1) and c['detached'] in (0, 1) and (c['broken'] or q == p)
                    and (i == n-1 or not c['detached']), 'Illegal damage state')
            require(c['pressure_Pa'] > 0 and all(0 <= c[k] <= 1 for k in ('moisture','dispersed','support'))
                    and all(c[k] >= 0 for k in ('dry_kg','liquid_kg','air_kg','vapor_kg')), 'Cell outside bounds')
            if phase == 'VI':
                require((0 <= c['group'] < n*m) if q > p else c['group'] == -1, 'Invalid component')
            z = hi
            mm = [c[k]*1e3 for k in BOUNDS]
            r, R, L, H, P, Q = mm
            area = pi*(R**2-r**2)
            slit = area*(Q-P)*1e-9
            matrix = area*((P-L)+(H-Q))*1e-9
            volume = area*(H-L)*1e-9
            compare('cell_m3', slit+matrix, volume, 1e-18)
            compare('gas_m3', slit+c['dispersed']*matrix, c['gas_m3'], 1e-16)
            wet = free = 0.
            for left, right in ((lo,p), (q,hi)):
                if i == n-1 and not c['detached']:
                    wet += 2*pi*b*max(0., min(right,RIM)-left)
                for k, radius in ((i-1,a), (i+1,b)):
                    if k >= 0:
                        stop = RIM if k == n else block[k, m-1]['high_m']
                        free += 2*pi*radius*max(0., right-max(left, stop))
            if j == m-1:
                free += area*1e-6
            compare('wet_m2', wet, c['contact_m2'], 1e-15)
            compare('free_m2', free, c['free_m2'], 1e-15)
            contact += wet
            exposed += free
            record = (arm, t, i, j, *mm, *(c[k] for k in STATE), c['group'],
                      volume, slit, matrix, c['gas_m3']/volume)
            rows.append(dict(zip(VOLUME, record)))
            if phase == 'VI':
                rows[-1].update({k: c[k] for k in FACES})
        previous = b
    if phase == 'VI':
        groups = {}
        for r in rows:
            if r['group'] >= 0:
                groups.setdefault(r['group'], []).append(r)
        require(len(groups) == trace['components'], 'Component count disagrees with trace')
        for g, members in groups.items():
            require(g == min(r['ring']*m+r['cell'] for r in members), 'Incorrect component label')
            pending = {g}
            for _ in members:
                for a in members:
                    if a['ring']*m+a['cell'] not in pending:
                        continue
                    for b in members:
                        if (abs(a['ring']-b['ring']) == 1 and
                                min(a['gap_high_mm'], b['gap_high_mm']) >
                                max(a['gap_low_mm'], b['gap_low_mm'])):
                            pending.add(b['ring']*m+b['cell'])
            require(len(pending) == len(members), 'Unreachable member in component')
    compare('bore_m', previous, RADIUS, 1e-15)
    compare('volume_m3', fsum(r['cell_m3'] for r in rows), trace['depth_m']*pi*RADIUS**2, 1e-15)
    compare('slits_m3', fsum(r['slit_m3'] for r in rows), trace['gap_m3'], 1e-15)
    compare('all_gas_m3', fsum(r['gas_m3'] for r in rows), trace['gas_m3'], 1e-15)
    compare('contact_m2', contact, trace['contact_m2'], 1e-14)
    compare('exposed_m2', exposed, trace['free_m2'], 1e-14)
    compare('axis_m', block[0,m-1]['high_m'], trace['axis_m'], 1e-15)
    compare('rim_m', block[n-1,m-1]['high_m'], trace['rim_m'], 1e-15)
    compare('mass_kg', fsum(r[k] for r in rows for k in ('dry_kg','liquid_kg','air_kg','vapor_kg')),
            trace['mass_kg'], 1e-13)
    compare('pressure_Pa', max(r['pressure_Pa'] for r in rows), trace['peak_Pa'], 1e-6)
    compare('dispersed', max(r['dispersed'] for r in rows), trace['peak_dispersed'], 1e-12)
    return rows, errors


def schedule(fields, traces, events):
    marks = {Decimal(s): title for s, title in (
        (0, 'Initial state'), (120, 'Early heating'), (480, 'Door opens in B'), (500, 'Door closes in B'),
        (600, 'After the intervention'), (1200, 'Removal'), (1500, 'After resting'))}
    notes = []
    labels = [('first_break','First separation','broken'),('first_gap','First open slit','gap_m3'),
              ('peak','Peak volume','depth_m')]
    if events:
        labels.append(('first_link','First gas link','edges'))
    recorded = {(arm,e):t for arm,t,e in events}
    require(len(recorded) == len(events), 'Duplicate event label')
    times = {}
    for i, arm in enumerate(ARMS):
        for e, name, k in labels:
            def event(series):
                time = sorted(t for a,t in series if a == arm)
                if k == 'depth_m':
                    return max(time, key=lambda s: traces[arm,s][k])
                return next((s for s in time if traces[arm,s][k] > 0), None)
            x, y = event(fields), event(traces)
            if events:
                require(recorded.get((arm,e)) == x == y, 'Inconsistent event time '+arm+' '+e)
            notes.append(dict(arm=arm, event=e, trace_s=y if y is not None else 'absent',
                              section_s=x if x is not None else 'absent'))
            if x is not None:
                times.setdefault(x, {}).setdefault(name, []).append('AB'[i])
    for s, titles in times.items():
        if 'First open slit' in titles and 'First separation' in titles:
            titles = {'First break and gap': titles['First open slit'],
                      **{n: names for n,names in titles.items() if n not in ('First separation','First open slit')}}
        subtitle='   /   '.join(n+' · '+' + '.join(names) for n,names in titles.items())
        marks[s] = subtitle if events else 'Sampled '+subtitle[:1].lower()+subtitle[1:]
    require(all(s in marks for _,s,_ in events), 'Unidentified event')
    return dict(sorted(marks.items())), notes


def export(source, dest, phase):
    fields, traces, events = samples(source, phase)
    marks, notes = schedule(fields, traces, events)
    numbers = {s: f"{i:02d}" for i, s in enumerate(marks, start=1)}
    err, geometry, frames = {}, [], []
    for (arm, t), cells in sorted(fields.items()):
        trace = traces[arm, t]
        rows, worst = inspect((arm,t), cells, trace, phase)
        geometry.extend(rows)
        for k, value in worst.items():
            err[k] = max(value, err.get(k,0.))
        frames.append(dict(arm=arm,s=t,plate=numbers.get(t, ''),title=marks.get(t, ''),**trace))
    save(dest/'geometry.csv', geometry[0].keys(), geometry)
    save(dest/'frames.csv', frames[0].keys(), frames)
    save(dest/'sampling.csv', notes[0].keys(), notes)
    report = [f'Phase {phase}, {len(frames)} sections, {len(geometry)} annular cells',
              f'{len(marks)} paired times selected', 'Maximum geometric reconstruction errors']
    report.extend(f'{k} {v:.12g}' for k, v in sorted(err.items()))
    report.append('Recording SHA-256')
    report.extend(digest(source/f)+'  '+f for f in BASE+(EVENTS if phase == 'VI' else ()))
    (dest/'audit.txt').write_text('\n'.join(report)+'\n', encoding='utf-8')
    print(*report[:2], sep='\n', flush=True)


def run():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('recordings', type=Path)
    p.add_argument('output', type=Path)
    p.add_argument('--phase', choices=('V','VI'), default='VI')
    p.add_argument('--preview', action='store_true', help='Render the removal pair and contact sheet at reduced size')
    args = p.parse_args()
    dest = args.output
    dest.mkdir(parents=True, exist_ok=False)
    export(args.recordings, dest, args.phase)
    with tempfile.TemporaryDirectory() as temp:
        subprocess.run(['javac','--release','21','-Xlint:all','-Werror','-encoding','UTF-8',
                        '-d',temp,*(str(f) for f in sorted(HERE.glob('*.java')))], check=True)
        subprocess.run(['java','-Djava.awt.headless=true','-Xmx540m','-cp',temp,'Plates',str(dest),
                        args.phase,'preview' if args.preview else 'native'], check=True)
    paths = sorted(f for f in dest.rglob('*') if f.is_file())
    with (dest/'SHA256SUMS').open('x',encoding='utf-8',newline='\n') as f:
        for path in paths:
            f.write(digest(path)+'  '+path.relative_to(dest).as_posix()+'\n')


if __name__ == '__main__':
    run()
