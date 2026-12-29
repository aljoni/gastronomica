"""An uncalibrated challenge set. Python standard library only."""
import csv
import itertools
import math
import runpy
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
slab = runpy.run_path(str(HERE / 'slab.py'))
check = slab["check"]
law = slab["Curve"]
solve = slab["solve"]
base = slab["load"](HERE / "slab.json")
register = slab["load"](HERE / "register.json")
sources = register["sources"]


def envelope(fn, *pairs):
    """Vary each printed spread in both directions for monotone diagnostics."""
    points = [fn(*vals) for vals in itertools.product(*[(v-d, v+d) for v,d in pairs])]
    return fn(*(v for v,_ in pairs)), min(points), max(points)


def compare():
    b = sources['B22']['measured']
    yield "Peak F measured minus dilution, J/g", envelope(lambda whole, fat, c: whole-fat*c/100,
          b["whole_F_II_J_g_pm"], b["milk_fat_pct_pm"], b["clarified_F_II_J_g_pm"])
    yield "Clarified onset II minus I, K", envelope(lambda y,x: y-x, b["clarified_F_II_onset_C_pm"],
          b["clarified_F_I_onset_C_pm"])
    a = sources['A17']['measured']
    lard, cocoa = a['lard_J_g'], a['cocoa_J_g']
    for pct in (1, 30):
        f = pct/100
        total = a['blend_%d_pct_J_g'%pct]
        effective = (cocoa-total)/(cocoa-lard)
        yield "Blend %d percent measured minus additive, J/g"%pct, (total-(cocoa*(1-f)+lard*f),)
        yield "Blend %d percent required lard/cocoa density ratio"%pct, (effective*(1-f)/((1-effective)*f),)
    d = sources['D25']['measured']
    pairs = [d["at_%d_pct_pm" % t] for t in (5,15,25)]
    yield "Duck 15 C measured minus interpolation, pp", envelope(lambda x,y,z: y-(x+z)/2, *pairs)
    yield "Duck 25 C measured minus extrapolation, pp", envelope(lambda x,y,z: z-(2*y-x), *pairs)
    g = sources['C06']['measured']
    for case in ('control', 'ripened'):
        yield "Ghee %s cow minus buffalo liquid portion, pp"%case, (g[case+'_cow_pct']-g[case+'_buffalo_pct'],)
    l = sources['L26']['measured']
    for tag in ('CF1', 'CF2'):
        yield "%s minus BF1 high peak, K"%tag, (l[tag+'_high_peak_C']-l['BF1_high_peak_C'],)
    s = sources['S14']['measured']
    for acid in ('C16_0', 'C18_0'):
        yield "Lard minus goose %s, pp"%acid, (s['lard_'+acid+'_pct']-s['goose_'+acid+'_pct'],)


def slab_changed(base=base, **thermal):
    return dict(base, thermal=dict(base['thermal'], **thermal))


def reference_heat(n, seconds):
    """Heat equation with constant k, cp, no transition and an insulated upper face.

    Dimensionless y=0 at insulated face. Average cos(z y) over actual cells.
    """
    p = base["thermal"]
    bi = base['contact_W_m2K']*base['depth_m']/p['solid_k_W_mK']
    fo = seconds*p['solid_k_W_mK']/(base['mass_kg_m2']*base['depth_m']*p['solid_cp_J_kgK'])
    answer = [base['plate_C']]*n
    for i in range(16):
        lo, hi = math.pi*i, math.pi*(i+.5)
        for _ in range(60):
            z = (lo+hi)/2
            if z*math.tan(z) < bi:
                lo = z
            else:
                hi = z
        a = 4*math.sin(z)*math.exp(-z*z*fo)/(2*z+math.sin(2*z))
        for j in range(n):
            cell = n*(math.sin(z*(j+1)/n)-math.sin(z*j/n))/z
            answer[n-1-j] += (base['initial_C']-base['plate_C'])*a*cell
    return answer


def checks():
    profiles = register['profiles']
    check(len({p['material'] for p in profiles}) == 10, "profile coverage")
    check({key for p in profiles for key in p['keys']} == set(sources), "source coverage")
    for source in sources.values():
        check(all(source.get(field) for field in ('citation','url','rights','conditions','use','uncertainty','material','measured')),
              'incomplete evidence')
    for x in (-1., 0., 1.):
        thermal = dict(base['thermal'], curvature=x)
        curve = law(**thermal)
        for temp in [0,curve.a,curve.end,45]+[i*.01 for i in range(2100,2470,3)]:
            h = curve.h(temp)
            t, f, k = curve.state(h)
            check(abs(t-temp)<1e-12 and 0<=f<=1 and k>0, 'enthalpy inversion')
            # Simpson integrates this sensible polynomial exactly even for the curved tests.
            if curve.a < temp < curve.end:
                z = (temp-curve.a)/curve.w
                mid = z*.5*(1+x*(z*.5-1))
                target = (temp-curve.a)*(curve.s+(curve.l-curve.s)*(4*mid+f)/6)
                check(abs(h-target-curve.latent*f)<1e-9, 'sensible heat')
    for bad in (dict(plate_C=46), dict(initial_C=39), dict(contact_W_m2K=-1),
                dict(mass_kg_m2=0), dict(layers=0), dict(step_s=1.), dict(model=''),
                dict(depth_m=float('nan')),dict(duration_s=-10.),
                dict(thermal=dict(base['thermal'], curvature=1.1))):
        try:
            next(solve(**dict(base, **bad)))
        except ValueError:
            continue
        raise RuntimeError('invalid experiment accepted')
    for special in (dict(plate_C=18),dict(contact_W_m2K=0)):
        result = list(solve(**dict(base,**special),stride=5000))[-1]
        check(result['absorbed_J_m2']==0 and result['bottom_C']==18, 'isolated or isothermal')
    check(list(solve(**base,stride=3600)) == list(solve(**dict(base,identity='anonymous'),stride=3600)),
          'label dependence')
    # Solver independent continuous heat reference inside the solid phase.
    last = float('inf')
    for n in (4,8,16,32):
        p = base['thermal']
        c = slab_changed(liquid_cp_J_kgK=p['solid_cp_J_kgK'], liquid_k_W_mK=p['solid_k_W_mK'],latent_J_kg=0)
        result = list(solve(**dict(c,layers=n,step_s=0.05*(16/n)**2,duration_s=60),stride=10000))[-1]
        exact = reference_heat(n,60)
        err = max(abs(v/p['solid_cp_J_kgK']+p['lower_C']-u) for v,u in zip(result['enthalpies'],exact))
        check(err < last/3.5, 'no convergence in heat-equation control')
        last = err
        yield "Robin N%d max cell-average error, K"%n, (err,)
    check(last < .005, 'heat reference tolerance')


def trials():
    yield 'reference', base
    k = sources['K19']['measured']
    h = base['thermal']
    for name, fact in (('solid_cp_J_kgK', 'solid_cp_pm'), ('liquid_cp_J_kgK','liquid_cp_pm'),
                       ('solid_k_W_mK', 'solid_k_pm'),('liquid_k_W_mK','liquid_k_pm'),
                       ('latent_J_kg','average20_J_kg_pm')):
        value, spread = k[fact]
        check(h[name] == value, 'coefficient drift')
        for s in (-1,1):
            yield name+(' low' if s<0 else ' high'), slab_changed(**{name: value+s*spread})
    check(h['lower_C']==k['visual_start_C'] and h['upper_C']==k['visual_opaque_liquid_C'], 'window drift')
    yield 'first scan budget', slab_changed(latent_J_kg=k['first_J_kg_pm'][0])
    yield '200 cycle budget', slab_changed(latent_J_kg=k['after200_J_kg_pm'][0])
    yield 'clear endpoint', slab_changed(upper_C=k['visual_clear_C'])
    yield 'front-loaded', slab_changed(curvature=-1)
    yield 'back-loaded', slab_changed(curvature=1)
    for c in (100,400):
        yield 'contact %d'%c, dict(base,contact_W_m2K=c)
    for t in (12,20):
        yield 'start %d'%t, dict(base,initial_C=t)
    for n in (4,8,16,32,64):
        yield 'space N%d'%n, dict(base,layers=n,step_s=.003125)
    for dt in (.1,.05,.025,.0125):
        yield 'time '+str(dt), dict(base,step_s=dt)


def report():
    for key, vals in itertools.chain(compare(), checks()):
        yield [key,*vals,*['']*(7-len(vals))]
    for key, p in trials():
        result = list(solve(**p,stride=10**6))[-1]
        check(abs(result['budget_error_J_m2'])<1e-6, 'budget residual')
        yield [key, '', '', '', result['mean_progress'], result['mean_C'], result['absorbed_J_m2'],
               result['input_W_m2']]
    for name in ('linear','front-loaded','back-loaded'):
        b = {'linear':0, 'front-loaded':-1,'back-loaded':1}[name]
        curve = law(**slab_changed(curvature=b)['thermal'])
        yield [name+' H(22.85 C)-H(18 C), J/kg',curve.h(22.85)-curve.h(18.),'','','','','','']


if __name__ == '__main__':
    names = ['test','result','low','high','mean_progress','mean_C','absorbed_J_m2','input_W_m2']
    if sys.argv[1:] == ['--check']:
        with (HERE/'Reference.csv').open(encoding='utf8') as stream:
            ref = list(csv.reader(stream))
        check(ref[0] == names, 'header')
        rows = list(report())
        check(len(rows)==len(ref)-1, 'length')
        for old, new in zip(ref[1:], rows):
            check(len(old)==len(new)==len(names) and new[0]==old[0], 'row')
            for a,b in zip(old[1:],new[1:]):
                if a=='' and b=='':
                    continue
                check(math.isclose(float(a),b,rel_tol=1e-11,abs_tol=1e-9), new[0])
        print('PASS fixed-slab controls, evidence arithmetic and reference comparison')
    elif len(sys.argv)==1:
        out = csv.writer(sys.stdout,lineterminator='\n')
        out.writerow(names)
        for row in report():
            out.writerow([x if isinstance(x,str) else format(x,'.12g') for x in row])
    else:
        raise SystemExit('usage: python3 -IB compare.py [--check]')
