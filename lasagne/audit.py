#!/usr/bin/env python3
"""Independently check LayersStudy CSV recordings with the Python standard library.

Usage: python3 lasagne/audit.py BASELINE [OTHER_TRIAL ...] > report.json
Numerical comparisons are descriptive. These checks cannot establish physical validity.
"""

import argparse
import csv
import hashlib
import itertools
import json
import math
import sys
from pathlib import Path

AREA = .30 * .20
DISH_CP = .001 * AREA * 7900 * 500
KINDS = ['ragu'] + ['pasta', 'ragu', 'white', 'cheese'] * 5
DIVISIONS = [2] + [2, 4, 4, 2] * 5
FRACTIONS = 'water fat gel hydration denatured brown melt gluten activity'.split()
KG = 1e-10
J = 1e-5


def require(condition, issue):
    if not condition:
        raise ValueError(issue)


def check(x, y, tol, name):
    if not abs(x-y) <= tol:
        raise ValueError(f'{name} expected {y}, found {x} (absolute tolerance {tol})')


def rows(path):
    with path.open(encoding='utf-8', newline='') as data:
        table = csv.DictReader(data)
        require(table.fieldnames and len(set(table.fieldnames)) == len(table.fieldnames), f'{path.name} invalid header')
        for i, row in enumerate(table, 2):
            require(None not in row and all(row.values()), f'{path.name} malformed row {i}')
            for k, value in row.items():
                if k not in ('kind', 'source', 'sourceSHA256'):
                    row[k] = float(value)
                    require(math.isfinite(row[k]), f'{path.name} nonfinite {k} on row {i}')
            yield row


def verify_manifest(folder):
    # Only check known public study names. No filenames from input are resolved as paths.
    file = folder/'SHA256SUMS'
    if not file.exists():
        return 0
    names = ('config.txt white.csv ragu.csv pasta.csv cuts.csv ragu.gmst white.gmst cheese.gmst '
             'sheet0.gmst sheet1.gmst sheet2.gmst sheet3.gmst sheet4.gmst trim.gmst '
             'transfer.csv cells.csv balance.csv').split()
    if (folder/'cool.csv').exists():
        names += ['cool.csv', 'cool-balance.csv']
    expected = []
    for name in sorted(names):
        data = folder/name
        require(data.is_file() and not data.is_symlink(), f'Invalid file {name}')
        digest = hashlib.sha256()
        with data.open('rb') as stream:
            for chunk in iter(lambda: stream.read(1 << 20), b''):
                digest.update(chunk)
        expected.append(f'{digest.hexdigest()}  {name}\n')
    require(file.read_bytes() == ''.join(expected).encode('ascii'), 'SHA256SUMS mismatch')
    return len(names)


def config(folder):
    result = {}
    for line in (folder/'config.txt').read_text(encoding='utf-8').splitlines():
        k, v = line.split('=')
        require(k not in result and math.isfinite(float(v)), f'Invalid setting {k}')
        result[k] = float(v)
    for k in ('bake', 'rest'):
        require(result[k] >= 0 and result[k] % 10 == 0, f'Expected 10 second intervals for {k}')
    require(1 <= result['grid'] <= 4 and result['grid'].is_integer(), 'Invalid grid multiplier')
    require(0 <= result['collapse'] <= 1 and result['dt'] > 0, 'Invalid movement or integration setting')
    return result


def assembly(folder, p):
    plan = list(rows(folder/'transfer.csv'))
    require(len(plan) == len(KINDS), 'Incomplete transfer')
    hashes = {}
    for i, r in enumerate(plan):
        kind = KINDS[i]
        source = 'sheet' + str((i-1)//4) if kind == 'pasta' else kind
        require((r['layer'], r['kind'], r['source']) == (i, kind, source), f'Unexpected layer {i}')
        require(r['cells'] == DIVISIONS[i] * p['grid'], f'Unexpected subdivision in layer {i}')
        require(r['mm'] > 0 and r['kg'] > 0 and r['sourceSeconds'] >= 0, f'Invalid transfer in layer {i}')
        require(hashes.setdefault(source, r['sourceSHA256']) == r['sourceSHA256'], f'Conflicting {source} hashes')
    present = 0
    for source, digest in hashes.items():
        file = folder/(source+'.gmst')
        if file.exists():
            require(hashlib.sha256(file.read_bytes()).hexdigest() == digest, f'{source} hash mismatch')
            present += 1
    require(present in (0, len(hashes)), 'Incomplete input checkpoint set')
    return plan, present


def probe(block):
    mass = math.fsum(c['kg'] for c in block)
    water = math.fsum(c['waterKg'] for c in block)
    heat = math.fsum(c['enthalpyJ'] for c in block)
    capacity = math.fsum(c['cpJPerK'] for c in block)
    starch = math.fsum(c['starchKg'] for c in block)
    return dict(kg=mass, water=water/mass, tempC=heat/capacity,
                gel=math.fsum(c['starchKg'] * c['gel'] for c in block)/starch if starch else 0,
                thicknessMm=block[-1]['hiMm']-block[0]['loMm'])


def pressure(c):
    # Evaluate the public IAPWS saturation expression independently of Core.
    t = c['tempC'] + 273.15
    z = 1 - t / 647.096
    y = (-7.85951783*z + 1.84408259*z**1.5 - 11.7866497*z**3
         + 22.6807411*z**3.5 - 15.9618719*z**4 + 1.80122502*z**7.5)
    return c['activity'] * 22.064e6 * math.exp(647.096*y/t)


def check_cell(c, transfer, b, first, prev, p):
    layer = int(transfer['layer'])
    require(c['layer'] == layer and c['kind'] == KINDS[layer], 'Material identity changed')
    require(0 <= c['tempC'] <= c['peakC'] <= 280, 'Temperature or peak outside domain')
    require(c['hiMm'] > c['loMm'] and c['kg'] > 0, 'Vanishing material')
    require(all(0 <= c[k] <= 1 for k in FRACTIONS), 'Unbounded process fraction')
    require(pressure(c) <= 101325+1e-5, 'Supersaturated cell without pressure relief')
    check(c['dishC'], b['dishC'], 1e-9, 'Dish temperature')
    check(c['evapG']*.001, b['netEvapKg'], 1e-12, 'Net evaporated water')
    w, f = c['kg']*c['water'], c['kg']*c['fat']
    c['waterKg'], c['fatKg'] = w, f
    pr, s = c['proteinKg'], c['starchKg']
    other = c['kg'] - w - f - pr - s
    require(pr >= 0 and s >= 0 and other >= -1e-13, 'Invalid composition')
    cp = w*4180 + f*2010 + s*1590 + pr*2030
    require(cp+other*845-1e-9 <= c['cpJPerK'] <= cp+other*2440+1e-9, 'Invalid heat capacity')
    c['enthalpyJ'] = c['cpJPerK'] * c['tempC']
    c['mm'] = c['hiMm']-c['loMm']
    c['dryKg'] = c['kg']-w
    if not first:
        for key in ('tempC', 'gel', 'denatured', 'hydration', 'gluten'):
            check(c[key], transfer[key], 1e-10, f'Transfer {key}')
        for key in ('kg', 'fatKg', 'waterKg', 'starchKg', 'proteinKg', 'mm', 'enthalpyJ'):
            check(c[key]*transfer['cells'], transfer[key], 1e-7 if key == 'enthalpyJ' else 1e-12, f'Portion {key}')
        check(c['tempC'], c['peakC'], 1e-10, 'Initial peak')
    else:
        # No dry matter transport, fermentation or starch hydrolysis in this protocol.
        for key in ('dryKg', 'fatKg', 'starchKg', 'proteinKg'):
            check(c[key], first[key], 1e-12, f'Local history {key}')
        for key in ('gel', 'denatured', 'peakC'):
            require(c[key] >= prev[key]-1e-12, f'Non-monotone {key}')
        expected = first['mm'] + p['collapse']*(w-first['waterKg'])/AREA
        check(c['mm'], expected, 1e-9, 'Pinned volume law (mm)')
    # Unclamped occupancy, same reference densities as MoistureLaw.
    return (w/997 + f/925 + pr/1330 + (s+other)/1550)/(c['mm']*.001*AREA)


def ledger(block, b, start):
    mass = math.fsum(c['kg'] for c in block)
    heat = math.fsum(c['enthalpyJ'] for c in block)
    water = math.fsum(c['waterKg'] for c in block)
    capacity = math.fsum(c['cpJPerK'] for c in block)
    check(b['initialKg'], start['kg'], KG, 'Initial mass')
    check(b['initialJ'], start['storedJ'], J, 'Initial enthalpy')
    check(b['storedJ'], heat, J, 'Food enthalpy')
    check(b['kg'], mass, KG, 'Food mass')
    check(b['waterKg'], water, KG, 'Food water')
    check(b['meanC'], heat/capacity, 1e-9, 'Capacity-weighted mean')
    check(b['dishJ'], DISH_CP*b['dishC'], J, 'Dish enthalpy')
    require(0 <= b['dishC'] <= 280, 'Dish temperature outside domain')
    if b['t'] == 0:
        check(b['dishC'], 22, 1e-9, 'Initial dish temperature')
        for k in ('lowHeatJ', 'highHeatJ', 'conversionJ', 'vaporJ', 'netEvapKg', 'dishInputJ'):
            check(b[k], 0, 1e-12, 'Initial '+k)
    loss = b['netEvapKg']
    food = start['storedJ']+b['lowHeatJ']+b['highHeatJ']+b['conversionJ']-b['vaporJ']-heat
    dish = DISH_CP*(22-b['dishC'])+b['dishInputJ']-b['lowHeatJ']
    errors = dict(massKg=start['kg']-loss-mass, waterKg=start['waterKg']-loss-water,
                  dishJ=dish, foodJ=food, combinedJ=food+dish)
    check(b['residualKg'], errors['massKg'], 1e-12, 'Reported mass residual')
    check(b['residualJ'], errors['combinedJ'], 1e-7, 'Reported energy residual')
    for k, v in errors.items():
        check(v, 0, KG if k.endswith('Kg') else J, k)
    return errors


def audit(folder, p, plan, cooler):
    cells = rows(folder/('cool.csv' if cooler else 'cells.csv'))
    balances = rows(folder/('cool-balance.csv' if cooler else 'balance.csv'))
    groups = itertools.groupby(cells, key=lambda c: c['t'])
    expected = [layer for layer in plan for _ in range(int(layer['cells']))]
    stop = int(p['bake']+p['rest'])
    all_probes, samples, norms, peaks = {}, {}, {}, {}
    initial, previous, prior, slopes = None, None, None, None
    reversal = dict(tempC=0, water=0)
    outside = 0
    for t in range(0, stop+1, 10):
        b = next(balances, None)
        sec, group = next(groups, (None, []))
        require(b and sec == b['t'] == t, f'Time grid incomplete at {t}s')
        block = list(group)
        require(len(block) == len(expected), f'Incomplete grid at {t}s')
        changes = []
        for i, (c, transfer) in enumerate(zip(block, expected)):
            require(c['cell'] == i, f'Unexpected cell order at {t}s')
            check(c['loMm'], block[i-1]['hiMm'] if i else 0, 1e-10, f'Non-contiguous faces at {t}s')
            try:
                phi = check_cell(c, transfer, b, initial and initial[i], previous and previous[i], p)
            except ValueError as exc:
                raise ValueError(f'{t}s cell {i} {exc}') from exc
            peaks[c['kind']] = max(peaks.get(c['kind'], 0), phi)
            if t:
                changes.append({k:c[k]-previous[i][k] for k in reversal})
                if t >= 30 and not (t-30 < p['bake'] < t):
                    for k in reversal:
                        a, d, e = older[i][k], slopes[i][k], changes[i][k]
                        if a*d < 0 and d*e < 0:
                            reversal[k] = max(reversal[k], min(abs(a), abs(d), abs(e)))
        if t == 0:
            initial, start = block, b
        else:
            # Only net flux is exported. Mixed inward and outward fluxes can
            # have a ratio outside the pure, unidirectional vapour envelope.
            dq = b['vaporJ']-prior['vaporJ']
            dm = b['netEvapKg']-prior['netEvapKg']
            lo, hi = sorted((dm*2500900, dm*2986700))
            outside += int(not lo-J <= dq <= hi+J)
        for k, value in ledger(block, b, start).items():
            norms[k] = max(norms.get(k, 0), abs(value))
        all_probes[t] = [probe(list(g)) for _, g in itertools.groupby(block, key=lambda c:c['layer'])]
        if t in (0, p['bake'], stop):
            samples[t] = dict(**probe(block), dishC=b['dishC'], netEvapKg=b['netEvapKg'],
                              topC=block[-1]['tempC'], bottomC=block[0]['tempC'],
                              middleSheet=all_probes[t][9])
        previous, prior, older, slopes = block, b, slopes, changes
    require(next(groups, None) is None and next(balances, None) is None, 'Unexpected trailing observations')
    report = dict(cells=len(expected), layers=len(plan), samples=len(all_probes), milestones=samples,
                  maxAbsResidual=norms, maxCondensedVolumeRatio=peaks,
                  maxAlternatingThreeSteps=reversal, netVaporIntervalsOutsideSingleDirectionBounds=outside)
    return report, all_probes


def compare(base, trial):
    common = sorted(base.keys() & trial.keys())
    result = {}
    for k in ('tempC', 'water', 'thicknessMm', 'gel'):
        pairs = [(c[k]-b[k], t, i) for t in common for i, (b,c) in enumerate(zip(base[t], trial[t]))]
        d, t, i = max(pairs, key=lambda r: abs(r[0]))
        result[k] = dict(largestSignedDifference=d, second=t, layer=i,
                         rms=math.sqrt(math.fsum(x*x for x,_,_ in pairs)/len(pairs)))
    return dict(commonTimes=len(common), layerDifferences=result)


def run(folders):
    results, reference = [], {}
    for folder in folders:
        p = config(folder)
        plan, verified = assembly(folder, p)
        result = dict(directory=folder.name, settings=p, verifiedCheckpoints=verified,
                      verifiedManifestEntries=verify_manifest(folder))
        both = (folder/'cool.csv').exists() or (folder/'cool-balance.csv').exists()
        for name in (('primary','cool') if both else ('primary',)):
            report, probes = audit(folder, p, plan, name == 'cool')
            result[name] = report
            if name == 'primary':
                primary = probes
            else:
                require(primary[0] == probes[0], 'Comparison did not start at identical layer means')
                report['minusPrimary'] = compare(primary, probes)
            if results and name in reference:
                report['minusBaseline'] = compare(reference[name], probes)
            elif not results:
                reference[name] = probes
        results.append(result)
    return results


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('trials', type=Path, nargs='+')
    args = parser.parse_args()
    try:
        print(json.dumps(run(args.trials), allow_nan=False, indent=2, sort_keys=True))
    except (KeyError, OSError, ValueError, csv.Error) as error:
        sys.exit(f'Audit failed: {error}')
