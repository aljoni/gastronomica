"""Read-only numerical audit of the pinned Lipids II assays. Python 3.9+ stdlib.
Run python3 -IB audit.py RESULTS > verification.json. Any failure exits nonzero.
"""
import csv
import hashlib
import json
import math
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
TIMES = range(0, 301, 5)
CP = .811*2010 + .179*4180 + .009*2030 + .001*1590
FAT = .02*.811  # kg
THERMAL = 'id path mass_g depth_mm n dt_s initial_C plate_C h_plate k_W_mK'
EXTRACTION = 'id dt_s start_C plate_C hA_W_K access_s_inv pressure_Pa receiver_W_kg_K permeability_m2'
ERRORS = {}
EXAMPLES = {}
COUNTS = {}


def require(ok, detail):
    if not ok:
        raise ValueError(detail)


def check(label, value, reference, tolerance):
    error = abs(value-reference)
    require(error <= tolerance, (label, value, reference, tolerance))
    ERRORS[label] = max(ERRORS.get(label, 0), error)


def rows(root, name, columns, count):
    path = root/(name+'.csv')
    if name.endswith('-inputs'):
        require(path.read_bytes() == (HERE/path.name).read_bytes(), f'Input differs: {name}')
    data = []
    with path.open(encoding='ascii', newline='') as f:
        reader = csv.DictReader(f, strict=True)
        require(reader.fieldnames == columns.split(), f'Unexpected schema: {name}')
        for r in reader:
            where = (name, reader.line_num)
            require(None not in r and None not in r.values(), where)
            for k, v in r.items():
                if k in ('id', 'path', 'fit', 'protocol', 'stage') or (k == 'pool_C' and v == ''):
                    continue
                r[k] = float(v)
                require(math.isfinite(r[k]), (where, k))
            data.append(r)
    require(len(data) == count, (name, len(data), count))
    if name.endswith('-inputs'):
        require(len({r['id'] for r in data}) == count, f'Duplicate case: {name}')
    COUNTS[name] = count
    return data


def match(row, expected):
    for k, v in expected.items():
        require(row[k] == v, (row['id'], k, row[k], v))


def digest(data, identity, columns):
    # Lipids I 'reference' numeric projections, pinned independently of this run.
    h = hashlib.sha256()
    for r in data:
        if r['id'] == identity:
            h.update((','.join(str(r[c]) for c in columns.split())+'\n').encode('ascii'))
    return h.hexdigest()


def phase(t, path='tail40'):
    # Independent interpolation of crystalline fraction and remaining DSC fraction.
    if path == 'scan43':
        knots = [(30, .0271, .192), (35, .0023, .051), (40, 0, .001), (43, 0, 0)]
    else:
        require(path in ('tail40', 'tail43', 'transfer40'), path)
        knots = [(10, .424, .4907), (20, .1389, .1487), (30, .0271, .011),
                 (35, .0023, .0001), (43 if path == 'tail43' else 40, 0, 0)]
    knots.append((90, 0, 0))
    for (a, x, u), (b, y, v) in zip(knots, knots[1:]):
        if a <= t <= b:
            return ((b-t)*x+(t-a)*y)/(b-a), ((b-t)*u+(t-a)*v)/(b-a)
    raise ValueError((path, t))


def heating(root):
    configs = rows(root, 'thermal-inputs', THERMAL, 13)
    summaries = rows(root, 'thermal', THERMAL+' time_s plate_face_C mean_C top_face_C solid_g '
                     'liquid_g heat_J residual_J hotPath_g', 13*61)
    cells = rows(root, 'cells', 'id time_s i T_C sfc h_J_kg', 13*61*32)
    history, profiles = iter(summaries), iter(cells)
    for cfg in configs:
        key, path, mass = cfg['id'], cfg['path'], cfg['mass_g']
        require(cfg['n'] == 32, key)
        if path == 'transfer40':
            fat, cp = .8359, .8359*2010+.1511*4180+.0118*2030+.0012*1130
        else:
            fat, cp = .811, CP
        t0, remainder = (30, .192) if path == 'scan43' else (10, .4907)
        initial, plate = cfg['initial_C'], cfg['plate_C']
        k2 = 2*cfg['k_W_mK']*32/(cfg['depth_mm']*.001)
        h = cfg['h_plate']
        old = [initial]*32
        for t in TIMES:
            r = next(history)
            match(r, dict(cfg, time_s=t))
            temperatures, solid, enthalpy = [], [], []
            for i in range(32):
                c = next(profiles)
                match(c, dict(id=key, time_s=t, i=i))
                temp = c['T_C']
                require(old[i]-1e-11 <= temp <= (temperatures[-1] if i else plate)+1e-11,
                        (key, t, i, 'thermal ordering'))
                require(t or temp == initial, (key, t, i, 'initial C'))
                s, remaining = phase(temp, path)
                e = cp*(temp-t0)+fat*61960*(remainder-remaining)
                require(0 <= c['sfc'] <= 1, (key, t, i, 'SFC'))
                check('cell_sfc', c['sfc'], s, 1e-13)
                check('cell_J_kg', c['h_J_kg'], e, 1e-8)
                temperatures.append(temp)
                solid.append(s)
                enthalpy.append(e)
            old = temperatures
            check('mean_K', r['mean_C'], math.fsum(temperatures)/32, 1e-10)
            check('top_K', r['top_face_C'], temperatures[-1], 1e-10)
            check('contact_K', r['plate_face_C'], (plate*h+k2*temperatures[0])/(h+k2), 1e-10)
            check('above35_g', r['hotPath_g'], mass*sum(x > 35 for x in temperatures)/32, 1e-12)
            check('solid_g', r['solid_g'], mass*fat*math.fsum(solid)/32, 1e-11)
            check('thermal_mass_g', r['solid_g']+r['liquid_g'], mass*fat, 1e-11)
            initial_h = cp*(initial-t0)+fat*61960*(remainder-phase(initial, path)[1])
            balance = mass*.001*(math.fsum(enthalpy)/32-initial_h)-r['heat_J']
            check('thermal_J', balance, 0, 1e-7)
            check('thermal_ledger_J', r['residual_J'], balance, 1e-9)
            if t == 300:
                EXAMPLES.setdefault('mean_C_300s', {})[key] = r['mean_C']
    # SHA-256 from I-rerun/history.csv (plate_J as heat_J) and profiles.csv,
    # id=reference, selected fields canonically written as Python floats in CSV order.
    hashes = {
        'history': digest(summaries, 'slow-plate', 'time_s plate_face_C mean_C top_face_C '
                          'solid_g liquid_g heat_J residual_J'),
        'profiles': digest(cells, 'slow-plate', 'i T_C sfc h_J_kg')
    }
    require(hashes == {
        'history': '0b98b0c3184dd6ff531f5f5a6df9a72e7394be09a022479b351a31117f18122b',
        'profiles': '06a455ec5787574b7bf8d04877cb7a2cb4b0ca50d3dd9f483dc8ddd86d25227f'
    }, 'Lipids I reference mismatch')
    return hashes


def donor(t, removed):
    return (.02*CP-removed*2010)*(t-10) - FAT*61960*phase(t)[1]


def reheat(t, removed, heat):
    # Integrate constant capacity segments rather than calling a numerical inverse.
    for limit, latent in ((35, .0109/5), (40, .0001/5), (90, 0)):
        if t < limit:
            capacity = .02*CP-removed*2010+FAT*61960*latent
            if heat <= capacity*(limit-t):
                return t+heat/capacity
            heat -= capacity*(limit-t)
            t = limit
    raise ValueError('Heating domain exceeded')


def cascade(a, b, t, dt):
    # Exact discrete transition matrix power or its continuous limit.
    if dt:
        n = round(t/dt)
        u, v = (1-a*dt)**n, (1-b*dt)**n
        repeated = a*t*u/(1-a*dt)
    else:
        u, v = math.exp(-a*t), math.exp(-b*t)
        repeated = a*t*u
    mobile = repeated if a == b else a*(u-v)/(b-a)
    return FAT*u, FAT*mobile, FAT*(1-u-mobile)


def extraction(root):
    configs = rows(root, 'extraction-inputs', EXTRACTION, 11)
    history = iter(rows(root, 'extraction', 'id time_s dt_s mass_g fat_g start_C plate_C hA_W_K '
                        'access_s_inv pressure_Pa rate_s_inv T_C pool_C solid_g trapped_g mobile_g '
                        'collected_g plate_J carried_J tray_J receiver_J pump_J residual_J residual_kg', 11*61))
    ledger = iter(rows(root, 'ledger', 'id time_s active_m2 donor_delta_J donor_residual_J '
                       'receiver_residual_J valve_J resistor_J work_residual_J', 11*61))
    records = {}
    continuous_error = 0
    for cfg in configs:
        key, dt = cfg['id'], cfg['dt_s']
        a, p = cfg['access_s_inv'], cfg['pressure_Pa']
        b = cfg['permeability_m2']*p/(.020*.25*.002**2)
        T, plate = cfg['start_C'], cfg['plate_C']
        S = FAT*phase(T)[0]
        B = FAT-S
        M = R = Q = carried = tray = 0
        for t in TIMES:
            r, w = next(history), next(ledger)
            match(r, {k: v for k, v in cfg.items() if k in r})
            match(r, dict(time_s=t, mass_g=20, fat_g=16.22))
            match(w, dict(id=key, time_s=t))
            check('rate_per_s', r['rate_s_inv'], b, 1e-15)
            for _ in range(round(5/dt) if t else 0):
                q = cfg['hA_W_K']*(plate-T)*dt
                T = reheat(T, R, q)
                Q += q
                new_solid = FAT*phase(T)[0]
                B += S-new_solid
                S = new_solid
                sent, opened = M*b*dt, B*a*dt
                B -= opened
                M += opened-sent
                tray += (R*2010*(plate-10)-carried-tray)*(-math.expm1(-cfg['receiver_W_kg_K']*dt/2010))
                carried += sent*2010*(T-10)
                R += sent
            temp = r['T_C']
            require(cfg['start_C'] <= temp <= plate, (key, t, temp))
            check('donor_K', temp, T, 1e-9)
            inventories = [r[k]/1000 for k in ('solid_g', 'trapped_g', 'mobile_g', 'collected_g')]
            require(min(inventories) >= 0, (key, t, inventories))
            for v, ref in zip(inventories, (S, B, M, R)):
                check('transfer_kg', v, ref, 1e-13)
            removed = inventories[-1]
            mass = math.fsum(inventories)-FAT
            check('mass_kg', mass, 0, 1e-13)
            check('mass_ledger_kg', r['residual_kg'], mass, 1e-15)
            check('active_m2', w['active_m2'], inventories[2]/(900*.25*.002), 1e-14)
            require(0 <= w['active_m2'] <= .04, (key, t, 'area'))
            for k, v in [('plate_J', Q), ('carried_J', carried), ('tray_J', tray),
                         ('receiver_J', carried+tray)]:
                check(k, r[k], v, 1e-7)
            if removed:
                check('receiver_K', r['pool_C'], 10+r['receiver_J']/(removed*2010), 1e-9)
            else:
                require(r['pool_C'] == '' and r['receiver_J'] == 0, (key, t, 'empty receiver'))
            delta = donor(temp, removed)-donor(cfg['start_C'], 0)
            check('delta_J', w['donor_delta_J'], delta, 1e-9)
            balances = {
                'donor_residual_J': delta+r['carried_J']-r['plate_J'],
                'receiver_residual_J': r['receiver_J']-r['carried_J']-r['tray_J'],
                'residual_J': delta+r['receiver_J']-r['plate_J']-r['tray_J']
            }
            for k, v in balances.items():
                check(k, v, 0, 1e-7)
                check('ledger_'+k, (w if k in w else r)[k], v, 1e-9)
            check('pump_J', r['pump_J'], p*removed/900, 1e-13)
            check('valve_J', w['valve_J'], 0, 0)
            check('resistor_J', w['resistor_J'], p*removed/900, 1e-13)
            balance = r['pump_J']-w['resistor_J']-w['valve_J']
            check('work_residual_J', balance, 0, 1e-13)
            check('ledger_work_J', w['work_residual_J'], balance, 1e-13)
            if cfg['start_C'] == plate:
                for actual, exact in zip(inventories[1:], cascade(a, b, t, dt)):
                    check('exact_discrete_kg', actual, exact, 1e-13)
                continuous_error = max(continuous_error, abs(removed-cascade(a, b, t, 0)[2]))
            records[key, t] = r
    for t in TIMES:
        for name in ('collected_g', 'pump_J'):
            check('swapped_'+name, records['swap-a', t][name], records['swap-b', t][name], 1e-11)
    for prefix, field in [('swap', 'mobile_g'), ('probe', 'collected_g')]:
        pair = [records[prefix+'-'+case, 300][field] for case in 'ab']
        require(abs(pair[0]-pair[1]) > 1e-8, (prefix, field))
        EXAMPLES[prefix+'_'+field+'_300s'] = pair
    EXAMPLES['isothermal_max_collected_difference_vs_continuous_kg'] = continuous_error
    EXAMPLES['collected_g_300s'] = {k: r['collected_g'] for (k, t), r in records.items() if t == 300}


FITS = [
    ('pams-5', 'table-2011', 1.3e6, 1.5e8, [(470000, 46.4)]),
    ('pams-20', 'table-2011', 54000, 1.2e7, [(26000, 46.9)]),
    ('mainland-5', 'table-2011', 1.7e6, 1.6e8, [(560000, 46.6)]),
    ('mainland-20', 'table-2011', 73000, 1.7e7, [(37000, 47.4)]),
    ('pams-5', 'table-2009', 1309000, 156e6, [(149800, 200), (49200, 1210), (11000, 8640)]),
    ('pams-20', 'table-2009', 72300, 12e6, [(7400, 240), (2500, 1500), (1200, 5190)])
]


def creep(root):
    history = iter(rows(root, 'creep', 'id fit temperature_C protocol stage time_s stress_Pa strain '
                        'instantaneous delayed permanent work_J_m3 stored_J_m3 dissipated_J_m3 residual_J_m3', 1152))
    for name, fit, g0, eta, modes in FITS:
        for pulse in (300, 30):
            last = 0
            stages = [('start', 0)] + [('hold', t) for t in range(0, pulse+1, 5)]
            stages += [('recover', t) for t in range(pulse, pulse+301, 5)]
            for stage, t in stages:
                r = next(history)
                stress = 250 if stage == 'hold' else 0
                match(r, dict(id=name, fit=fit, temperature_C=int(name.split('-')[1]),
                              protocol='pulse-'+str(pulse), stage=stage, time_s=t, stress_Pa=stress))
                held = min(t, pulse)
                x = [250/g*(-math.expm1(-held/tau)) for g, tau in modes]
                y = [v*math.exp(-(t-held)/tau) for v, (_, tau) in zip(x, modes)]
                permanent = 250*held/eta
                inst = stress/g0
                work = .5*stress*inst + 250*(permanent+sum(x))
                stored = .5*(stress*inst+sum(g*v*v for (g, _), v in zip(modes, y)))
                for field, value in [('instantaneous', inst), ('permanent', permanent), ('delayed', sum(y)),
                                     ('strain', inst+permanent+sum(y))]:
                    check('creep_'+field, r[field], value, 1e-14)
                for field, value in [('work_J_m3', work), ('stored_J_m3', stored),
                                     ('dissipated_J_m3', work-stored)]:
                    check('creep_'+field, r[field], value, 1e-10)
                require(r['stored_J_m3'] >= 0 and r['dissipated_J_m3'] >= last-1e-12, (name, fit, t))
                last = r['dissipated_J_m3']
                balance = r['work_J_m3']-r['stored_J_m3']-last
                check('creep_balance_J_m3', balance, 0, 1e-11)
                check('creep_ledger_J_m3', r['residual_J_m3'], balance, 1e-11)
                if stage == 'hold' and t == 300:
                    EXAMPLES.setdefault('strain_300s', {})[name+'/'+fit] = r['strain']


if __name__ == '__main__':
    if len(sys.argv) != 2:
        raise SystemExit('Usage: python3 -IB audit.py RESULTS > verification.json')
    root = Path(sys.argv[1])
    reference = heating(root)
    extraction(root)
    creep(root)
    print(json.dumps(dict(status='computational checks passed', rows=COUNTS,
                          samples_per_case=len(TIMES), Lipids_I_projection_sha256=reference,
                          max_absolute_errors=ERRORS, examples=EXAMPLES),
                     indent=2, sort_keys=True, allow_nan=False))
