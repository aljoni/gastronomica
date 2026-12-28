"""Audit CompactionContact and solve a continuous reference using independent state variables."""
from collections import defaultdict
import csv
import json
import math
from pathlib import Path
import sys

MASS, FAT, CP = .020, .020*.811, .179*4180 + .811*2010 + .009*2030 + .001*1590
VOL, OIL, CAP = MASS/920, MASS/920*900, 1200
AREA = VOL/.001
TRANS = 61960*FAT
T0, LOAD, H = 30.,1000.,100000.


def require(ok, msg):
    if not ok:
        raise ArithmeticError(msg)


def phase(t):
    if not T0 <= t <= 90:
        raise ArithmeticError('heating only')
    if t <= 35:
        u = (t-30)/5
        return FAT*(.0271 - u*.0248), TRANS*.0109*u
    if t <= 40:
        u = (t-35)/5
        return FAT*.0023*(1-u), TRANS*(.0109+.0001*u)
    return 0., TRANS*.011


def temperature(q, out, carried):
    # Absolute on the 0 C liquid datum, apart from the constant initial
    # solid deficit, which cancels. Rebuild from total heat and export.
    cap = MASS*CP - 2010*out
    u = MASS*CP*T0+q-carried
    if u <= 35*cap+TRANS*.0109:
        return (u+6*TRANS*.0109)/(cap+TRANS*.0109/5)
    if u <= 40*cap+TRANS*.011:
        return (u-TRANS*(.0109-7*.0001))/(cap+TRANS*.0001/5)
    return (u-TRANS*.011)/cap


def exact_cold(t, a, b, y):
    # Closed form before and after the first yielding event under a steady load.
    onset = -math.log1p(-y/LOAD)/(H*a) if b and y < LOAD else math.inf
    if t <= onset:
        stress = -LOAD*math.expm1(-H*a*t)
        return stress/H, 0.
    u = t-onset
    k = H*(a+b)
    final = (a*LOAD+b*y)/(a+b)
    e = y/H+a*((LOAD-final)*u+(y-final)*math.expm1(-k*u)/k)
    return e, e-(final+(y-final)*math.exp(-k*u))/H


def rk4(row, per_second):
    # Integrate pressure-bearing skeleton, oil volume displacement,
    # plate heat and exported sensible energy, all on the original volume.
    def rhs(state):
        s,m,q,j = state
        e = m/OIL
        temp = temperature(q,m,j)
        de = row['drain_per_Pa_s']*(LOAD-s)
        dz = row['plastic_per_Pa_s']*math.exp((temp-T0)*row['slope_K_inv'])*max(s-row['yield_Pa'],0)
        hA = AREA*row['h_W_m2K']*(1 if row['fixed_UA'] else 1-e)
        return (H*(de-dz),OIL*de,hA*(row['initial_plate_C']-q/CAP-temp),2010*temp*OIL*de)
    def add(state,k,dt):
        return tuple(v+dt*r for v,r in zip(state,k))
    state = (0.,0.,0.,0.)
    dt = 1/per_second
    for _ in range(300*per_second):
        a = rhs(state)
        b = rhs(add(state,a,.5*dt))
        c = rhs(add(state,b,.5*dt))
        d = rhs(add(state,c,dt))
        state = add(state,[u+2*v+2*w+x for u,v,w,x in zip(a,b,c,d)],dt/6)
    s,m,q,j = state
    return [temperature(q,m,j),1000*m,LOAD-s]


def check(folder):
    rows = defaultdict(list)
    with (folder/'butter-iv.csv').open() as f:
        for r in csv.DictReader(f):
            name = r.pop('id')
            fixed = r.pop('fixed_UA')
            require(fixed in ('false','true'),'fixed conductance')
            values = {k:float(v) for k,v in r.items()}
            require(all(map(math.isfinite,values.values())),'finite ledger')
            rows[name].append(dict(values,fixed_UA=fixed=='true'))
    require(len(rows)==16,'case count')
    peak = defaultdict(float)
    def compare(tag,delta,threshold):
        peak[tag] = max(peak[tag],abs(delta))
        require(abs(delta)<threshold,(tag,delta))
    for name,history in rows.items():
        require([r['t_s'] for r in history]==list(range(0,301,15)), 'clock')
        last = history[0]
        for r in history:
            t,plate,e,z,m = [r[k] for k in ('pad_C','plate_C','strain','plastic_strain','caught_kg')]
            require(last['pad_C']<=t<=plate<=last['plate_C'] and m>=last['caught_kg'],
                    'bounds')
            require(0<=z<=e<=.02,'strain')
            crystal,latent = phase(t)
            compare('crystal_kg',crystal-r['crystal_kg'],1e-15)
            compare('trapped_kg',FAT-crystal-.15*OIL-r['trapped_kg'],1e-15)
            compare('mobile_kg',OIL*(.15-e)-r['connected_kg'],1e-15)
            compare('swept_kg',OIL*e-m,1e-15)
            compare('fat_kg',crystal+r['trapped_kg']+r['connected_kg']+m-FAT,1e-15)
            compare('area_m2',AREA*(1-e)-r['contact_m2'],1e-15)
            compare('conductance_W_K',AREA*r['h_W_m2K']*(1 if r['fixed_UA'] else 1-e)-r['G_W_K'],1e-15)
            compare('pressure_Pa',LOAD-H*(e-z)-r['pressure_Pa'],1e-10)
            for mech in ('hydraulic_J','plastic_J'):
                require(r[mech]>=last[mech],'dissipation')
            compare('load_J',LOAD*VOL*e-r['load_J'],1e-14)
            compare('elastic_J',.5*H*VOL*(e-z)**2-r['elastic_J'],1e-14)
            compare('work_J',LOAD*VOL*e-.5*H*VOL*(e-z)**2-r['hydraulic_J']-r['plastic_J'],1e-14)
            pad = CP*MASS*(t-T0)+latent-2010*m*t
            q = CAP*(r['initial_plate_C']-plate)
            compare('temperature_K',temperature(q,m,r['carried_J'])-t,1e-8)
            compare('donor_J',pad-r['pad_delta_J'],1e-8)
            compare('energy_J',pad+r['carried_J']-q,1e-7)
            dc = r['carried_J']-last['carried_J']
            dm = (m-last['caught_kg'])*2010
            require(dm*last['pad_C']-1e-10<=dc<=dm*t+1e-10,'discharge heat')
            if name in ('cold','elastic-cold'):
                ref = exact_cold(r['t_s'],r['drain_per_Pa_s'],r['plastic_per_Pa_s'],r['yield_Pa'])
                compare('isothermal_strain',e-ref[0],1e-8)
                compare('isothermal_plastic',z-ref[1],1e-8)
            last=r
    require(rows['full-resistance']==rows['half-inactive'],'series vs area')
    require([r['strain'] for r in rows['cold']]==[r['strain'] for r in rows['uniform-fluidity']],
            'thermal decoupling')
    base=rows['moving-0.125'][0]
    reference = rk4(base,128)
    other = rk4(base,64)
    delta = [abs(u-v) for u,v in zip(reference,other)]
    require(all(v < limit for v,limit in zip(delta,[1e-6,1e-8,1e-4])),'reference refinement')
    errors=[]
    for dt in (1.,.5,.25,.125,.0625):
        y=rows['moving-'+str(dt)][-1]
        err=[abs(x-target) for x,target in zip([y['pad_C'],1000*y['caught_kg'],y['pressure_Pa']],reference)]
        if errors:
            require(all(e<prev for e,prev in zip(err,errors[-1])),'refinement')
        errors.append(err)
    ends={name:{k:h[-1][k] for k in ['pad_C','plate_C','strain','plastic_strain','pressure_Pa','caught_kg',
                                      'crystal_kg','load_J','hydraulic_J','plastic_J','elastic_J','carried_J']}
          for name,h in rows.items()}
    return dict(schema='contact-audit/1',role='DERIVED',rows=sum(map(len,rows.values())),
                end=ends,max_abs=peak,reference_order=['pad_C','collected_g','pressure_Pa'],
                rk4_128_per_s=reference,rk4_64_128_abs=delta,dt_s=[1,.5,.25,.125,.0625],abs_errors=errors,
                limits='Uniform compressed pad, known connected supply, trial yield and heating path only.')


if __name__=='__main__':
    root = Path(sys.argv[1])
    report = check(root)
    with (root/'butter-iv.json').open('x') as out:
        print(json.dumps(report,indent=2,sort_keys=True,allow_nan=False),file=out)
