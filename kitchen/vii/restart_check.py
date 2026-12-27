"""Independent audit of the sealed AGK1 fixtures and optional fresh CLI continuations."""
import argparse
import csv
import math
from pathlib import Path
import struct
import subprocess
import tempfile
import zlib


def check(ok, reason):
    if not ok:
        raise ValueError(reason)


def close(x, y, tol, label):
    check(abs(x-y) <= tol, (label, x, y))


def frame(data, tag):
    check(data[:4] == tag and zlib.crc32(data[:-4]) == int.from_bytes(data[-4:], 'big'), tag)
    return data[4:-4]


def nested(data, tag):
    # The test kitchen has one live structural vessel. Its packet stores the original
    # hot preparation, followed by the complete active mechanical checkpoint.
    i = data.rfind(tag)
    check(i >= 4, tag)
    n = int.from_bytes(data[i-4:i], 'big')
    check(8 <= n <= len(data)-i, 'packet length')
    result = data[i:i+n]
    frame(result, tag)
    return result


def inspect(raw, row, strength):
    inner = frame(nested(raw, b'AGK1'), b'AGK1')
    source = nested(inner, b'GRA2')
    motion = nested(inner, b'AXL1')
    check(len(inner) == len(source)+len(motion)+8, 'nested size')
    data = frame(motion, b'AXL1')
    i = 0

    def read(fmt):
        nonlocal i
        codec = struct.Struct('>'+fmt)
        values = codec.unpack_from(data, i)
        i += codec.size
        check(all(math.isfinite(x) for x in values), fmt)
        return values

    def array(fmt):
        n, = read('i')
        check(0 <= n <= 32768, 'array size')
        return [read(fmt) for _ in range(n)]

    check(read('6d') == (1/131072, 50000, strength, 1, 500, 0), 'wrong arm')
    pieces = array('i7d')
    pockets = array('iii6d')
    bonds = array('ii?4d?')
    ports = array('iid')
    (seconds, work, loss, fracture, impact, implicit, air_in, vap_in, bath, enthalpy, ambient,
     quad, impulse, residual, split, mismatch, traffic, sweeps, stress) = read('17did')
    check(i == len(data) and seconds == row['kitchen_s'], 'mechanical clock or size')
    check(air_in == vap_in == enthalpy == 0 and residual <= 1e-6, 'sealed fixture')
    check(len(pieces) > 4 and pockets, 'test missing separated pieces')
    kinetic = gravity = momentum = mass = elastic = air = vapour = gas_j = 0.0
    broken_count = 0
    for ring, lo, hi, kg, setting, dx, velocity, base in pieces:
        check(hi > lo and kg > 0 and lo+dx >= -1e-11 and base >= 0, 'geometry or support')
        kinetic += kg*velocity**2/2
        gravity += kg*9.80665*dx
        momentum += kg*velocity
        mass += kg
    for a, b, shear, radius, area, stiffness, strength_pa, broken in bonds:
        check(shear and 0 <= a < b < len(pieces), 'spurious external bond')
        if broken:
            broken_count += 1
        else:
            elastic += stiffness*(pieces[b][5]-pieces[a][5])**2/2
    for a, b, cell, area, dead, temp, dry, steam, normal in pockets:
        gap = (pieces[b][1]+pieces[b][5])-(pieces[a][2]+pieces[a][5])
        check(gap >= -1e-11 and normal >= 0 and dead > 0, 'pocket domain')
        air += dry
        vapour += steam
        gas_j += dry*(1006*temp-287.05*(temp+273.15))
        gas_j += steam*(2674400+1735*(temp-100)-461.5*(temp+273.15))
    close(mass, row['condensed_kg'], 1e-13, 'piece mass')
    close(air+vapour, row['mobile_gas_kg'], 1e-13, 'gas mass')
    close(momentum, impulse, 1e-9, 'external impulse')
    close(kinetic, row['kinetic_J'], 1e-11, 'kinetic')
    close(loss, fracture+impact+implicit, 1e-11, 'losses')
    close(kinetic+gravity+elastic, row['mechanical_J'], 1e-10, 'stored mechanics')
    check(broken_count == row['broken'] and work == row['gauge_work_J'] and loss == row['loss_J'], 'frame meters')
    return source, air, vapour, gas_j, bath-ambient-quad-loss, {j for j, b in enumerate(bonds) if b[-1]}


def audit(directory):
    data = {}
    for name in ('thermal', 'base', 'pending', 'moving', 'variant', 'sealed', 'alternative'):
        data[name] = (directory/(name+'.gki')).read_bytes()
        frame(data[name], b'GKI2')
    with (directory/'release.csv').open(encoding='utf-8', newline='') as stream:
        records = list(csv.DictReader(stream))
    check(len(records) == 8, 'row count')
    for j, (arm, start, strength) in enumerate([('sealed', 'moving', 2000), ('alternative', 'variant', 200000)]):
        rows = []
        for tick, row in enumerate(records[j*4:j*4+4]):
            check(row.pop('arm') == arm and row.pop('peer_open') == ('true' if tick == 1 else 'false'),
                  'peer schedule')
            r = {key: float(v) for key, v in row.items()}
            check(all(math.isfinite(q) for q in r.values()), 'nonfinite')
            check(r['tick'] == tick and r['pending'] == (3, 2, 0, 0)[tick], 'agenda')
            check(r['kitchen_s'] == r['mechanical_s'] == tick/128 and r['net_gas_kg'] == 0, 'clock or vent')
            close(r['mechanical_J'], r['gauge_work_J']-r['loss_J'], 1e-6, 'mechanical work')
            for label, limit in [('kitchen_error_kg', 1e-10), ('kitchen_error_J', 1e-5),
                                 ('probe_error_kg', 1e-12), ('probe_error_J', 1e-6)]:
                close(r[label], 0, limit, label)
            rows.append(r)
        a = inspect(data[start], rows[1], strength)
        b = inspect(data[arm], rows[3], strength)
        check(a[0] == b[0] and all(a[0] in data[k] for k in ('base', 'pending', 'thermal')), 'source history')
        check(a[5] <= b[5], 'damage reversal')
        close(a[1], b[1], 1e-12, 'dry air')
        close(a[2], b[2], 1e-12, 'vapour')
        delta = rows[3]['storage_J']-rows[1]['storage_J']
        close(delta, b[3]-a[3]+rows[3]['mechanical_J']-rows[1]['mechanical_J'], 1e-8, 'gas + mechanics')
        close(delta, b[4]-a[4], 1e-6, 'independent balance')
        print(arm, 'broken interfaces', len(a[5]), 'to', len(b[5]))
    return data


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder', type=Path)
    parser.add_argument('--cli', type=Path)
    args = parser.parse_args()
    files = audit(args.folder)
    if args.cli:
        with tempfile.TemporaryDirectory() as fresh:
            for checkpoint, end in [('pending', 'sealed'), ('moving', 'sealed'), ('variant', 'alternative')]:
                target = Path(fresh)/(checkpoint+'.gki')
                subprocess.run([str(args.cli.resolve()), '--kitchen', 'continue',
                                str(args.folder/(checkpoint+'.gki')), '3', str(target)], check=True)
                check(target.read_bytes() == files[end], checkpoint)
                print(checkpoint, 'matched', end)
