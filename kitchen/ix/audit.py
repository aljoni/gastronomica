"""Independent checks on the generated chamber records, including the immutable VIII limit."""
import csv
import math
from collections import defaultdict
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1]/'viii'))
from phase_probe import flash, psat, gas_u, RA, RV

dest = Path(sys.argv[1])
def require(test, name):
    if not test:
        raise AssertionError(name)

def rows(name):
    with (dest/(name+'.csv')).open(encoding='utf8',newline='') as f:
        return list(csv.DictReader(f))

def numbers(r):
    z={k:float(x) for k,x in r.items() if k not in ('case','phase')}
    require(all(math.isfinite(x) for x in z.values()), 'finite '+str(r))
    return z

errors=defaultdict(float)
def small(name,x,tol):
    require(abs(x)<tol,name+' '+repr(x))
    errors[name]=max(errors[name],abs(x))

runs=rows('summary')
require(len(runs)==69 and not rows('limits'),'run count or unexpected limit')
summary={x['case']:numbers(x) for x in runs[:17]}
require(len(summary)==17,'detailed arms')
traces=defaultdict(list)
for x in rows('trace'):
    traces[x['case']].append(numbers(x))
require(set(traces)==set(summary),'trace coverage')
for name,series in traces.items():
    law=summary[name]
    a,b=law['lower_kg'],law['upper_kg']
    c=law['wall_JK']
    s=series[0]
    require(len(series)==201 and s['ms']==0,'frame count')
    for j,r in enumerate(series):
        t=r['gas_C']+273.15
        ma,v,l=r['air_kg'],r['vapor_kg'],r['liquid_kg']
        V=r['volume_m3']
        require(min(ma,v,l,r['base_m'],r['gap_m'],r['port_m2'],r['contact_N'],r['floor_N'])>=0 and V>0,'negative state')
        small('clock_ms',r['ms']-j*(6 if name=='cold_hot' else .05),1e-9)
        small('pressure_Pa',(ma*RA+v*RV)*t/V-r['pressure_Pa'],1e-6)
        small('saturation',v*RV*t/(V*psat(t))-r['saturation'],1e-10)
        small('volume_m3',s['volume_m3']+r['area_m2']*(r['gap_m']-s['gap_m'])-V,1e-17)
        small('air_kg',ma+r['air_out_kg']-r['air_in_kg']-s['air_kg'],1e-16)
        small('water_kg',v+l+r['vapor_out_kg']-s['vapor_kg']-s['liquid_kg'],1e-16)
        small('phase_kg',r['condensed_kg']-r['evaporated_kg']-l+s['liquid_kg'],1e-16)
        fluid=gas_u(t,ma,v)+4180*l*r['gas_C']
        small('internal_J',fluid-r['fluid_J'],1e-10)
        small('gas_exchange_J',fluid-s['fluid_J']-r['heat_J']-r['enthalpy_J']+r['gauge_work_J']+r['ambient_J'],1e-8)
        small('wall_J',c*(r['wall_C']-s['wall_C'])-r['external_J']+r['heat_J'],1e-8)
        small('ambient_J',101325*(V-s['volume_m3'])-r['ambient_J'],1e-10)
        u,w=r['base_ms'],r['upper_ms']
        ke=.5*(a*u*u+b*w*w)
        dx=r['gap_m']-s['gap_m']
        mask=int(r['mask'])
        require(mask in (0,1,2,3) and int(bool(mask&1))+int(bool(mask&2))==r['failed'],'failure count')
        k=(0 if mask&1 else .03/.01)+(0 if mask&2 else .05/.015)
        potential=9.80665*((a+b)*r['base_m']+b*dx)
        elastic=.5*k*15000*(law['face_m2']/2)*dx*dx
        small('kinetic_J',ke-r['kinetic_J'],1e-12)
        small('elastic_J',elastic-r['elastic_J'],1e-12)
        small('gravity_J',potential+s['gravity_J']-r['gravity_J'],1e-12)
        small('mechanical_J',ke+potential+elastic+r['implicit_J']+r['impact_J']+r['fracture_J']-r['gauge_work_J'],1e-9)
        small('impulse_Ns',a*u+b*w+(a+b)*9.80665*r['ms']*.001-r['floor_Ns']-r['fixture_Ns'],1e-11)
        small('floor_J',r['floor_N']*r['base_m'],1e-12)
        small('contact_J',r['contact_N']*r['gap_m'],1e-12)
        if j:
            require((int(series[j-1]['mask']) & mask)==int(series[j-1]['mask']),'damage reverted')
            if name in ('flash','equilibrium'):
                require(r['saturation']<=1+1e-10,'equilibrium supersaturation')
                if l>1e-16:
                    small('saturated',r['saturation']-1,1e-10)
    small('end_pressure_Pa',series[-1]['gauge_Pa']-law['gauge_Pa'],1e-8)

s=traces['isolated'][0]
ratio,dm,t,p=flash(s['gas_C']+273.15,s['air_kg'],s['vapor_kg'],s['volume_m3'])
flash_end=traces['flash'][-1]
small('VIII_flash_kg',dm-flash_end['liquid_kg'],1e-15)
small('VIII_flash_K',t-273.15-flash_end['gas_C'],1e-8)
small('VIII_flash_Pa',p+s['gauge_Pa']-flash_end['gauge_Pa'],1e-6)
require(s['gauge_Pa']<0<flash_end['gauge_Pa'] and ratio>2.67,'VIII sign challenge')
require(traces['unchanged'][-1]['liquid_kg']==0 and traces['isolated'][-1]['gauge_Pa']>0,'rate limits')
require(max(r['liquid_kg'] for r in traces['cold_hot'])>9e-6 and traces['cold_hot'][-1]['liquid_kg']==0,'cycle')
require(len(rows('doors'))==42 and all(x['status']=='ok' for x in rows('doors')),'sampling mesh')
with (Path(__file__).resolve().parents[1]/'viii/reference/pairs.csv').open() as f:
    expected={(float(x['s']),x['rings'],x['cells'],x['hz']):x for x in csv.DictReader(f)}
for r in rows('doors'):
    old=expected[float(r['age_s']),r['rings'],r['cells'],r['hz']]
    col='initial_A_mm' if r['arm']=='closed' else 'initial_B_mm'
    small('VIII_depth_mm',float(r['depth_mm'])-float(old[col]),1e-8)

for label in ('finite_wall_K','isentropic_Pa'):
    e=[float(i['error']) for i in rows('bench') if i['test']==label]
    require(len(e)==7 and all(.47<a/b<.53 for a,b in zip(e[1:],e)),label)
impacts=rows('impact')
require(len(impacts)==8 and float(impacts[3]['gap_m'])==0<float(impacts[7]['gap_m']),'reopening')
for r in impacts:
    small('impact_J',float(r['error_J']),1e-10)
for r in rows('failures'):
    require(float(r['prior_N'])<=float(r['limit_N'])<float(r['demand_N']),'rupture bracket')
require(len(rows('timing'))==32,'split tests')
require(rows('direct')==rows('restarted') and len(rows('direct'))==12,'restart')
with (dest/'controls.csv').open('x',newline='') as f:
    candidates=rows('trace')
    out=csv.DictWriter(f,fieldnames=list(candidates[0]),lineterminator='\n')
    out.writeheader()
    for r in candidates:
        ms=round(float(r['ms']),7)
        if ms in ((0,300,600,900,1200) if r['case']=='cold_hot' else (0,1,5,10)):
            out.writerow(r)
report=['PASS 69 experiments, 3417 frames, 42 grid launches, 6 fresh-process continuations.',
        'Maximum independent absolute discrepancies over recorded frames']
report.extend(f'{k} {v:.7g}' for k,v in sorted(errors.items()))
for key in ['max_error_J','max_air_kg','max_water_kg','max_error_Ns','peak_split_Pa']:
    report.append('Internal check on every step '+key+' '+format(max(float(r[key]) for r in runs),'.7g'))
(dest/'audit.txt').write_text('\n'.join(report)+'\n')
print(report[0])
