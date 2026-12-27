"""Independent reconstruction of budgets, pressure inventory and resolved observables."""
from pathlib import Path
import math, csv, sys
from collections import defaultdict
from math import fsum, log, pi

p=Path(sys.argv[1])
def check(value,reason):
    if not value:
        raise ValueError(reason)

def read(name):
    with (p/(name+'.csv')).open(encoding='utf8',newline='') as f:
        for row in csv.DictReader(f,strict=True):
            for k,v in row.items():
                if k not in ('arm','variant','reason','test','unit'):
                    row[k]=float(v)
                    check(math.isfinite(row[k]),k)
            yield row

def output(name,header,rows):
    with (p/name).open('w',encoding='utf8',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow(header.split())
        for row in rows:
            w.writerow([format(v,'.12g') if type(v)==float else v for v in row])

bench=list(read('bench'))
check(all(abs(r['measured']-r['target'])<=r['tolerance'] for r in bench) and len(bench)==80,'benchmark')
runs=list(read('runs'))
check(len(runs)==928 and len({(r['arm'],r['s'],r['ms'],r['variant'],r['rings'],r['cells'],r['hz']) for r in runs})==928,'inventory')
for r in runs:
    check(abs(r['pressure_J']-r['mechanical_J']-r['implicit_J']-r['fracture_J']-r['contact_J'])<1e-7,'mechanical work')
    check(abs(r['heat_J']+r['flow_J']-r['gas_delta_J']-r['pressure_J']-r['atmosphere_J']-r['quadrature_J'])<1e-7,'gas energy')
    check(abs(r['momentum_Ns']-r['impulse_Ns'])<1e-9 and r['balance_N']<=1e-6,'impulse')
    check(abs(r['air_error_kg'])+abs(r['vapor_error_kg'])<1e-13,'species')
    check(r['load_record_Pa']<.01,'traction stage mismatch')
paths=defaultdict(list)
for r in read('paths'):
    paths[r['variant']].append(r)
check(len(paths)==13,'paths')
for name,rows in paths.items():
    check(rows[0]['step']==0 and abs(rows[-1]['s']-.01)<1e-11,'time')
    for a,b in zip(rows,rows[1:]):
        check(a['s']<b['s'] and a['broken']<=b['broken'],'irreversible')
launch=[r for r in read('alternatives/sections') if r['ms']==0]
t={(r['ring'],r['cell']):r['temp_C']+273.15 for r in launch}
check(len(t)==64,'launch')
values=[]
for r in read('alternatives/chambers'):
    if r['ms']!=0:continue
    a=r['air_kg'];v=r['vapor_kg'];temp=t[r['ring'],r['cell']]
    pressure=r['pressure_Pa'];ratio=pressure/101325
    nR=a*287.05+v*461.5
    gamma=1+nR/(a*(1006-287.05)+v*(1735-461.5))
    V=nR*temp/pressure
    iso=nR*temp*(log(ratio)+1/ratio-1)
    ad=nR*temp*(1-ratio**((1-gamma)/gamma))/(gamma-1)-101325*V*(ratio**(1/gamma)-1)
    values.append([r['ring'],r['cell'],pressure,V,gamma,iso,ad])
output('availability.csv','ring cell pressure_Pa V_m3 gamma isothermal_J insulated_J',values)
iso=fsum(a[-2] for a in values)
adi=fsum(a[-1] for a in values)
check(abs(fsum(a[3] for a in values)-paths['nominal'][0]['volume_m3'])<1e-12,'inventory volume')
for name,cap in [('isolated',iso),('insulated',adi)]:
    check(all(r['gauge_J']+r['quadrature_J']<=cap+1e-8 for r in paths[name]),'gas availability')
check(all(abs(r['bath_J'])<=1e-9 for r in paths['insulated']),'insulation')
def crossing(rows,k):
    return next((r['s']*1000 for r in rows if r[k]>0),'')
for k,a in paths.items():
    if k in ('partial','zero'):
        continue
    target=next(z for z in read('alternatives/runs') if z['variant']==k and z['ms']==10)
    check(abs((a[-1]['base_sweep_m3']+a[-1]['gap_sweep_m3'])/(pi*.032**2)-
              (target['depth_m']-target['before_m']))<1e-10,'mean top decomposition')
output('topology.csv','variant first_central_disconnect_ms central_lift_mm base_sweep_mm gap_sweep_mm',
       ([k,next((r['s']*1000 for r in a if not r['central_to_base_bond']),''),a[-1]['central_lift_m']*1000,
         *([a[-1][key]*1000/(pi*.032**2) for key in ('base_sweep_m3','gap_sweep_m3')] if k not in ('partial','zero') else ['',''])]
        for k,a in paths.items()))
output('events.csv','variant first_failure_ms first_over_rim_ms top_mm leader_lift_mm without_floor_bond_path_g breaks peak_slip_mm K_J W_J Q_J residual_J coldest_C',
    ([k,crossing(a,'broken'),crossing(a,'above_rim_m'),a[-1]['top_m']*1e3,a[-1]['lift_m']*1e3,
     a[-1]['unbonded_from_floor_kg']*1e3,a[-1]['broken'],max(r['max_intact_slip_m'] for r in a)*1e3,
     a[-1]['kinetic_J'],a[-1]['gauge_J'],a[-1]['bath_J'],a[-1]['gauge_J']-a[-1]['kinetic_J']-
     a[-1]['elastic_J']-a[-1]['gravity_J']-a[-1]['loss_J'],min(r['coldest_gas_C'] for r in a)] for k,a in paths.items()))
table=defaultdict(dict)
for r in runs:
    if r['ms']==10 and r['variant']=='nominal':
        table[r['s'],r['rings'],r['cells'],r['hz']][r['arm']]=r
output('pairs.csv','s rings cells hz control_mm pulse_mm original_difference_mm release_control_mm release_pulse_mm release_difference_mm control_breaks pulse_breaks',
    ([*k,c['before_m']*1e3,d['before_m']*1e3,(d['before_m']-c['before_m'])*1e3,
      c['depth_m']*1e3,d['depth_m']*1e3,(d['depth_m']-c['depth_m'])*1e3,c['broken'],d['broken']]
     for k,pair in sorted(table.items()) for c,d in [(pair['closed'],pair['opened'])]))
with (p/'audit.txt').open('w',encoding='utf8',newline='\n') as f:
    print('Bench observations',len(bench),'release rows',len(runs),'paired controls',len(table),file=f)
    print('Isolated reservoirs, unconstrained availability J',format(iso,'.12g'),format(adi,'.12g'),file=f)
    for key in ('energy_error_J','momentum_error_Ns','balance_N','air_error_kg','vapor_error_kg',
                'split_Pa','load_record_Pa','iterations'):
        print('Peak absolute',key,format(max(abs(r[key]) for r in runs),'.9g'),file=f)
    print('Failed 512-sweep interval probes',len(list(read('limits'))),file=f)
    print('No physical validation. No food safety assessment.',file=f)
