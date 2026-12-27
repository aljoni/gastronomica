"""Rebuild histories, ledgers and the last-step aperture rule from exported state."""
import argparse
import csv
import math
from collections import defaultdict
from pathlib import Path
from math import fsum, pi

HERE = Path(__file__).resolve().parent
VII = HERE.parent/'vii/reference'
DT = 1e-5
G = 9.80665
TEXT = {'case','variant','arm','unit','test','reason'}
STEPS = [0.01/(250*2**i) for i in range(11)]


def check(test, what):
    if not test:
        raise ValueError(what)


def read(p, name):
    with (p/(name+'.csv')).open(encoding='utf8', newline='') as stream:
        reader = csv.DictReader(stream, strict=True)
        for row in reader:
            check(None not in row and None not in row.values(), name+' malformed')
            for k, v in row.items():
                if k in TEXT or (k=='min_gas_C' and not v and float(row['slits'])==0):
                    continue
                if k in ('exact_height','height_error') and not v and row['case']=='stiffer':
                    continue
                row[k] = float(v)
                check(math.isfinite(row[k]), name+' '+k)
            yield row


def fmt(v):
    return format(v,'.12g') if type(v)==float else v


def write(p, name, header, data):
    with (p/(name+'.csv')).open('w',encoding='utf8',newline='') as stream:
        out = csv.writer(stream,lineterminator='\n')
        out.writerow(header.split())
        for values in data:
            out.writerow([fmt(v) for v in values])


def group(rows, *keys):
    out = defaultdict(list)
    for r in rows:
        out[tuple(r[k] for k in keys)].append(r)
    return out


def primary(r):
    return (r['arm'],r['s'],r['rings'],r['cells'],r['hz']) == ('closed',1200,4,16,4)


def reference(p, runs, old, cases):
    # VII's published CSVs round to 12 significant digits. Match the selected
    # strings byte for byte, including the full original coarse time-step sweep.
    with (VII/'events.csv').open(encoding='utf8',newline='') as f:
        events = {r['variant']:r for r in csv.DictReader(f)}
    names = ['dt40','dt20','nominal','dt5','dt2p5']
    for r in old+[cases['adiabatic']]:
        if r['dt_s'] not in STEPS[:5]:
            continue
        name = r['variant'].removeprefix('vii_')
        if name=='nominal':
            name = names[STEPS.index(r['dt_s'])]
        if name=='adiabatic':
            name = 'insulated'
        ref = events[name]
        for k, v in [('first_failure_ms',1000*r['first_break_s']),('first_over_rim_ms',1000*r['first_cross_s']),
                     ('top_mm',1000*r['top_m']),('breaks',r['broken']),('K_J',r['kinetic_J']),
                     ('W_J',r['work_J']),('Q_J',r['heat_J'])]:
            check(ref[k]==fmt(v), 'VII '+name+' '+k+' '+str(fmt(v))+' vs '+ref[k])
    table = defaultdict(dict)
    for r in runs:
        if r['variant']=='coupled' and r['dt_s']==DT:
            table[r['s'],r['rings'],r['cells'],r['hz']][r['arm']] = r
    with (VII/'pairs.csv').open(encoding='utf8',newline='') as f:
        before = {tuple(float(r[k]) for k in ('s','rings','cells','hz')):r for r in csv.DictReader(f)}
    check(set(table)==set(before) and len(table)==41,'Thermal grid inventory')
    paired = []
    for key, pair in sorted(table.items()):
        a,b = pair['closed'],pair['opened']
        for label,r in [('control_mm',a),('pulse_mm',b)]:
            check(fmt(1000*r['before_m'])==before[key][label], 'Changed thermal control '+str(key))
        if key[0]<=480:
            check(all(a[k]==b[k] for k in a if k!='arm'),'Unexpected preintervention difference')
        paired.append([*key,a['before_m']*1000,b['before_m']*1000,1000*(b['before_m']-a['before_m']),
            a['mean_m']*1000,b['mean_m']*1000,1000*(b['mean_m']-a['mean_m']),a['bonds'],b['bonds'],
            a['broken'],b['broken'],a['work_J'],b['work_J'],a['slits'],b['slits']])
    write(p,'pairs','s rings cells hz initial_A_mm initial_B_mm initial_B_minus_A_mm mean_A_mm mean_B_mm '
        'B_minus_A_mm bonds_A bonds_B broken_A broken_B work_A_J work_B_J slits_A slits_B',paired)


def failure_order(p, old, runs):
    joints = group(read(p,'fractures'),'variant','dt_s')
    endpoints = {(r['variant'],r['dt_s']):r for r in old+[q for q in runs if primary(q)]}
    check(set(joints)==set(endpoints) and len(joints)==40,'Rupture inventory')
    out = []
    for key, edges in joints.items():
        run = endpoints[key]
        failed = [e for e in edges if e['broken']]
        check(len(edges)==12 and {e['id'] for e in edges}==set(range(12)),'Missing pair')
        check(len(failed)==run['broken'],'Break count')
        check(abs(fsum(e['fracture_J'] for e in edges)-run['fracture_J'])<1e-11,'Stored energy at rupture')
        check(min((e['time_s'] for e in failed),default=-1)==run['first_break_s'],'First failure')
        for e in edges:
            check(e['prior_Pa']<=e['limit_Pa'] and (e['peak_Pa']>e['limit_Pa'])==bool(e['broken']),'Stress test')
            check(e['step']*e['dt_s']==e['time_s'] and e['time_s']<=.01,'Event clock')
        if key[0] not in ('vii_nominal','coupled'):
            continue
        by_step = group(failed,'step')
        order = '>'.join('+'.join(str(int(e['id'])) for e in by_step[s]) for s in sorted(by_step))
        note = {int(e['id']):e for e in edges}
        out.append([key[0],key[1]*1e6,len(failed),order,run['mean_m']*1000,run['top_m']*1000,
            run['kinetic_J'],run['implicit_J'],run['quadrature_J'],run['heat_J'],run['first_cross_s']*1000,
            run['first_loss_s']*1000 if key[0]=='coupled' else '',
            *[note[j]['time_s']*1000 if note[j]['broken'] else '' for j in range(12)],
            note[4]['peak_Pa'],note[0]['peak_Pa']])
    check(len(out)==22 and all((name,dt) in joints for name in ('vii_nominal','coupled') for dt in STEPS),'Refinement')
    write(p,'order','variant dt_us broken order mean_mm peak_mm kinetic_J implicit_J quadrature_J heat_J crossing_ms first_loss_ms '
        +' '.join('bond_'+str(i)+'_ms' for i in range(12))+' bond_4_peak_Pa bond_0_peak_Pa',out)
    return joints


def frames(p, cases, old, joints):
    bodies, gas, links = [group(read(p,name),'variant','ms') for name in ('geometry','pockets','bridges')]
    check(len(bodies)==71 and len(gas)==len(links)==68,'Frame inventory')
    paths = group(read(p,'trace'),'variant')
    launch = bodies['coupled',0]
    for (name,ms), pieces in bodies.items():
        check(len(pieces)==14 and all(x['id']==i for i,x in enumerate(pieces)),'Piece order')
        for x,y in zip(pieces,launch):
            check(all(x[k]==y[k] for k in ['m_kg','ring','low_m','high_m','inner_m','outer_m']),'Changed launch')
            check(x['low_m']+x['shift_m']>=-1e-11 and x['base_N']>=0,'Floor')
        top = [x['high_m']+x['shift_m'] for x in pieces]
        low = [x['low_m']+x['shift_m'] for x in pieces]
        area = [(x['outer_m']**2-x['inner_m']**2)/.032**2 for x in pieces]
        roofs = {int(x['ring']):i for i,x in enumerate(pieces)}
        mean = fsum(area[i]*top[i] for i in roofs.values())
        base = fsum(a*lo for a,lo,x in zip(area,low,pieces) if not x['low_m'])
        kinetic = fsum(.5*x['m_kg']*x['v_ms']**2 for x in pieces)
        past = name.startswith('vii_')
        r = next(x for x in old if x['variant']==name and x['dt_s']==DT) if past else paths[name,][int(ms)*100]
        for key,value in [('top_m',max(top)),('mean_m',mean),('base_m',base),('kinetic_J',kinetic)]:
            check(abs(r[key]-value)<1e-10,'Piece reconstruction '+key)
        if past:
            continue
        law = cases[name]
        edges = links[name,ms]
        pockets = gas[name,ms]
        check(len(edges)==12 and len(pockets)==10,'Missing frame')
        check(sum(b['broken'] for b in edges)==r['broken'],'Broken count')
        energy = kinetic+fsum(G*x['m_kg']*x['shift_m'] for x in pieces)
        for b in edges:
            dx = pieces[int(b['right'])]['shift_m']-pieces[int(b['left'])]['shift_m']
            force = 0 if b['broken'] else b['stiffness_Nm']*dx
            check(abs(b['force_N']-force)<1e-10,'Spring force')
            energy += .5*dx*force
        # Backward Euler end velocities give the exact transport-stage geometry.
        prev_top = [z-DT*x['v_ms'] for z,x in zip(top,pieces)]
        prev_low = [z-DT*x['v_ms'] for z,x in zip(low,pieces)]
        for c in pockets:
            lo,hi = int(c['lower']),int(c['upper'])
            gap = low[hi]-top[lo]
            check(gap>=-1e-11 and c['contact_N']>=0 and abs(c['contact_N']*gap)<1e-8,'Slit contact')
            vol = c['dead_m3']+c['area_m2']*max(gap,0)
            pres = (287.05*c['air_kg']+461.5*c['vapor_kg'])*(273.15+c['gas_C'])/vol
            check(abs(pres-c['pressure_Pa'])<1e-5,'Independent pressure')
            if not ms:
                continue
            ring = int(pieces[hi]['ring'])
            gap = prev_low[hi]-prev_top[lo]
            critical = law['threshold_m']
            exposed = 0
            broken = False
            for side in (ring-1,ring+1):
                if side<0:
                    continue
                limit = prev_top[roofs[side]] if side in roofs else .030
                if gap>critical:
                    exposed = max(exposed,(prev_low[hi]-max(limit,prev_top[lo])-critical)/gap)
                flank = [b for b in joints[name,DT] if any(hi<=int(b[k])<=roofs[ring] for k in ('left','right'))
                         and side in (pieces[int(b['left'])]['ring'],pieces[int(b['right'])]['ring'])]
                if flank and all(b['broken'] and b['step']<ms*100 for b in flank):
                    broken = True
            leak = max(exposed,(gap-critical)/gap if law['allow_damage'] and broken and gap>critical else 0)
            if not law['geometric_gate']:
                leak = 1
            check(abs(exposed-c['exposed'])<1e-9 and broken==bool(c['damage']) and abs(leak-c['gate'])<1e-9,
                  'Transport-stage aperture '+name+' '+str(ms))
        if ms==10:
            def internal(c):
                t = c['gas_C']
                return c['air_kg']*(1006*t-287.05*(t+273.15))+c['vapor_kg']*(2674400+1735*(t-100)-461.5*(t+273.15))
            for field, value in [('mechanical_J',energy),('momentum_Ns',fsum(x['m_kg']*x['v_ms'] for x in pieces)),
                ('gas_delta_J',fsum(internal(x)-internal(y) for x,y in zip(pockets,gas[name,0]))),
                ('wall_delta_J',fsum((x['wall_C']-y['wall_C'])*x['capacity_JK'] for x,y in zip(pockets,gas[name,0])))]:
                check(abs(law[field]-value)<1e-9,'Reconstructed '+field)
    for name,law in cases.items():
        rows = paths[name,]
        check(len(rows)==1001 and all(r['step']==k and r['time_s']==DT*k for k,r in enumerate(rows)),'Trace clock')
        for x,y in zip(rows,rows[1:]):
            check(all(x[k]<=y[k] for k in ('broken','damage','escaped_kg','intake_kg')),'Irreversibility')
        for k in ('broken','kinetic_J','heat_J','mean_m','work_J'):
            check(rows[-1][k]==law[k],'Trace endpoint')
        check(abs(fsum(r['base_N']*DT for r in rows)-law['support_Ns'])<1e-10,'Integrated floor load')
        for k,t in [('broken','first_break_s'),('escaped_kg','first_loss_s'),('damage','first_damage_s'),('gate','first_gate_s')]:
            check(next((r['time_s'] for r in rows if r[k]>0),-1)==law[t],'Event '+t)


def audit(p):
    radial = group(read(p,'radial'),'case')
    check(set(radial)=={('fixed',),('compliant',),('stiffer',)},'Cylinder arms')
    for key, series in radial.items():
        check([r['dt'] for r in series]==[2.**(-k) for k in range(4,11)],'Cylinder refinement')
        for r in series:
            volume = r['height']*r['radius']**2
            work = r['pressure_ratio']*(1-volume**(1-r['gamma']))/(r['gamma']-1)-(volume-1)
            check(abs(r['volume']-volume)<1e-12 and abs(r['pressure']*volume**r['gamma']-r['pressure_ratio'])<1e-12,
                  'Cylinder isentrope')
            check(abs(r['kinetic']+r['elastic']-work)<.1*r['dt']**2 and
                  abs(r['axial_work']+r['radial_work']-work)<.1*r['dt']**2,'Cylinder work')
    final = radial['compliant',][-1]
    check(abs(final['height']-1.1)<2e-9 and abs(final['radial_work']-.01)<2e-9 and
          abs(final['axial_work']-.005)<2e-9,'Compliant chamber')
    check(abs(radial['fixed',][-1]['height']-1.222281919263012)<3e-9,'Fixed chamber')
    bench = list(read(p,'bench'))
    check(len(bench)==104 and all(abs(r['measured']-r['target'])<=r['tolerance'] for r in bench),'Benchmark')
    old = list(read(p,'vii'))
    runs = list(read(p,'runs'))
    cases = {r['variant']:r for r in runs if primary(r) and r['dt_s']==DT}
    check(len(runs)==108 and len(old)==13 and len(cases)==17,'Release inventory')
    reference(p,runs,old,cases)
    joints = failure_order(p,old,runs)
    frames(p,cases,old,joints)
    maxima = defaultdict(float)
    for r in runs:
        losses = r['fracture_J']+r['impact_J']+r['implicit_J']
        tests = {
            'air_kg': (r['air_kg']-r['start_air_kg']-r['in_air_kg'],1e-13),
            'vapor_kg': (r['vapor_kg']-r['start_vapor_kg']-r['in_vapor_kg'],1e-13),
            'air_flow_kg': (r['intake_kg']-r['escaped_air_kg']-r['in_air_kg'],1e-13),
            'vapor_flow_kg': (r['escaped_vapor_kg']+r['in_vapor_kg'],1e-13),
            'mechanical_J': (r['mechanical_J']+losses-r['work_J'],1e-7),
            'wall_J': (r['wall_delta_J']+r['heat_J'],1e-7),
            'gas_J': (r['gas_delta_J']+r['work_J']+r['ambient_J']+r['quadrature_J']-r['heat_J']-r['enthalpy_J'],1e-7),
            'combined_J': (r['gas_delta_J']+r['wall_delta_J']+r['ambient_J']+r['quadrature_J']+
                           r['mechanical_J']+losses-r['enthalpy_J'],1e-7),
            'momentum_Ns': (r['momentum_Ns']-r['external_Ns'],1e-9),
            'support_Ns': (r['momentum_Ns']-r['support_Ns']+.01*G*r['mass_kg'],1e-9),
            'mean_m': (r['mean_m']-r['before_m']-r['base_m']-r['gap_change_m'],1e-10),
            'balance_N': (r['balance_N'],1e-6), 'load_error_Pa': (r['load_error_Pa'],1e-3)
        }
        for name,(value,tolerance) in tests.items():
            check(abs(value)<=tolerance,name+' exceeded tolerance in '+r['variant'])
            maxima[name] = max(maxima[name],abs(value))
        if not r['vent_sinv']:
            check(not (r['intake_kg'] or r['escaped_air_kg'] or r['escaped_vapor_kg']),'Sealed mass exchange')
        if not r['h_Wm2K']:
            check(not r['heat_J'],'Heat through insulated face')
        if not r['fraction']:
            check(not r['work_J'] and not r['broken'],'Passive gas')
    limits = list(read(p,'limits'))
    check(all(r['budget']==512 and r['reason']=='Axial iteration limit' for r in limits),'Iteration limits')
    cols = ('variant first_break_s first_damage_s first_loss_s first_cross_s mean_m base_m gap_change_m top_m core_gap_m '
            'core_path broken min_gas_C wall_drop_K escaped_air_kg escaped_vapor_kg intake_kg heat_J work_J kinetic_J '
            'gas_delta_J enthalpy_J ambient_J quadrature_J implicit_J fracture_J impact_J external_Ns support_Ns '
            'gas_scale_Ns flow_scale_Ns')
    write(p,'controls',cols,([r[k] for k in cols.split()] for r in cases.values()))
    with (p/'audit.txt').open('w',encoding='utf8',newline='\n') as out:
        print(len(bench),'closed-form checks, 21 dimensionless cylinder cases,',len(old),'VII releases,',len(runs),'VIII releases, 41 matched pairs.',file=out)
        print('Matched 56 published VII event fields and 82 original thermal heights at recorded precision.',file=out)
        print('Verified 480 bond histories, 71 geometric frames, 680 pocket states and 17,017 trajectory rows.',file=out)
        for name,value in maxima.items():
            print('Peak absolute discrepancy',name,fmt(value),file=out)
        print('Peak fixed-volume split Pa',fmt(max(r['split_Pa'] for r in runs)),file=out)
        print(len(limits),'runs exceeded 512 sweeps. Peak sweeps',int(max(r['sweeps'] for r in runs)),file=out)
        print('Experimental numerical checks only. No physical validation or food safety assessment.',file=out)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory',type=Path)
    audit(parser.parse_args().directory.resolve())
