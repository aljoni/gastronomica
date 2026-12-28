"""Independent analytical and matrix-power checks. python3 -IB butter-check.py OUTPUT"""
import csv
import json
import math
from pathlib import Path
import sys

root = Path(sys.argv[1])
peaks = {}
V, L, rho, mu = .02/920, .01, 900, .020
Vg = V*rho*1000


def check(ok, evidence):
    if not ok:
        raise ValueError(evidence)


def near(key, observed, expected, limit):
    error = abs(observed-expected)
    check(error <= limit, (key, observed, expected))
    peaks[key] = max(peaks.get(key, 0.), error)


def read(name, count):
    with (root/('butter-'+name+'.csv')).open(encoding='utf8') as f:
        data = [{k: x if k=='id' else float(x) for k,x in row.items()} for row in csv.DictReader(f)]
    check(len(data)==count, name)
    for r in data:
        check(all(k=='id' or math.isfinite(v) for k,v in r.items()), r)
    return data


def degree(t, D, n=None, dt=None):
    # Fourier series for continuous or cell-centred discrete mean pressure.
    if not t:
        return 0.
    terms=[]
    for i in range(n or 64):
        lam = (i+.5)*math.pi
        if n:
            s = math.sin(lam/(2*n))
            amp = 1/(2*(n*s)**2)
            decay = (1 - 4*(n*s/L)**2*D*dt)**round(t/dt)
        else:
            amp = 2/lam**2
            decay = math.exp(-D*t*(lam/L)**2)
        terms.append(amp*decay)
    return 1-math.fsum(terms)


def matrix_interval(rec):
    # Independent resistor assembly and repeated squaring. Mapping over 15 s.
    n=32
    a=[[float(i==j) for j in range(n)] for i in range(n)]
    R=[mu*L/(2*n*rec[k]) for k in ['kNear_m2','kFar_m2'] for _ in range(n//2)]
    scale=rec['dt_s']*rec['modulus_Pa']*n/L
    a[0][0]-=scale/R[0]
    for i in range(1,n):
        coeff=scale/(R[i]+R[i-1])
        for j in (i,i-1):
            a[j][j]-=coeff
            a[j][2*i-1-j]+=coeff

    def product(A,B):
        columns=list(zip(*B))
        return [[math.fsum(u*v for u,v in zip(row,col)) for col in columns] for row in A]
    steps=round(15/rec['dt_s'])
    result=None
    while steps:
        if steps%2:
            result=product(result,a) if result else a
        steps//=2
        if steps:
            a=product(a,a)
    return result


profiles=read('profile',10*21*32)
rows=read('drain',19*21)
by_case={(r['id'],int(r['t_s'])):r for r in rows}
check(len(by_case)==len(rows),'duplicate case')
profile=iter(profiles)
grid={}
time={}
for (key,t),r in by_case.items():
    n,dt,H,k=int(r['n']),r['dt_s'],r['modulus_Pa'],r['kNear_m2']
    valve=r['valve_Pa']
    head=1000-valve
    s=r['mean_strain']
    check(0<=s<=.02 and min(r[q] for q in ('collected_g','mobile_g','viscous_J','stored_J','valve_J'))>=0,r)
    near('length_mm',r['thickness_mm'],10*(1-s),1e-12)
    near('mass_kg',r['mass_residual_kg'],0,1e-14)
    near('receiver_g',r['collected_g'],Vg*s,1e-11)
    near('mobile_g',r['mobile_g'],Vg*(.15-s),1e-11)
    near('specimen_g',r['retained_g']+r['collected_g'],20,1e-11)
    near('sensible_J',r['carried_J'],Vg*s/1000*2010*10,1e-10)
    near('sensible_residual_J',r['heat_residual_J'],0,1e-10)
    near('valve_J',r['valve_J'],valve*V*s,1e-15)
    near('load_J',r['work_J'],1000*V*s,1e-15)
    near('work_residual_J',r['work_residual_J'],0,1e-15)
    near('work_J',r['stored_J']+r['viscous_J'],head*V*s,1e-15)
    if t:
        last=by_case[key,t-15]
        for field in ('collected_g','viscous_J','stored_J'):
            check(r[field]>=last[field], (field, r))
    if k==r['kFar_m2']:
        D=k*H/mu
        near('discrete_strain',s,degree(t,D,n,dt)*head/H,1e-12)
        if key.startswith('grid'):
            grid[n]=max(grid.get(n,0),abs(s*H/head-degree(t,D)))
        if key.startswith('step'):
            # Compare to the exact time evolution on the same fixed grid.
            rates=[(n*math.sin((i+.5)*math.pi/(2*n)))**2 for i in range(n)]
            fixed=1-math.fsum(math.exp(-4*m*D*t/L**2)/(2*m) for m in rates)
            time[dt]=max(time.get(dt,0),abs(s*H/head-fixed))
    if n!=32 or dt!=.01:
        continue
    if t==0:
        transition=matrix_interval(r)
        pressure=[head]*n
    else:
        pressure=[math.fsum(a*b for a,b in zip(row,pressure)) for row in transition]
    x=elastic=0.
    for i in range(n):
        p=next(profile)
        check((p['id'],p['t_s'],p['i'])==(key,t,i),p)
        eps=(head-pressure[i])/H
        dx=10/n*(1-eps)
        near('pore_Pa',p['p_Pa'],valve+pressure[i],2e-8)
        near('strain',p['strain'],eps,5e-13)
        near('cell_g',p['mobile_g'],Vg/n*(.15-eps),1e-12)
        near('x0_mm',p['x0_mm'],(i+.5)*10/n,1e-13)
        near('x_mm',p['x_mm'],x+dx/2,1e-11)
        x+=dx
        elastic+=.5*H*eps**2*V/n
    near('elastic_J',elastic,r['stored_J'],1e-15)
    near('plane_sum_mm',x,r['thickness_mm'],1e-11)
    if key=='degenerate':
        base=by_case['standard',t]
        for q in ['collected_g','thickness_mm','mobile_g']:
            near('ambiguous_'+q,r[q],base[q],1e-14)

for sweep in (grid,time):
    vals=list(sweep.values())
    check(all(a>b for a,b in zip(vals,vals[1:])),sweep)
check(by_case['tight-face',300]['collected_g'] < by_case['tight-back',300]['collected_g'],'layer effect')
heat=read('heat',15*61)
means={}
for r in heat:
    check(r['h1']+r['h2']==400 and 30<=r['T1_C']<=r['T2_C']<=90,r)
    check(0<=r['solid_g']<=16.22 and r['liquid_g']>=0,r)
    near('sealed_lipid_g',r['solid_g']+r['liquid_g'],16.22,1e-12)
    near('sealed_sensible_J',r['sensible_J'],.02*2398.19*(r['mean_C']-30),1e-8)
    near('sealed_balance_J',r['sensible_J']+r['transition_J'],r['plate_J'],1e-8)
    for val in ('residual1_J','residual2_J'):
        near('sealed_part_J',r[val],0,1e-8)
    if r['h1']==0:
        near('insulated_C',r['T1_C'],30,1e-12)
    if r['t_s']==300:
        means.setdefault(int(r['h1']),[]).append(r['mean_C'])
for v in means.values():
    check(len(v)==3 and abs(v[2]-v[1])<abs(v[1]-v[0]),v)
near('Lipids_II_C',means[200][0],61.45473070107655,1e-10)

# Rønholt et al. (2012), Table 3. G-prime relative to its own plateau.
# Both envelopes reproduce the ascending anchors. Neither identifies unloading.
def amplitude_assay(lo,hi):
    # Amplitudes expressed in percent throughout, only ratios are used.
    a=math.log(9)/math.log(hi/lo)
    b=math.log(math.log(2)/(-math.log(.9)))/math.log(hi/lo)
    envelopes={'hill':lambda y: 1/(1+(y/hi)**a),
               'stretched':lambda y: math.exp(-math.log(2)*(y/hi)**b)}
    amplitudes=[.04,.10,.19,.10,.04]
    result={}
    for name, fn in envelopes.items():
        near('ascending_anchor',fn(lo),.9,1e-14)
        near('ascending_anchor',fn(hi),.5,1e-14)
        check(all(lo<=x<=hi for x in amplitudes),'sweep bounds')
        reversible=[fn(x) for x in amplitudes]
        memory=[fn(max(amplitudes[:j+1])) for j in range(len(amplitudes))]
        check(reversible[:3]==memory[:3] and reversible[-1]>memory[-1],name)
        result[name]=dict(reversible=reversible,irreversible_limit=memory)
    return dict(amplitude_10loss_pct=lo,amplitude_50loss_pct=hi,
                interrogation_pct=amplitudes,Gprime_over_plateau=result)


sweeps=dict(source='https://doi.org/10.1016/j.foodchem.2012.05.087',
            fast=amplitude_assay(.04,1.),cycled=amplitude_assay(.01,.19),
            scope='Equivalent amplitude responses. Protocol labels only. No actual unloading data.')

# Day-one means and printed spreads of two additive preparations. See Butter.md.
# Conditions matter. This is a perturbation check on paired treatment means.
wpi=(38.2,1.5,3.96,.40)
mpc=(44.7,2.6,2.76,.75)
sfc_gap=(mpc[0]-mpc[1])-(wpi[0]+wpi[1])
modulus_gap=(wpi[2]-wpi[3])-(mpc[2]+mpc[3])
check(sfc_gap>0 and modulus_gap>0,'revisit two treatment comparison')
print(json.dumps(dict(status='numerical checks passed, experimental validation outstanding',
    rows=dict(pressure_cells=len(profiles),drain=len(rows),heat=len(heat)),max_absolute=peaks,
    max_degree_error_continuum_at_n=grid,max_degree_error_semidiscrete_at_dt=time,
    endpoints_g={name:r['collected_g'] for (name,t),r in by_case.items() if t==300},
    heat_mean_C_n32_64_128_at_h1=means,
    amplitude_assays=sweeps,matched_day1_contrast=dict(source='https://doi.org/10.3390/foods10051140',
        min_MPC_minus_WPI_SFC_pp=sfc_gap,min_WPI_minus_MPC_Gprime_MPa=modulus_gap,
        qualification='Independent one-printed-spread perturbations only. No confidence coverage or inference.')),
    indent=2,sort_keys=True,allow_nan=False))
