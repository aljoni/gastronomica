"""Independent references and diagnostics for the sensitivity and film studies."""
import csv
import json
import math
from pathlib import Path
import sys

root = Path(sys.argv[1])
stats = {}


def check(ok, detail):
    if not ok:
        raise ValueError(detail)


def rows(name, count):
    with (root / (name+'.csv')).open(encoding='utf-8') as f:
        table = [{k: v if k in ('path', 'series', 'reason', 'id') or not v else float(v)
                  for k, v in r.items()} for r in csv.DictReader(f)]
    check(len(table) == count, name)
    for r in table:
        check(all(math.isfinite(v) for v in r.values() if isinstance(v, float)), r)
    return table


def peak(table, key, limit):
    value = max(abs(r[key]) for r in table)
    check(value < limit, (key, value))
    return value


def at(table, **filters):
    return [r for r in table if all(r[k] == v for k, v in filters.items())]


def one(table, **filters):
    r, = at(table, **filters)
    return r


def extent(table, key):
    return [fn(r[key] for r in table) for fn in (min, max)]


def slab(t):
    """1D sensible-only limit, x=0 insulated, x=L Robin. Integrate modes for the mean."""
    bi = 200*.01/.23
    fo = .23*t/(920*2398.19*.01**2)
    columns = {'mean_C': [], 'plate_face_C': [], 'top_face_C': []}
    for i in range(80):
        low, high = math.pi*i, math.pi*(i+.5)
        for _ in range(60):
            z = (low+high)*.5
            if z*math.tan(z) > bi:
                high = z
            else:
                low = z
        coeff = 4*math.sin(z)/(2*z+math.sin(2*z))*math.exp(-z*z*fo)
        columns['mean_C'].append(coeff*math.sin(z)/z)
        columns['plate_face_C'].append(coeff*math.cos(z))
        columns['top_face_C'].append(coeff)
    return {k: 90-47*math.fsum(col) for k,col in columns.items()}


heat = rows('heat-series',177)
tr = rows('transfer-series',189)
stop = rows('stop',6)
check([r['n'] for r in stop] == [8,32,64,128,256,512], stop)
check(all(r['reason'].startswith('Face outside path at step ') for r in stop),stop)
check(stop[-1]['last_step']==3301 and stop[-1]['last_s']==.082525,stop[-1])
stats['original_512_last_s'] = stop[-1]['last_s']
stats['heat_max_J'] = peak(heat,'residual_J',1e-7)
stats['transfer_max_abs'] = {k: peak(tr,k,tol) for k,tol in (
    ('residual_kg',1e-13),('donor_residual_J',1e-7),('receiver_residual_J',1e-7),
    ('work_residual_J',1e-12),('residual_J',1e-7))}
for r in heat:
    check(r['start_C'] <= r['top_face_C'] <= r['plate_face_C'] <= 90 and 0<=r['solid_g']<=16.22,r)
for r in tr:
    check(abs(r['b']-r['K']*r['p']/(r['mu']*.25*.002**2)) < 1e-14,r)
    check(0 <= r['out_g'] <=16.22 and 30<=r['donor_C']<=90 and 30<=r['receiver_C']<=90,r)
exact = {t:slab(t) for t in (5,60,300)}
errors = {}
for n in (4,8,16,32,64,128):
    err = {}
    for t,target in exact.items():
        r=one(heat,series='liquid',n=n,t_s=t)
        check(r['transition_J']==0 and r['solid_g']==0,r)
        for k,v in target.items():
            err[k]=max(err.get(k,0.),abs(v-r[k]))
    errors[n]=err
stats['analytical_liquid_C']=exact
stats['liquid_max_absolute_error_K']=errors
check(errors[128]['mean_C'] < .01 and max(errors[128].values()) < .06,errors)
for path in ('tail40','scan43'):
    series=at(heat,series='space',path=path,t_s=300)
    diff=[one(series,n=n)['mean_C'] for n in (32,64,128)]
    check(abs(diff[2]-diff[1]) < abs(diff[1]-diff[0]) < .01,diff)
    stats[path+'_mean_C_n32_64_128']=diff
    stats[path+'_mean_C_dt_sweep_300s']=extent(at(heat,series='time',path=path,t_s=300),'mean_C')
envelope=at(heat,series='envelope',t_s=300)
eff=at(tr,series='envelope',t_s=300)
check(len(envelope)==27 and len(eff)==54,'sensitivity count')
stats['sensitivity_hypotheses_300s'] = dict(temperature_C=extent(envelope,'mean_C'),oil_g=extent(eff,'out_g'))
rstep=[one(tr,series='time',dt_s=d,t_s=300)['out_g'] for d in (.05,.025,.0125,.00625)]
check(all(abs(c-b)<abs(b-a) for a,b,c in zip(rstep,rstep[1:],rstep[2:])),rstep)
stats['oil_g_dt_halving_from_0.05s']=rstep
sim=rows('similarity',8)
trough=rows('trough',55)
sweep=at(sim,steps=16000)
check([r['n'] for r in sweep]==[40,80,160,320],'spatial sweep')
stats['profile_relative_L1']=[r['relative_L1'] for r in sweep]
check(all(0<b<a for a,b in zip(stats['profile_relative_L1'],stats['profile_relative_L1'][1:])),sweep)
for r in sim:
    rms=.04*(r['end_age_s']/r['age_s'])**.2*math.sqrt(3/11)
    check(abs(rms-r['exact_rms_m'])<1e-14,r)
check(abs(sweep[-1]['rms_m']-rms)<.000005,sweep)
stats['film_max_abs']=dict(mass_kg=peak(sim+trough,'residual_kg',1e-13),
                           mechanical_J=peak(sim+trough,'gravity_residual_J',1e-12),
                           thermal_J=peak(trough,'residual_J',1e-7))
donor=one(rows('extraction',671),id='open',time_s=300)
m=donor['collected_g']/1000
for r in trough:
    check(abs(r['mass_kg']-m)<1e-13 and abs(m*2010*r['mean_C']-r['stored_J'])<1e-7,r)
    check(abs(r['stored_J']-donor['receiver_J']-10*2010*m-r['heat_J'])<1e-7,r)
    check(abs(r['potential_J']+r['dissipated_J']-r['initial_potential_J'])<1e-12 and r['dissipated_J']>=0,r)
    check(donor['pool_C']-1e-10<=r['mean_C']<=90,r)
stats['trough_RMS_mm_10s_by_viscosity_Pa_s']={r['mu_Pa_s']:r['rms_m']*1000 for r in at(trough,n=160,t_s=10)}
print(json.dumps(stats,indent=2,sort_keys=True,allow_nan=False))
