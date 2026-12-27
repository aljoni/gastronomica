"""Audit Phase V recorded fields and histories without Core or viewer imports.

Use measured distances on the recorded grid. Integrate exposed intervals directly,
eliminate the area-constraint multiplier algebraically and reconstruct energy.
"""
import argparse
import csv
import math
from collections import defaultdict
from math import fsum, pi
from pathlib import Path

ARMS = ("closed opened repeat column column_door wet_contact permanent no_drag fixed_area "
        "exposed exposed_door no_radial low_gas high_gas colder wetter cooler cool_tin softer stiffer weak_wall strong_wall "
        "strong_matrix high_flow low_flow higher_diffusion plain_150 plain_200 plain_240 popover_240").split()
RADIAL = ('radial_heat_J', 'radial_air_kg', 'radial_liquid_kg', 'radial_vapor_kg')
METERS = RADIAL + tuple(("in_air_kg in_vapor_kg out_air_kg out_vapor_kg evap_kg condensed_kg "
                         "out_J in_J broken detached interface_J dissipation_J defect_J "
                         "shape_loss_J max_correction_K").split())
ATM, RADIUS, RIM, CUP, CP = 101325., .032, .030, 21., 4180.
AREA = pi * RADIUS**2
WORST = defaultdict(float)
location = ''


def check(condition, message):
    if not condition:
        raise ValueError(f'{location} {message}')


def match(name, a, b, tol):
    error = abs(a-b)
    if not error <= tol:
        raise ValueError(f'{location} {name} difference {error} exceeds {tol}')
    WORST[name] = max(error, WORST[name])


def records(root, name):
    with (root/(name+'.csv')).open(encoding='utf-8', newline='') as f:
        reader = csv.DictReader(f, strict=True)
        check(reader.fieldnames and len(set(reader.fieldnames)) == len(reader.fieldnames), 'header '+name)
        for row in reader:
            if None in row or not all(row.values()):
                raise ValueError(f'Malformed {name} row {reader.line_num}')
            for key, value in row.items():
                if key not in ('arm', 'fluid'):
                    row[key] = float(value)
                    if not math.isfinite(row[key]):
                        raise ValueError(f'Nonfinite {key} in {name} row {reader.line_num}')
            yield row


def history(u, a, start, prev):
    check(a['s'] < 1200 or a['air_C'] == 20, 'resting climate')
    check(all(0 < a[k] <= 275 for k in ('air_C', 'tin_C', 'mean_C')), 'temperature')
    check(0 <= a['gap_m3'] < a['gas_m3'] < a['depth_m']*AREA, 'gas volume')
    check(0 <= a['peak_dispersed'] <= 1 and prev['support']-1e-14 <= a['support'] <= 1+1e-14,
          'dispersion or support history')
    check(0 <= a['shape_J'] and 0 <= a['contact_m2'] <= 2*pi*RADIUS*RIM+1e-15 and
          a['free_m2'] >= AREA-1e-15 and a['max_correction_K'] < .05, 'trace domain')
    for k in METERS:
        check(a[k] >= prev[k] >= 0 and (a['s'] or a[k] == 0), 'counter '+k)
    check(all(a[k].is_integer() and a[k] <= u['bands']*u['rings'] for k in ('broken','detached')),
          'zone count')
    check((a['interface_J'] > prev['interface_J']) ==
          (a['broken'] > prev['broken'] or a['detached'] > prev['detached']), 'damage work')
    if u['rings'] == 1 or u['radial_scale'] == 0:
        check(all(a[k] == 0 for k in RADIAL), 'traffic on disconnected rings')
    if u['rings'] == 1 or u['shear_Pa'] == 0:
        check(a['shape_J'] == a['shape_loss_J'] == a['wall_load_Pa'] == 0 and
              a['max_move_m'] < 1e-14, 'fixed radial geometry')
    # Internal face transport cancels in the overall inventory.
    w0 = start['liquid_kg'] + start['vapor_kg']
    water = a['liquid_kg'] + a['vapor_kg']
    match('water_kg', w0 + a['in_vapor_kg'] - a['out_vapor_kg'], water, 1e-12)
    match('air_kg', start['air_kg'] + a['in_air_kg'] - a['out_air_kg'], a['air_kg'], 1e-12)
    match('liquid_kg', start['liquid_kg'] + a['condensed_kg'] - a['evap_kg'], a['liquid_kg'], 1e-12)
    mass = u['flour_kg'] + u['egg_kg'] + u['fluid_kg']
    match('stored_kg', mass - w0 + water + a['air_kg'], a['mass_kg'], 1e-13)
    dm = fsum([mass, start['air_kg'], a['in_air_kg'], a['in_vapor_kg'],
               -a['out_air_kg'], -a['out_vapor_kg'], -a['mass_kg']])
    match('mass_kg', dm, 0, 1e-10)
    match('mass_meter_kg', dm, a['residual_kg'], 1e-14)
    dv = a['gas_m3'] - start['gas_m3']
    match('volume_change_m3', (a['depth_m']-start['depth_m'])*AREA,
          dv+(a['liquid_kg']-start['liquid_kg'])/997., 1e-16)
    match('atmosphere_J', ATM*dv, a['work_J'], 1e-9)
    de = fsum([start['storage_J'], a['heat_J'], a['in_J'], -a['out_J'], -ATM*dv, -a['storage_J']])
    match('energy_J', de, 0, 1e-5)
    match('energy_meter_J', de, a['residual_J'], 1e-9)


def section(a, i, j, rings, heights, radius):
    """Two material intervals. At an internal step, integrate only their
    portions above the neighbouring envelope. An adjacent slit is internal."""
    lo, hi = a['low_m'], a['high_m']
    p, q = a['gap_low_m'], a['gap_high_m']
    check(lo <= p <= q <= hi and hi-lo > q-p, 'gap geometry')
    match('centre_m', p-lo, hi-q, 1e-15)
    area = pi*(radius[i+1]**2 - radius[i]**2)
    free = area if j == len(rings[i])-1 else 0.
    wall = 0.
    for left, right in ((lo,p), (q,hi)):
        for k, r in ((i-1, radius[i]), (i+1, radius[i+1])):
            if k < 0:
                continue
            edge = RIM if k == len(rings) else heights[k]
            free += 2*pi*r*max(0., right-max(left,edge))
            if k == len(rings) and not a['detached']:
                wall += 2*pi*r*max(0., min(right,RIM)-left)
    match('wall_m2', a['contact_m2'], wall, 1e-15)
    match('exposure_m2', a['free_m2'], free, 1e-15)
    return area, area*(q-p)


def radial(u, r, rings, radius, heights, initial, last, old_radius):
    """Normalise by material weights fixed at admission. The weighted sum
    of increments in area ratio vanishes, eliminating drag from the load."""
    n = len(rings)
    volume = initial['depth_m']*AREA
    stiffness = u['shear_Pa'] if n > 1 else 0.
    move = max(abs(x-RADIUS*i/n) for i, x in enumerate(radius[:-1]))
    match('displacement_m', r['max_move_m'], move, 1e-15)
    energy = load = bound = 0.
    for i, h in enumerate(heights):
        f = ((i+1)**2 - i*i) / n**2
        a = (radius[i+1]**2-radius[i]**2)/(RADIUS**2*f)
        a0 = (old_radius[i+1]**2-old_radius[i]**2)/(RADIUS**2*f)
        natural = (a*AREA*h/volume)**(2/3)
        if not r['s']:
            match('start_area_ratio', a, 1., 1e-12)
        d = a/natural
        energy += stiffness*volume*f*(d-1-math.log(d))
        load += stiffness*f*(1/a - 1/natural)
        bound += volume*u['viscosity_Pas']*f*(a-a0)**2 / 20
    match('shape_J', r['shape_J'], energy, 1e-12)
    match('wall_load_Pa', r['wall_load_Pa'], load, 1e-7)
    check(r['shape_loss_J'] - last['shape_loss_J'] + 1e-13 >= bound, 'radial dissipation bound')
    return energy


def matrix(a, ref, water, dry, cp, scale):
    """Infer fat from volume closure. Evaluate the series conductivity
    directly in terms of resistance through gas and porous matrix lengths."""
    c, w, g = a['temp_C'], a['liquid_kg'], a['gas_m3']
    air, vapor, p = a['air_kg'], a['vapor_kg'], a['pressure_Pa']
    check(.01 <= c <= 275 and min(w, g, vapor, air, p, a['conductivity_WmK']) > 0, 'cell domain')
    match('ideal_gas_Pa', p, (287.05*air+461.5*vapor)*(c+273.15)/g, 1e-6)
    protein = a['protein_kg']
    fat = (ref-water/997-protein/1330-(dry-protein)/1550) / (1/925-1/1550)
    check(0 < protein <= dry and 0 <= fat <= dry-protein, 'constituent reconstruction')
    t = min(150., c)
    v = [w/997, protein/1330, fat/925, (dry-protein-fat)/1550]
    k = [.57109+.0017625*t-6.7036e-6*t*t, .17881+.0011958*t-2.7178e-6*t*t,
         .18071-.00027604*t-1.7749e-7*t*t, .20141+.0013874*t-4.3312e-6*t*t]
    km = fsum(x*y for x,y in zip(v,k))/fsum(v)
    contrast = (.026-km)*a['dispersed']/(.026+2*km)
    width = a['high_m']-a['low_m']
    gap = a['gap_high_m']-a['gap_low_m']
    resist = (width-gap)*(1-contrast)/(km*(1+2*contrast))+gap/.026
    match('conductivity_WmK', a['conductivity_WmK'], width/resist, 1e-11)
    match('moisture', a['moisture'], w/(w+dry), 1e-13)
    match('dry_kg', a['dry_kg'], dry, 1e-15)
    h = c*(cp*dry+CP*w)
    match('matrix_J', h, a['enthalpy_J'], 1e-9)
    modulus = 20+scale*a['support']
    match('stiffness_Pa', modulus, a['stiffness_Pa'], 1e-8)
    check(a['elastic_J']+1e-11 >= ref*a['stress_Pa']**2/(2*modulus), 'elastic lower bound')
    return fsum([h, 1006*c*air, (2500900+1735*c)*vapor, -p*g, a['elastic_J'], a['fracture_J']])


def damage(u, band, old, key, sites, outer):
    b = band[0]
    for k in ('broken','detached'):
        check(b[k] in (0,1) and b[k] >= old[k] and all(x[k]==b[k] for x in band), 'irreversible '+k)
    check(outer or not b['detached'], 'detachment without wall')
    check(all(x['fracture_J']==0 for x in band[1:]), 'duplicate work')
    work = b['fracture_J']-old['fracture_J']
    # The event can take place between samples. Use the largest possible
    # exposed area for the corresponding event, not the current area.
    maximum = ((b['broken']-old['broken'])*AREA*u['separation_Jm2'] +
               (b['detached']-old['detached'])*2*pi*RADIUS*RIM*u['adhesion_Jm2'])
    check(0 <= work <= maximum+1e-14 and (work>0)==(maximum>0), 'interface event cost')
    if b['broken']:
        if key not in sites:
            sites[key] = max(band,key=lambda x: 20+u['set_Pa']*x['support']-x['stiffness_Pa'])['cell']
        return sites[key]
    return None


def snapshot(u, r, rings, initial, first, old, last, sites, onsets):
    n, m = len(rings), len(rings[0])
    span = m//int(u['bands'])
    height = [x[-1]['high_m'] for x in rings]
    radius = [0.] + [x[0]['outer_m'] for x in rings]
    old_radius = [0.] + [x[0]['outer_m'] for x in old]
    match('bore_m', radius[-1], RADIUS, 1e-15)
    check(all(aa<bb for aa,bb in zip(radius,radius[1:])), 'crossed annuli')
    shape = radial(u,r,rings,radius,height,initial,last,old_radius)
    water = initial['liquid_kg']+initial['vapor_kg']
    dry = u['flour_kg']+u['egg_kg']+u['fluid_kg']-water
    ref = initial['gas_m3']*(1/u['gas_fraction']-1)
    base = first[0][0]
    cp = (base['enthalpy_J']/base['temp_C']-CP*base['liquid_kg'])/base['dry_kg']
    check(0<cp<CP, 'inferred dry heat capacity')
    energy = [CUP*r['tin_C'],shape]
    gap = volume = broken = detached = 0
    for i, column in enumerate(rings):
        f = (2*i+1)/(n*n*m)
        for j,a in enumerate(column):
            prior = old[i][j]
            check((a['arm'],a['s'],a['ring'],a['cell'])==(r['arm'],r['s'],i,j), 'field index')
            check(a['inner_m']==radius[i] and a['outer_m']==radius[i+1] and
                  a['low_m']==(column[j-1]['high_m'] if j else 0.), 'mesh continuity')
            if j%span==0:
                site = damage(u,column[j:j+span],prior,(i,j),sites,i+1==n)
                broken += a['broken']
                detached += a['detached']
            for k in ('gelatinized','coagulated','support'):
                check(0 <= prior[k] <= a[k] <= 1, 'setting '+k)
            check(a['protein_kg']==prior['protein_kg'], 'protein identity')
            if not r['s']:
                match('admission_C', a['temp_C'], u['initial_C'], 1e-10)
                match('admission_gas_m3', a['gas_m3'], f*initial['gas_m3'], 1e-17)
                match('admission_water_kg', a['vapor_kg']+a['liquid_kg'], f*water, 1e-15)
                check(a['broken']==a['detached']==a['fracture_J']==0, 'initial damage')
            area, gapvol = section(a,i,j,rings,height,radius)
            v = area*(a['high_m']-a['low_m'])
            g = a['gas_m3']
            match('cell_m3', v, f*ref+(a['liquid_kg']-f*water)/997+g, 1e-17)
            check(gapvol < g < v, 'gas outside material')
            match('dispersed', a['dispersed'], (g-gapvol)/(v-gapvol), 1e-12)
            if gapvol > 0:
                check(j==site, 'gap without damage')
                onsets.setdefault((i,j),g-gapvol)
            if (i,j) in onsets:
                match('opening_m3',gapvol,max(0.,g-onsets[i,j]),1e-16)
            energy.append(matrix(a,f*ref,f*water,f*dry,cp,u['set_Pa']/(span if j==site else 1)))
            gap += gapvol
            volume += v
    cells = [a for col in rings for a in col]
    check((broken,detached)==(r['broken'],r['detached']), 'zone tally')
    for k in ('liquid_kg','air_kg','vapor_kg','gas_m3','free_m2','contact_m2'):
        match('sum_'+k, r[k], fsum(a[k] for a in cells), 1e-15)
    match('interface_J', r['interface_J'], fsum(a['fracture_J'] for a in cells), 1e-12)
    match('storage_J', r['storage_J'], fsum(energy), 1e-8)
    match('depth_m', r['depth_m'], volume/AREA, 1e-14)
    match('axis_m', r['axis_m'], height[0], 1e-15)
    match('rim_m', r['rim_m'], height[-1], 1e-15)
    match('gap_m3', r['gap_m3'], gap, 1e-16)
    match('peak_Pa', r['peak_Pa'], max(a['pressure_Pa'] for a in cells), 1e-7)
    match('peak_dispersed', r['peak_dispersed'], max(a['dispersed'] for a in cells), 1e-12)
    match('largest_gap_m', r['largest_gap_m'], max(a['gap_high_m']-a['gap_low_m'] for a in cells), 1e-15)
    match('support', r['support'], fsum(a['dry_kg']*a['support'] for a in cells)/dry, 1e-13)
    temp = fsum(a['temp_C']*(a['dry_kg']+a['liquid_kg']) for a in cells)/(r['liquid_kg']+dry)
    match('mean_C', r['mean_C'], temp, 1e-10)


def main(root):
    global location
    WORST.clear()
    report = root/'audit.txt'
    report.write_text('INCOMPLETE\n',encoding='utf-8')
    inputs = list(records(root,'inputs'))
    check([x['arm'] for x in inputs]==ARMS, 'protocol arms')
    traces = records(root,'traces')
    fields = records(root,'fields')
    pairs = {'opened':'closed','repeat':'closed','column_door':'column','exposed_door':'exposed'}
    common = {}
    rows = snapshots = count = 0
    for u in inputs:
        arm = u['arm']
        location = arm
        n,m = int(u['rings']), int(u['cells'])
        check(abs(u['area_m2']-AREA)<1e-16 and 0<u['gas_fraction']<1 and u['rings'] in (1,4) and
              u['cells']==16 and u['bands']==4 and u['hz']==4, 'inputs')
        check(u['exposed']==int(arm in ('exposed','exposed_door')), 'vent variant')
        sites, onsets = {}, {}
        for s in range(0,1501,5):
            location = f'{arm} {s}s'
            r = next(traces,None)
            check(r and r['arm']==arm and r['s']==s,'trace index')
            check(r['door']==int(arm in ('opened','column_door','exposed_door') and 480<=s<500), 'door timing')
            if not s:
                initial = last = prev = r
                match('initial_tin_C',r['tin_C'],u['tin_C'],1e-10)
            history(u,r,initial,prev)
            prev = r
            rows += 1
            rings = None
            if s%20==0:
                rings = [[next(fields,None) for j in range(m)] for i in range(n)]
                check(rings[-1][-1], 'missing field')
                if not s:
                    old = first = rings
                snapshot(u,r,rings,initial,first,old,last,sites,onsets)
                snapshots += 1
                count += n*m
                old = rings
                last = r
            if arm in pairs.values() or arm in pairs and (arm=='repeat' or s<=480):
                state = [x for k,x in r.items() if k not in ('arm','door')]
                if rings:
                    state.extend(x for col in rings for a in col for k,x in a.items() if k != 'arm')
                if arm in pairs:
                    check(state==common[pairs[arm],s], 'unmatched controls')
                else:
                    common[arm,s] = state
    check(next(traces,None) is None and next(fields,None) is None, 'trailing records')
    lines = [f'PASS {len(inputs)} arms, {rows} traces, {snapshots} sections, {count} cells',
             'Exact repeat and paired agreement through intervention onset.',
             'Maximum absolute differences at recorded times']
    lines.extend(f'{k} {v:.6e}' for k,v in sorted(WORST.items()))
    lines.extend(['Dry heat capacity inferred from initial matrix enthalpy.',
                  'The checks reconstruct sampled states, not trajectories between samples.',
                  'They provide no independent physical validation.'])
    report.write_text('\n'.join(lines)+'\n', encoding='utf-8')
    print(lines[0])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root',type=Path)
    main(parser.parse_args().root)
