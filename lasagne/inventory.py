"""Audit each entry, cut and transfer, then close the oven and vessel inventories.

Run with one or more completed study directories. Bulk files named *.gmst are
GAST v1 mixtures. The separate GMST spatial protocol is not used for these loads.
"""
import csv
import math
import struct
import sys
import zlib
from pathlib import Path

from audit import assembly, check, require, verify_manifest, config, rows


# Ingredient-specific capacities in J/(kg K), independently weighted using the
# input composition table, Component heat capacities and the celery definition.
# Each timed event contains a mass in kg and sensible enthalpy in J above 0 °C.
def additions(p):
    flour = p['flourG'] / 1000
    egg = p['eggG'] / 1000
    doses = int(p['doses'])
    require(1 <= doses <= 5 and doses == p['doses'], 'Invalid milk dose count')
    white = {0: (.050, .050 * 2398.19 * 6), 90: (flour, flour * 1985.69 * 20)}
    for j in range(doses):
        milk = .5 / doses
        white[210 + (150*j)//doses] = (milk, milk * 3888.27 * 10)
    return {
        'white': white,
        'ragu': {0: (.020, .020 * 2010 * 22),
                 90: (.150, .050 * (3919.58 + 3862.27 + 4066.577) * 20),
                 390: (.300, .300 * 3536.04 * 6),
                 690: (.550, (.400 * 4025.99 + .150 * 4180) * 20)},
        'pasta': {0: (.300, .300 * 1985.69 * 22), 15: (egg, egg * 3633.13 * 12)}
    }


# Fixed no-extension layout from Checkpoint.save. Validate the tag before
# reading the 15 component pools and the elapsed time and temperature fields.
GAST = struct.Struct('>4sI4dI15d33dI')
CAPACITIES = (4180, 2030, 2010, 1590, 1590, 1240, 1590, 1880, 865, 1130, 1590,
              2440, 845, 1590, 1590)


def checkpoint(path, name, kg, seconds, enthalpy):
    data = (path / (name + '.gmst')).read_bytes()
    require(len(data) == GAST.size, name + ' checkpoint length')
    state = GAST.unpack(data)
    require(state[:7] == (b'GAST', 1, 1., 0., 1., .06, 0), name + ' expected GAST v1 mixture')
    require(zlib.crc32(data[:-4]) == state[-1], name + ' checkpoint CRC')
    pools = state[7:22]
    require(all(x >= 0 for x in pools) and state[25] == 0, name + ' invalid or frozen material')
    check(math.fsum(pools), kg, 1e-12, name + ' checkpoint mass')
    check(state[22], seconds, 1e-10, name + ' checkpoint clock')
    capacity = math.fsum(m * cp for m, cp in zip(pools, CAPACITIES))
    check(capacity * state[23], enthalpy, 1e-7, name + ' checkpoint energy')


def preparation(path, material, cap, events, end):
    added = supplied = 0.
    count = 0
    with (path / (material + '.csv')).open(encoding='utf-8', newline='') as f:
        for i, row in enumerate(csv.DictReader(f)):
            v = {k: float(x) for k, x in row.items() if k not in ('action', 'stage')}
            require(i == v['t'] and all(map(math.isfinite, v.values())), 'Bad batch time or field')
            count += 1
            dm, dh = events.get(i, (0., 0.))
            added += dm
            supplied += dh
            check(v['inputKg'], added, 1e-12, f'{material} addition mass at {i} s')
            check(v['inputJ'], supplied, 1e-7, f'{material} addition energy at {i} s')
            # Here positive roomJ denotes a loss. Remove the wall's change in storage.
            net = v['inputJ'] + v['heatJ'] - v['roomJ'] - v['vaporJ']
            if cap:
                net -= cap * (v['panC'] - 22)
            check(net, v['cpJPerK'] * v['tempC'], 1e-5, material + ' energy')
            check(v['inputKg'] - v['evapG']/1000, v['kg'], 1e-11, material + ' mass')
    require(count == end + 1, material + ' incomplete preparation')
    return v, net


def sauce_portions(path, material, v, src, net, wait):
    checkpoint(path, material, v['kg'], v['t'], net)
    fractions = [.1] + [.18]*5 if material == 'ragu' else [.2]*5
    require(len(src) == len(fractions), material + ' portion count')
    check(sum(x['kg'] for x in src), v['kg'], 1e-12, material + ' split')
    # Closed hold at 22 °C. Check every portion against the analytical cooling
    # law, including a no-hold run. Negative waitJ means heat left the filling.
    cold = 22 + (v['tempC'] - 22) * math.exp(-1.5 * wait / v['cpJPerK'])
    for r, fraction in zip(src, fractions):
        check(r['kg'], fraction * v['kg'], 1e-12, material + ' portion mass')
        check(r['tempC'], cold, 1e-5, material + ' preassembly cooling')
        check(r['enthalpyJ'], fraction * v['cpJPerK'] * r['tempC'], 1e-7, material + ' portion energy')
    return sum(x['enthalpyJ'] for x in src) - net if wait else 0


def cuts(path, p, v, src, net):
    with (path / 'cuts.csv').open(encoding='utf-8', newline='') as f:
        pieces = list(csv.DictReader(f))
    require([x['piece'] for x in pieces] == ['sheet'+str(i) for i in range(5)] + ['trim'], 'Cut list')
    require(len(src) == 5, 'Sheet count')
    check(sum(float(x['kg']) for x in pieces), v['kg'], 1e-12, 'cuts')
    check(sum(float(x['enthalpyJ']) for x in pieces), net, 1e-7, 'cut heat')
    full = v['lengthMm']/1000
    require(full > 1.5, 'No trim')
    for i, piece in enumerate(pieces):
        name = piece['piece']
        length = .30 if i < 5 else full - 1.50
        kg = float(piece['kg'])
        h = float(piece['enthalpyJ'])
        check(float(piece['lengthM']), length, 1e-12, name + ' cut length')
        check(float(piece['widthM']), .20, 1e-12, name + ' cut width')
        check(float(piece['thicknessM']), p['gapMm']/1000, 1e-12, name + ' cut gap')
        for key in ('strain', 'stress'):
            check(float(piece[key]), v[key], 1e-12, name + ' cut ' + key)
        check(kg, v['kg'] * length / full, 1e-12, name + ' cut mass')
        check(h, net * length / full, 1e-7, name + ' cut energy')
        checkpoint(path, name, kg, v['t'], h)
        if i < 5:
            r = src[i]
            require(r['source'] == name, name + ' transfer identity')
            check(r['kg'], kg, 1e-12, name + ' transfer mass')
            check(r['enthalpyJ'], h, 1e-7, name + ' transfer energy')
            check(r['mm'], float(piece['thicknessM'])*1000, 1e-9, name + ' transfer thickness')
    return float(pieces[-1]['kg']), float(pieces[-1]['enthalpyJ'])


def study(path):
    require(verify_manifest(path) == 19, 'Incomplete manifest')
    p = config(path)
    events = additions(p)
    plans, _ = assembly(path, p)
    mass = .080
    energy = mass*8*(.314*4180 + .324*2030 + .297*2010 + .016*865 + .049*1590)
    checkpoint(path, 'cheese', mass, 0, energy)
    for r in plans:
        if r['kind'] == 'cheese':
            check(r['kg'], mass/5, 1e-12, 'cheese portion mass')
            check(r['enthalpyJ'], energy/5, 1e-7, 'cheese portion energy')
            check(r['tempC'], 8, 1e-10, 'cheese temperature')
            check(r['sourceSeconds'], 0, 1e-10, 'cheese clock')
    inlet = mass
    waitJ = 0
    for material, cap, end in [('ragu', 700, 6390), ('white', 400, 900), ('pasta', 0, 2461)]:
        v, net = preparation(path, material, cap, events[material], end)
        inlet += v['inputKg']
        mass += v['inputKg'] - v['evapG']/1000
        energy += net
        src = [r for r in plans if r['kind'] == material]
        if cap:
            waitJ += sauce_portions(path, material, v, src, net, p['wait'])
        else:
            trim_kg, trim_j = cuts(path, p, v, src, net)
        for r in src:
            check(r['sourceSeconds'], v['t'] + (p['wait'] if cap else 0), 1e-10, 'retained clock')
            if not p['wait'] or not cap:
                for name in ('tempC', 'gluten', 'hydration', 'gel', 'denatured'):
                    check(v[name], r[name], 1e-10, material + ' ' + name)
            for name in ('water', 'fat'):
                check(r[name+'Kg']/r['kg'], v[name], 1e-10, material + ' ' + name)
    energy += waitJ - trim_j
    mass -= trim_kg
    for prefix in ('', 'cool-'):
        dm = de = 0
        count = 0
        for r in rows(path / (prefix + 'balance.csv')):
            require(r['t'] == count*10, 'Missing balance observation')
            count += 1
            # Positive inputs into food + dish. Qlow cancels across their interface.
            out = energy + 237*22 + r['dishInputJ'] + r['highHeatJ'] + r['conversionJ'] - r['vaporJ']
            de = max(de, abs(out - r['storedJ'] - r['dishJ']))
            dm = max(dm, abs(mass - r['netEvapKg'] - r['kg']))
        require(count == 1 + (p['bake'] + p['rest'])/10, 'Incomplete balance')
        check(dm, 0, 1e-10, 'overall mass')
        check(de, 0, 1e-5, 'overall enthalpy')
        yield path.name, 160 if prefix else p['oven'], inlet, waitJ, mass, energy, r['kg'], dm, de


if __name__ == '__main__':
    writer = csv.writer(sys.stdout, lineterminator='\n')
    writer.writerow('run ovenC inputKg preassemblyJ assembledKg assembledJ finalKg maxErrorKg maxErrorJ'.split())
    for folder in sys.argv[1:]:
        writer.writerows(study(Path(folder)))
