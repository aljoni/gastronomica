"""Independent arithmetic checks for the pinned Lipids I cases. Run with python3 -IB."""
import csv
import json
import math
import sys
from pathlib import Path

folder = Path(sys.argv[1])


def table(name):
    with (folder / (name + '.csv')).open(encoding='utf-8',newline='') as stream:
        return list(csv.DictReader(stream))


def check(test, message):
    if not test:
        raise ValueError(message)


def root(f, a, b):
    check(f(a) <= 0 <= f(b), 'root bracket')
    for _ in range(70):
        mid = (a+b)/2
        if f(mid) > 0:
            b = mid
        else:
            a = mid
    return (a+b)/2


# Insulated plane at x=0, Robin plate at x=D. Dimensionless deficit
# (Tplate - T)/(Tplate - Tinitial) has unit initial value.
cp = .179*4180 + .009*2030 + .811*2010 + .001*1590
D, rho, k, b = .010, 920, .230, 200
bi = b*D/k


def slab(t, terms):
    mean = face = free = 0.
    for j in range(terms):
        z = root(lambda x: x*math.tan(x)-bi, j*math.pi, (j+.5)*math.pi-1e-10)
        a = 4*math.sin(z)/(2*z + math.sin(2*z))*math.exp(-z*z*k*t/(rho*cp*D*D))
        mean += a*math.sin(z)/z
        face += a*math.cos(z)
        free += a
    return [34-24*theta for theta in (mean,face,free)]


refine = table('refine')
an = {}
for t in (60,180,300):
    exact = slab(t,32)
    check(max(abs(x-y) for x,y in zip(exact,slab(t,16))) < 1e-11, 'insufficient terms')
    errs = {}
    for r in refine:
        if r['path']=='zero' and float(r['dt_s'])==.005 and float(r['time_s'])==t:
            errs[r['n']] = [float(r[field])-x for field,x in zip(('mean_C','plate_face_C','top_face_C'),exact)]
    check(len(errs)==6 and max(map(abs,errs['128'])) < .001, 'linear Robin limit')
    an[t] = dict(analytical_C=exact, error_K=errs)

# The 30..35 degree interval has constant apparent capacity. Robin heating of
# a half-space has deficit exp(u^2)*erfc(u), u=b sqrt(alpha t)/k.
cp_hot = cp + .811*61960*(.011-.0001)/5
eta = root(lambda u: 55/60-math.exp(u*u)*math.erfc(u),0,1)
t_hot = eta**2*k*rho*cp_hot/b**2
limit = table('limits')
hot = {r['n']:float(r['last_s']) for r in limit if r['id']=='hot' and
       float(r['dt_s'])==.000025 and r['last_s']}
check(len(limit)==21 and all('Face outside path' in r['reason'] for r in limit if r['id']=='hot'),
      'unexpected hot-stop reason')
check([r['reason'].split()[0] for r in limit[-3:]]==['temperature','Cooling','Explicit'], 'guard reason')
check(len(hot)==4 and abs(hot['512']-t_hot)<.0005,'hot stop')
check(all(abs(hot[str(2*n)]-t_hot) < abs(hot[str(n)]-t_hot) for n in [64,128,256]),'hot grid trend')

# Independent reconstruction from known composition and the printed assay knots.
def interp(t, data):
    check(10<=t<=35,'path domain')
    for j, (a,bound) in enumerate([(10,20),(20,30),(30,35)]):
        if t <= bound:
            return ((t-a)*data[j+1] + (bound-t)*data[j])/(bound-a)


def nmr(t):
    return interp(t,[.424,.1389,.0271,.0023])


def dsc(t):
    return interp(t,[.4907,.1487,.011,.0001])


def specific(t,path):
    curve = nmr if path=='nmr' else dsc
    scale = {'zero':0,'alt':77440,'dsc':61960,'nmr':61960}[path]
    return cp*(t-10) + .811*scale*(curve(10)-curve(t))


ramp = table('ramp')
check(len(ramp)==1204,'missing ramp data')
for r in ramp:
    c = 10 + int(r['t_s'])/12
    check(abs(.020*specific(c,r['path']) - float(r['total_J']))<1e-10 and
          abs(float(r['solid_g'])-16.22*nmr(c))<1e-12, 'ramp')
cases = {r['id']: r for r in table('cases')}
profiles = {}
peak_h = 0.
for r in table('profiles'):
    key = r['id'],int(r['step'])
    cells = profiles.setdefault(key, [])
    t = float(r['T_C'])
    check(len(cells)==int(r['i']) and abs(nmr(t)-float(r['sfc']))<1e-13, 'profile')
    peak_h=max(peak_h,abs(specific(t,cases[key[0]]['path'])-float(r['h_J_kg'])))
    cells.append(t)
check(peak_h<1e-8,'specific energy reconstruction')
history = table('history')
check(len(cases)==13 and len(profiles)==len(history)==13*61,'missing data')
max_rebuilt = 0.
previous = {}
for r in history:
    name = r['id']
    case = cases[name]
    cells = profiles.pop((name,int(r['step'])))
    n = len(cells)
    mass = float(case['mass_g'])/1000
    initial = float(case['initial_C'])
    check(n==int(case['n']) and abs(math.fsum(cells)/n - float(r['mean_C']))<1e-12, 'mean')
    check(all(t>=old for t,old in zip(cells,previous.get(name,[initial]*n))), 'reversal')
    previous[name]=cells
    solid = mass*811*math.fsum(nmr(t) for t in cells)/n
    check(abs(solid-float(r['solid_g'])) < 1e-11 and
          abs(mass*811-solid-float(r['liquid_g'])) < 1e-11,'mass')
    absorbed = mass*(math.fsum(specific(t,case['path']) for t in cells)/n - specific(initial,case['path']))
    residual = absorbed-float(r['plate_J'])-float(r['top_J'])
    check(math.isfinite(residual) and abs(residual)<1e-7, 'reconstructed energy balance')
    max_rebuilt=max(max_rebuilt,abs(residual))
report = dict(schema='lipids-check/1', classification='DERIVED', analytical_slab=an,
              order=['mean','plate','top'], hot_half_space_s=t_hot, hot_last_admitted_s=hot,
              thickness_over_diffusion_length=D/math.sqrt(k*t_hot/(rho*cp_hot)),
              history_rows=len(history), profile_cells=len(table('profiles')), ramp_rows=len(ramp),
              max_specific_error_J_per_kg=peak_h,max_reconstructed_residual_J=max_rebuilt,
              max_recorded_residual_J=max(abs(float(r['residual_J'])) for r in history+refine),
              checks='PASS')
# Gerlei et al., eq. 1 & Table 6. Test compatibility of the printed
# coefficients with a common zero time origin, not a fitted cooling path.
report['isothermal_4C_min'] = {
    name:dict(published_half=t,zero_origin_half=(math.log(2)/rate)**(1/exponent),
              relative_conversion_at_published_half=-math.expm1(-rate*t**exponent))
    for name,exponent,rate,t in [('AMF',2.30,.00199,22.58),('AMF41',2.38,.000853,8.00)]}
print(json.dumps(report,sort_keys=True,allow_nan=False,indent=2))
