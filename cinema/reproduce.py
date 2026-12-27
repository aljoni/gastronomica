#!/usr/bin/env python3
"""Recreate the first film from current Java sources. No app, renderer or third-party Python modules."""
import argparse
import base64
import csv
import hashlib
import json
import math
import os
from pathlib import Path
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
SOURCE = HERE.parent

def reading(s, clock):
    if s['seconds']!=clock: raise ValueError('Invalid Lab clock')
    bend=s.get('strip',{})
    oven=s.get('oven',{})
    pool=s.get('vessel',bend.get('pool',{}))
    bath=s.get('medium',{})
    if 'pool' in bend and pool!=bend['pool']: raise ValueError('Plate mismatch')
    regions=s['regions']
    if bend:
        stations=bend['stations']
        if len(stations)!=11 or regions!=stations[5]['regions']: raise ValueError('Station mismatch')
        regions=[region for st in stations for region in st['regions']]
    grams=0
    for r in regions:
        if len(r['cells'])!=40 or r['depthMm']<=0: raise ValueError('Mesh mismatch')
        for c in r['cells']:
            if not (c['massG']>0 and 0<=c['moisture']<=1 and 0<=c['denatured']<=1 and
                    0<=c.get('setFraction',0)<=1 and all(map(math.isfinite,c.values()))):
                raise ValueError('Nonphysical cell')
            grams+=c['massG']
    if abs(grams-s['massG'])>1e-8: raise ValueError('Duplicate or missing cells')
    # Whole-trial ledger in g and J on the worker enthalpy convention.
    # Contact heat and collected lipid are internal. See Core's PanBalance.of.
    gram=(s['initialG']-s['massG']-s['evaporatedG']+s['condensedG']-s['dripG']-oven.get('ventedG',0))
    joule=(s['initialJ']+s['heatJ']+s['conversionJ']-s['storedJ']-s['vaporJ']-s['dripJ']-s['gasJ'])
    if pool:
        gram+=pool['dripG']-pool['evaporatedG']-pool['waterG']-pool['lipidG']
        joule+=(pool['capacityJPerK']*(22-pool['panC'])+pool['suppliedJ']-pool['lossJ']+
                pool['airJ']-pool['directJ']-pool['toFoodJ']-pool['enthalpyJ']-
                pool['vaporJ']+pool['dripJ'])
    if bath:
        gram+=1000*(bath['initialKg']-bath['massKg']-bath['evaporatedKg'])
        joule+=bath['initialJ']-bath['enthalpyJ']-bath['vaporJ']+bath['airJ']-bath['toFoodJ']
    if not (abs(gram)<1e-7 and abs(joule)<1e-4): raise ValueError(('Whole-trial balance error', clock,gram,joule))
    r=s['regions'][1 if s['sample']=='egg' else 0] if regions else {}
    c=r.get('cells',[{},{}])
    # Preserve the original recorder's order of binary64 additions. Python
    # 3.12+ sum() can round this derived column differently from the film CSV.
    volume = baseline = 0.0
    for region in regions:
        volume += region['faceMm2'] * region['depthMm']
        baseline += region['initialFaceMm2'] * region['initialDepthMm']
    return dict(tick_s=clock,sample=s['sample'],food_s=s.get('foodSeconds',clock) if regions else None,
                exposure='empty' if not regions else 'ambient' if not s['onPan'] else 'oven' if oven else 'pan',
                turned=int(s['turned']),pan_or_oven_C=pool.get('panC',s['panC']),food_g=s['massG'],
                food_evaporated_g=s['evaporatedG'],food_liquid_drip_g=s['dripG'],
                region=r.get('name'),depth_mm=r.get('depthMm'),body_volume_ratio=volume/baseline if regions else None,
                cell_A_C=c[0].get('temperatureC'),mid_C=r.get('midC'),cell_B_C=c[-1].get('temperatureC'),
                cell_A_water=c[0].get('moisture'),cell_B_water=c[-1].get('moisture'),
                cell_A_browning=c[0].get('browning'),cell_B_browning=c[-1].get('browning'),
                cell_20_denatured=c[len(c)//2].get('denatured'),cell_20_set=c[len(c)//2].get('setFraction'),
                length_mm=bend.get('lengthMm'),lift_mm=bend.get('maxLiftMm'),support=bend.get('contact'),
                released_lipid_g=bend.get('lipidG'),butter_film_molten_g=bath.get('filmLiquidFatKg')*1000 if bath else None,
                residual_g=gram,residual_J=joule)


def compile_worker(folder):
    core = SOURCE / 'engine/core/src/main'
    sources = sorted((core / 'java/org/gastronomica').rglob('*.java'))
    sources += sorted((SOURCE / 'labs/macos/Engine').rglob('*.java'))
    subprocess.run(['javac', '-encoding', 'UTF-8', '--release', '21', '-d', folder, *sources],
                   check=True)
    return os.pathsep.join([str(folder), str(core / 'resources')])


def trial(worker, out, name, spec, csvfile, hashes, keep):
    def call(command):
        worker.stdin.write((command + '\n').encode())
        worker.stdin.flush()
        line = worker.stdout.readline()
        if not line.endswith(b'\n') or line.startswith(b'{"error"'):
            raise RuntimeError((name, command[:64], line[:128]))
        # LabEngine.println uses the platform line terminator. The recording uses LF.
        return line.rstrip(b'\r\n') + b'\n'

    def save(key, payload):
        hashes[key] = hashlib.sha256(payload).hexdigest()
        if keep or key.startswith('replays/'):
            (out / key).write_bytes(payload)

    def observe(t, event):
        nonlocal mass, heat, writer
        data = reading(json.loads(last), t)
        row = dict(trial=name, event=event, **data)
        if not writer:
            writer = csv.DictWriter(csvfile, list(row), lineterminator='\n')
            if not csvfile.tell():
                writer.writeheader()
        writer.writerow(row)
        mass = max(mass, abs(data['residual_g']))
        heat = max(heat, abs(data['residual_J']))

    mass = heat = 0
    writer = None
    end = spec['end']
    events = {a['tick']: a['command'] for a in spec['events']}
    if len(events) != len(spec['events']) or 0 not in events or not all(0 <= t <= end for t in events):
        raise ValueError('Malformed event clock')
    steps = []
    stream = hashlib.sha256()
    last = None
    frames = out / (name + '.jsonl')
    with (frames.open('wb') if keep else open(os.devnull, 'wb')) as f:
        for t in range(end + 1):
            if t in events:
                if t > 0:
                    observe(t, 'before')
                    save(f'{name}-before-{t}.json', last)
                steps.append(dict(tick=t, command=events[t]))
                last = call(events[t])
            observe(t, 'after' if t in events and t > 0 else '')
            stream.update(last)
            if keep:
                f.write(last)
            if t < end:
                steps.append(dict(tick=t, command='step 1'))
                last = call('step 1')
    hashes[frames.name] = stream.hexdigest()
    cp = json.loads(call('save'))['checkpoint']
    # This file reproduces the historical experiment identity and expected bytes.
    doc = dict(format='gastronomica-lab/4', solver='gastronomica/0.7.0', tickSeconds=1,
               startTick=0, actions=steps, endTick=end, checkpoint=cp)
    save('replays/' + name + '.json', (json.dumps(doc, indent=2) + '\n').encode())

    # Repeat the identical experiment, advancing by up to 17 ticks per request.
    tick = 0
    for boundary in sorted(set(events) | {end}):
        while tick < boundary:
            dt = min(17, boundary - tick)
            replay = call(f'step {dt}')
            tick += dt
        if tick in events:
            replay = call(events[tick])
    if replay != last or json.loads(call('save'))['checkpoint'] != cp:
        raise ValueError(f'{name} grouped replay differs')
    if call('load ' + cp) != last:
        raise ValueError(f'{name} checkpoint restore differs')
    digest = hashlib.sha256(base64.b64decode(cp)).hexdigest()
    print(f'{name}: {end + 1} snapshots, {len(events)-1} pre-action samples. '
          f'Peak residuals {mass:.5g} g, {heat:.5g} J. Replay and restore passed. '
          f'Checkpoint SHA-256 {digest}', flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path, help='New directory for observations and replay files')
    parser.add_argument('--frames', action='store_true', help='Also keep full 1 Hz render caches (~0.9 GB)')
    args = parser.parse_args()
    out = args.output.resolve()
    out.mkdir(parents=True, exist_ok=False)
    (out / 'replays').mkdir()
    hashes = {}
    experiments = json.loads((HERE / 'experiments.json').read_bytes())
    with tempfile.TemporaryDirectory() as tmp:
        classpath = compile_worker(Path(tmp))
        cmd = ['java', '-Xms16m', '-Xmx256m', '-cp', classpath, 'LabEngine']
        with (out / 'observations.csv').open('w', newline='', encoding='utf-8') as csvfile:
            for name, spec in experiments.items():
                with subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE) as worker:
                    trial(worker, out, name, spec, csvfile, hashes, args.frames)
                    worker.stdin.write(b'quit\n')
                    worker.stdin.flush()
                    if worker.wait(timeout=30):
                        raise RuntimeError('Unexpected worker exit')
    hashes['observations.csv'] = hashlib.sha256((out / 'observations.csv').read_bytes()).hexdigest()
    lines = (HERE / 'expected.sha256').read_text(encoding='ascii').splitlines()
    reference = {file: digest for digest, file in (line.split(maxsplit=1) for line in lines)}
    text = ''.join(f'{hashes[key]}  {key}\n' for key in sorted(hashes))
    (out / 'stream-digests.txt').write_bytes(text.encode())
    (out / 'SHA256SUMS').write_bytes(''.join(line+'\n' for line in lines
        if (out / line.split(maxsplit=1)[1]).is_file()).encode())
    if hashes != reference:
        changed = sorted(k for k in hashes.keys() | reference.keys() if hashes.get(k) != reference.get(k))
        raise SystemExit('Numerical output differs from the cinematic reference: '+', '.join(changed))
    print(f'PASS. {len(reference)} historical output digests matched.')


if __name__ == '__main__':
    main()
