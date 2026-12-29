"""Reconstruct mechanical and thermal balances, fluxes and label spreading.

Usage: check.py run_directory [custom_design.csv]. Supplying a separate design
validates that design's ledgers only. The default also checks the reference pairs.
"""
import csv
import json
import math
from pathlib import Path
import re
import sys

if not __debug__:
    raise RuntimeError("Verification requires assertions enabled")
if len(sys.argv) not in (2,3):
    raise SystemExit(__doc__)
d=Path(sys.argv[1])
standard=len(sys.argv)==2
design=Path(__file__).with_name("design.csv") if standard else Path(sys.argv[2])
laws={
    "primary": (916.4,30,50,.041671,.021416),
    "fixed":   (916.4,30,50,.028772,.028772),
    "second":  (916.4,30,40,.021,.0142),
    "cold":    (928.71,6,40,.0522,.0142),
}
frame_keys="s,cell,angle_deg,h_mm,T_C,left_mg,right_mg,flux_mg_s,plate_C,liquid_J,potential_J,work_J,loss_J,residual_J,steps".split(",")
ledger_keys="case,s,left_g,centre_flux_mg_s,loss_J,plate_C,steps,peak_error_J,peak_error_kg,seconds".split(",")
conditions={}
with design.open() as f:
    for v in csv.reader(line for line in f if line.strip() and not line.startswith("#")):
        name,n,deg,turn,liq,plate,k,safety,law=v
        n,turn=int(n),int(turn)
        deg,liq,plate,k,safety=map(float,(deg,liq,plate,k,safety))
        assert re.fullmatch(r"[A-Za-z0-9_-]+",name) and name not in conditions, name
        assert n>=2 and n%2==0 and abs(deg)<=.6 and 1<=turn<=121
        assert 0<=k<=100 and 0<safety<=.95 and law in laws
        conditions[name]=(n,deg,turn,liq,plate,law)
assert conditions
if standard:
    assert set(conditions)==set(("turn hold cool fixed level strong weak first second cold "
                                "n24 n96 n192 n384 t4 t2 t1 slow24 slower24").split()),"reference case set"


def checked(keys,values):
    if len(keys)!=len(values):
        raise ValueError("wrong column count")
    return dict(zip(keys,values))

def numbers(row):
    out=[float(v) for v in row]
    assert all(math.isfinite(a) for a in out)
    return out


def left(x):
    return math.fsum(v['left_mg']+v['right_mg'] for v in x[:len(x)//2])


def mixed(x):
    stock=math.fsum(r['left_mg'] for r in x)
    gap=0.
    for r in x:
        sharp=min(r['left_mg']+r['right_mg'],stock)
        gap+=abs(sharp-r['left_mg'])
        stock-=sharp
    return gap/2


def frames(name,n):
    with (d/(name+'.csv')).open() as f:
        rows=csv.reader(f)
        assert next(rows)==frame_keys,name
        for s in range(121):
            grid=[]
            for j in range(n):
                v=checked(frame_keys,numbers(next(rows)))
                assert v['cell']==j and v['s']==s,(name,s,j)
                assert min(v['left_mg'],v['right_mg'])>=0 and v['h_mm']>0,(name,s,j)
                grid.append(v)
            yield grid
        assert next(rows,None) is None, "extra frame data "+name


def verify(name,rows):
    n,deg,turn,liq,plate,law=conditions[name]
    rho,lo,hi,mu_lo,mu_hi=laws[law]
    expected=rho*3.6
    dx=.12/n
    def viscosity(t):
        assert lo<=t<=hi
        f=(1/(t+273.15)-1/(lo+273.15))/(1/(hi+273.15)-1/(lo+273.15))
        return mu_lo*(mu_hi/mu_lo)**f
    U0=9.80665*expected*1e-6*.0005
    E0=U0+expected*1e-6*2179*liq+plate*16
    prior_theta=work=peak_energy=peak_mass=label_gap=span=loss=0.
    previous_steps=-1
    left_series=[]
    for s,grid in enumerate(frames(name,n)):
        raw=next(rows)
        assert raw[0]==name, "missing, unplanned or reordered case "+name
        row=checked(ledger_keys[1:],numbers(raw[1:]))
        r=grid[0]
        assert row['s']==s and row['seconds']>=0 and row['steps'].is_integer(),(name,s)
        assert r['steps']>previous_steps and r['loss_J']>=loss,(name,s)
        if not s:
            assert r['plate_C']==plate and r['steps']==0 and r['loss_J']==0
        for k in ('steps','plate_C','loss_J'):
            assert r[k]==row[k],(name,s,k)
        assert lo<=r['plate_C']<=hi and r['angle_deg']==(deg if s<turn else -deg),(name,s)
        assert row['centre_flux_mg_s']==grid[n//2-1]['flux_mg_s']
        theta=math.radians(r['angle_deg'])
        U=H=A=B=0.
        for j,v in enumerate(grid):
            assert all(v[k]==r[k] for k in ['angle_deg',*frame_keys[8:]]),(name,s,j)
            h=v['h_mm']/1000
            m=h*rho*.0036/n
            assert abs(1e6*m-v['left_mg']-v['right_mg'])<1e-9,(name,s,j)
            if s==0:
                assert v['T_C']==liq and abs(h-.001)<1e-16
                assert v['right_mg' if j<n//2 else 'left_mg']==0
            mu=viscosity(v['T_C'])
            if j<n-1:
                other=grid[j+1]
                b=other['h_mm']/1000
                gradient=math.sin(theta)+math.cos(theta)*(b-h)/dx
                cube=(h**3+h*h*b+h*b*b+b**3)/4
                flux=-1e6*.03*rho**2*9.80665*cube*gradient/(1.5*(mu+viscosity(other['T_C'])))
                assert math.isclose(flux,v['flux_mg_s'],abs_tol=1e-8,rel_tol=1e-11),(name,s,j,flux)
            H+=m*2179*v['T_C']
            A+=v['left_mg']
            B+=v['right_mg']
            x=.12*((j+.5)/n-.5)
            U+=9.80665*m*(math.sin(theta)*x+math.cos(theta)*h/2)
            if prior_theta!=theta:
                work+=9.80665*m*((math.sin(theta)-math.sin(prior_theta))*x+
                                (math.cos(theta)-math.cos(prior_theta))*h/2)
        assert abs(A-expected/2)+abs(B-expected/2)<1e-7 and grid[-1]['flux_mg_s']==0
        assert abs(H-r['liquid_J'])<1e-8 and abs(U-r['potential_J'])<1e-14
        assert abs(work-r['work_J'])<1e-14 and abs(U-U0-r['work_J']+r['loss_J'])<1e-14
        assert abs(U+H+16*r['plate_C']-E0-r['work_J'])<1e-8
        prior_theta,previous_steps,loss=theta,r['steps'],r['loss_J']
        peak_energy=max(peak_energy,abs(r['residual_J']))
        assert peak_energy==row['peak_error_J']<1e-8
        assert peak_mass<=row['peak_error_kg']<1e-13
        peak_mass=row['peak_error_kg']
        label_gap=max(label_gap,mixed(grid))
        temps=[v['T_C'] for v in grid]
        span=max(span,max(temps)-min(temps))
        left_series.append(left(grid))
        assert abs(left_series[-1]-row['left_g']*1000)<1e-8
    return left_series,dict(left45_mg=left_series[45],left120_mg=left_series[-1],max_label_gap_mg=label_gap,
                            peak_temperature_span_K=span,steps=int(previous_steps),dissipation_uJ=1e6*loss,
                            max_mass_kg=peak_mass,max_energy_J=peak_energy)


result={}
series={}
with (d/'runs.csv').open() as f:
    ledger=csv.reader(f)
    assert next(ledger)==ledger_keys
    for case in conditions:
        series[case],result[case]=verify(case,ledger)
    assert next(ledger,None) is None, "extra ledger data"
if standard:
    a,b=(list(frames(k,48)) for k in ('hold','turn'))
    assert a[:45]==b[:45]
    assert all(all(x[k]==y[k] for k in ('h_mm','T_C','left_mg','right_mg','plate_C'))
               for x,y in zip(a[45],b[45]))
    assert a[45][23]['flux_mg_s']<0<b[45][23]['flux_mg_s']
    assert result['hold']['left120_mg']>result['turn']['left120_mg']
    assert result['level']['max_label_gap_mg']<1e-8
    for family in [['n24','turn','n96','n192','n384'],['turn','t4','t2','t1']]:
        last=1e6
        for key,ref in zip(family,family[1:]):
            err=max(abs(x-y) for x,y in zip(series[key],series[ref]))
            result[key]['left_gap_to_'+ref]=err
            assert 0<err<last
            last=err
    for key in ['n24','turn','n96','n192']:
        assert result[key]['max_label_gap_mg']>result['n384']['max_label_gap_mg']
res=json.dumps(result,indent=2,allow_nan=False)+'\n'
(d/'observations.json').write_text(res)
print('Verified',len(result),'runs','with reference contrasts' if standard else '(custom design, ledger checks only)')
