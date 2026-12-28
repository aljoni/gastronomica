"""Independent ledger, block replay and Fourier checks on the one-way catch. Standard library."""
import csv
import json
import math
import sys
from pathlib import Path

folder = Path(sys.argv[1])
g, rho, cp, dx = 9.80665, 900., 2010., .02
area = dx**2
cap = 12000 * area
prewet = .00015 * area * rho
start_kg = prewet * 96
tags = ['starter_g', 'w0s0_g', 'w0s1_g', 'w1s0_g', 'w1s1_g']
obs = {}


def check(label, actual, expected, allowed):
    err = abs(actual - expected)
    if not (err <= allowed):
        raise ValueError((label, actual, expected, err))
    obs[label] = max(err, obs.get(label, 0))


def table(suffix, others=()):
    with (folder / (suffix+'.csv')).open() as f:
        for row in csv.DictReader(f):
            for key in row:
                if key not in others:
                    row[key] = float(row[key])
                    if not math.isfinite(row[key]):
                        raise ValueError(key)
            yield row


def check_ledger(r, kg, temp, plate, initial_potential, cells):
    check('mass_kg', r['kg'], kg+r['net_kg'], 1e-11)
    check('oil_J', r['film_J'], kg*cp*temp+r['net_J']+r['exchange_J'], 2e-7)
    check('plate_J', r['plate_J'], cap*cells*plate+r['bath_J']-r['exchange_J'], 2e-7)
    check('work_J', r['potential_J']+r['dissipated_J'], initial_potential+r['load_J'], 1e-13)
    if r['dissipated_J'] < 0:
        raise ValueError('negative dissipation')


def tray_ledger(r):
    check_ledger(r, start_kg, 70, 70, start_kg*g*.00015/2, 96)


def mode_checks():
    # Zero-normal-flux cell-centred eigenvalues and 2D continuum limit.
    rate = rho*g*.001**3/(3*.02)
    exact = math.exp(-12*rate*math.pi**2*(.24**-2+.16**-2))
    space, time = [], []
    rows = list(table('film-modes'))
    if len(rows) != 16:
        raise ValueError('mode rows')
    for r in rows:
        nx, ny, dt, n = (r[k] for k in ('nx', 'ny', 'step_s', 'steps'))
        check('mode_seconds', n*dt, 12, 1e-13)
        k = 4*rate*sum(math.sin(math.pi/(2*i))**2 for i in (nx, ny))/(.24/nx)**2
        check('mode_vs_linear_discrete', r['ratio'], math.exp(n*math.log1p(-dt*k)), 4e-8)
        if n == 2400:
            space.append(abs(r['ratio']-exact))
        if nx == 24:
            time.append(abs(r['ratio']-math.exp(-12*k)))
    for errors in (space, time):
        if len(errors) != 4 or any(a<=b for a, b in zip(errors, errors[1:])):
            raise ValueError('non-monotone refinement')
    return dict(continuum=exact, spatial_error_at_5ms=space, time_error_24x16=time)


def transport(old, new, pulses, n):
    # Recompute one recorded interval in kg per tag. Each donor distributes
    # fractional inventories directly. Reconstruct heat using its temperature.
    m = [[v[t]*.001 for t in tags] for v in old]
    heat = [sum(q)*cp*v['oil_C'] for q, v in zip(m, old)]
    p = [v['plate_C'] for v in old]
    edges = [(i,i+1) for i in range(96) if i%12<11]+[(i,i+12) for i in range(84)]
    dt = 60/n
    for step in range(n):
        depth = [sum(q)/(rho*area) for q in m]
        fourth = [v**4 for v in depth]
        new_m = [q.copy() for q in m]
        h = heat.copy()
        wall = p.copy()
        for a,b in edges:
            c = dt*.06*(p[a]-p[b])/cap
            wall[a] -= c
            wall[b] += c
            if depth[a] < depth[b]:
                a,b = b,a
            frac = dt*rho*g*(fourth[a]-fourth[b])/(12*.02*area*depth[a])
            en = heat[a]*frac
            h[a] -= en
            h[b] += en
            for k, weight in enumerate(m[a]):
                amount = frac*weight
                new_m[a][k] -= amount
                new_m[b][k] += amount
        for i in range(96):
            q = dt*area*15*(p[i]-h[i]/(cp*sum(new_m[i])))
            h[i] += q
            wall[i] += (dt*area*20*(80-p[i])-q)/cap
        m,heat,p = new_m,h,wall
    for k in range(4):
        kg,j = pulses[k]
        for i in (38,39,50,51):
            target = i + (6 if k>=2 else 0)
            m[target][1+k] += .25*kg
            heat[target] += .25*j
    for i,v in enumerate(new):
        for k,name in enumerate(tags):
            check('block_source_g', 1000*m[i][k], v[name], 1e-9)
        check('block_oil_C', heat[i]/(cp*sum(m[i])), v['oil_C'], 1e-7)
        check('block_plate_C', p[i], v['plate_C'], 1e-7)


def fields():
    rows = list(table('film'))
    ledger = list(table('film-ledger'))
    charges = list(table('receipts'))
    packets = {int(t):{} for t in range(60,10801,60)}
    for r in charges:
        packets[int(r['time_s'])][int(2*r['well']+r['source'])]=(r['kg'],r['J'])
    if (len(rows),len(ledger),len(charges)) != (181*96,181,720):
        raise ValueError('sample count')
    kg = [start_kg]+[0.]*4
    j = 0
    for minute, a in enumerate(ledger):
        t = 60*minute
        tray_ledger(a)
        if minute:
            for k in range(4):
                m,q = packets[t][k]
                kg[k+1] += m
                j += q
        check('inlet_J', a['net_J'], j, 1e-8)
        check('inlet_kg', a['net_kg'], sum(kg[1:]), 1e-12)
        block = rows[96*minute:96*(minute+1)]
        for i,r in enumerate(block):
            if (r['time_s'],r['x'],r['y'],a['time_s']) != (t,i%12,i//12,t):
                raise ValueError('index or time')
            if min(r[name] for name in tags)<0 or r['depth_mm']<=0:
                raise ValueError('invalid source or depth')
            check('cell_sources_g', sum(r[name] for name in tags), rho*area*r['depth_mm'], 1e-9)
        for key,q in zip(tags,kg):
            check('tracer_g', math.fsum(r[key] for r in block), 1000*q, 1e-8)
        check('summed_oil_J', math.fsum(r['oil_C']*cp*area*rho*r['depth_mm']*.001 for r in block),a['film_J'],1e-7)
        check('summed_plate_J', cap*math.fsum(r['plate_C'] for r in block),a['plate_J'],1e-7)
        check('summed_work_J', .5*rho*g*area*math.fsum((r['depth_mm']*.001)**2 for r in block),a['potential_J'],1e-15)
        if minute in (1,45,90,135,180):
            n=int(a['steps']-ledger[minute-1]['steps'])
            transport(rows[96*(minute-1):96*minute],block,packets[t],n)
    return block


def lift(src):
    draws=list(table('film-baste'))
    if [(r['stage'],r['bed']) for r in draws]!=[(i,k) for i in range(4) for k in range(2)]:
        raise ValueError('transfer timing')
    total = {}
    for i in range(4):
        # Patch pairs are disjoint. Both draws refer to the same pre-intervention field.
        take=[src[idx] for idx in [38,39,50,51,44,45,56,57][:4*i]]
        drawn=[.5*math.fsum(v[key] for v in take) for key in tags]
        lifted=sum(drawn)/1000
        heat=.5*math.fsum(cp*rho*area*r['depth_mm']*.001*r['oil_C'] for r in take)
        a,b=draws[2*i:2*i+2]
        tray_ledger(a)
        check_ledger(b,4*prewet,60,60,4*prewet*g*.00015/2,4)
        check('transfer_kg',b['net_kg'],lifted,1e-13)
        check('transfer_heat_J',b['net_J'],heat,1e-9)
        check('pair_heat_J',a['film_J']+a['plate_J']-a['bath_J']+b['film_J']+b['plate_J'],
              (start_kg*cp+96*cap)*70+(4*prewet*cp+4*cap)*60+draws[0]['net_J'],1e-6)
        for k,name in enumerate(tags):
            check('withdrawn_source_g',b[name],draws[1][name]+drawn[k],1e-10)
            check('reserve_source_g',a[name],draws[0][name]-drawn[k],1e-10)
        if i in (1,2):
            total['after_draw_'+str(i)] = dict(g=1000*lifted,J=heat,sources_g=drawn,external_work_J=a['work_J'],
                                              oil_C=b['film_J']/(cp*b['kg']))
        work=a['load_J']-draws[0]['load_J']+b['load_J']+b['net_kg']*g*.06
        for row in (a,b):
            check('signed_work_J',row['work_J'],work,1e-14)
    total['oil_after_30s_C']=draws[7]['film_J']/(cp*draws[7]['kg'])
    return total


def study():
    out={}
    for r in table('film-cases',('id',)):
        tray_ledger(r)
        if r['time_s']==10800:
            out[r['id']] = dict(cross_g=r['opposite_g'],unmixed_index_g=r['distinction_g'],
                peak_mm=r['peak_mm'],plate_span_K=r['max_plate_C']-r['min_plate_C'],
                oil_C=r['film_J']/(cp*r['kg']),from_plate_J=r['exchange_J'],catch_g=r['net_kg']*1000,
                substeps=r['steps'])
    if len(out)!=6:raise ValueError('missing film sensitivity')
    for name in ('uncoupled','local'):
        for key in ('cross_g','unmixed_index_g','peak_mm'):
            check('thermal_independence',out['main'][key],out[name][key],0)
    return out


modes = mode_checks()
results = study()
lift_result = lift(fields())
visc={}
for r in table('film-viscosity',('case',)):
    mass0=.0002*96*area*rho
    check_ledger(r,mass0,60,80,mass0*g*.0002/2,96)
    visc[r['case']]=[r['rms_mm'],r['mean_C']]
if len(visc)!=3:raise ValueError('missing viscosity case')
with (folder/'film-audit.json').open('x') as f:
    print(json.dumps(dict(role='DERIVED',trays=results,transfer=lift_result,
                   modes=modes,viscosity_rms_mm_and_mean_C=visc,peak_abs=obs,
                   blocks_replayed_at_minutes=[1,45,90,135,180]),indent=2,sort_keys=True,allow_nan=False),file=f)
