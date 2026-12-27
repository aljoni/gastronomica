"""Offline diagnostics of which measurements separate competing transport mechanisms."""
import argparse
import csv
from hashlib import sha256
from itertools import product
from math import expm1, fsum, isclose, log, log1p, pi
from pathlib import Path

OLD = Path(__file__).resolve().parents[2] / 'ii' / 'reference'


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def inputs(path, digest):
    p = OLD / path
    require(sha256(p.read_bytes()).hexdigest() == digest, 'Phase II input changed ' + path)
    with p.open(encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f))


def table(out, name, keys, rows):
    with (out / name).open('x', encoding='utf-8', newline='') as f:
        writer = csv.writer(f, lineterminator='\n')
        writer.writerow(keys.split())
        for row in rows:
            require(len(row) == len(keys.split()), 'column count')
            writer.writerow(format(v, '.10g') if isinstance(v, float) else v for v in row)


def ice(out):
    # Same independent preheat as the Phase II hot_1.0 case.
    timing = inputs('phase/timing.csv', '0b2658a9616fce86a4d2de1376c9ad7df15dadb63a74db4a8d083d22019ecfb5')
    hot = next(r for r in timing if r['case'] == 'hot_1.0')
    m, t, i, u = .2, 70.00466753042996, .04, -12.
    c, d, latent = 4180, 2060, 333600
    a, b = m*c, i*d
    q = (a*t+b*u)/latent
    onset_g = a*b/(a+b)*log(a*(t-u)/(a*t+b*u))
    final = (q-i)*latent / ((m+i)*c)
    require(q > 2*i, 'power series requires I/(q-I) < 1')
    require(abs(final-float(hot['core_limit_C'])) < 1e-6, 'equilibrium')
    require(abs(onset_g-float(hot['start_melt_s'])) < 1e-6, 'onset at 1 W/K')

    def elapsed(f, alpha, terms):
        # Integral from 1-f to 1 in the remaining-mass fraction. Returns time times G0.
        def integral(p):
            return (1 if f == 1 else -expm1(p*log1p(-f)))/p
        ratio = -i/(q-i)
        s = fsum(ratio**n * integral(1+n-alpha) for n in range(terms))
        return onset_g + c*i*((m+q)/(q-i)*s - integral(1-alpha))

    def quadrature(f, alpha):
        # Independent radius coordinate as in Phase II. All three powers are integers here.
        n = 2048
        lo = (1-f)**(1/3)
        step = (1-lo)/n

        def term(j):
            radius = lo + step*j
            x = i*(1-radius**3)
            weight = 1 if j in (0,n) else (4 if j%2 else 2)
            return weight*3*i*radius**(2-round(3*alpha))*(m+x)/(q-x)
        return onset_g + step*c*fsum(term(j) for j in range(n+1))/3

    fractions = (0, .25, .5, .75, .9, 1)
    target = elapsed(1, 0, 64)
    rows = []
    for name, alpha in [('constant_G',0.), ('conductive_sphere',1/3), ('constant_h',2/3)]:
        times = [elapsed(f,alpha,64) for f in fractions]
        for f, time in zip(fractions, times):
            require(abs(elapsed(f,alpha,32)-time) < 1e-9, 'series refinement')
            require(abs(quadrature(f,alpha)-time) < 1e-8, 'radius quadrature')
            if alpha == 0:
                exact = onset_g + c*(-(m+q)*log1p(-f*i/q) - i*f)
                require(abs(exact-time) < 1e-9, 'integrated fixed conductance')
        require(all(left < right for left,right in zip(times,times[1:])), 'non-monotone mass')
        if name != 'conductive_sphere':
            col = 'constant_G_s' if alpha == 0 else 'shrinking_area_s'
            require(abs(times[-1]-float(hot[col])) < 1e-5, 'Phase II melt time')
        for mode, g in [('same_G',1.), ('same_end',times[-1]/target)]:
            # Times at milestones of melted mass, measured from immersion.
            rows.append([mode,name,alpha,g,final,*[x/g for x in times],times[2]/times[-1]])
    table(out,'ice.csv','control law exponent G0_W_K final_C onset_s t25_s t50_s t75_s t90_s t100_s t50_over_t100',rows)


def times(r, shell, inside, outer):
    """Exact first moments of the normalised uptake rates, each in seconds."""
    a = 1-shell/r
    return [r*r/(3*p)*(a**p/inside+(1-a**p)/outer) for p in (2,5)]


def infer(r, shell, centre_s, mean_s):
    # The linear unknowns are the two inverse diffusivities.
    a = 1-shell/r
    require(0 < a < 1, 'two finite layers required')
    c, m = 6*centre_s/r**2, 15*mean_s/r**2
    delta = (c-m)/(a**2-a**5)
    outer = c - a*a*delta
    require(outer > 0 and outer+delta > 0, 'inconsistent synthetic moments')
    return 1/(outer+delta), 1/outer


def volumes(r, shell, inside, outer, n):
    # Integrate the finite-volume diffusion equation in time. Deficit flows outwards.
    edges = [(r-shell)*j/n for j in range(n)]
    edges += [r-shell+shell*j/(n//4) for j in range(n//4+1)]
    flux, accumulated = 0., []
    for j,(left,right) in enumerate(zip(edges,edges[1:])):
        dv = (right**3-left**3)/3  # both this and area omit 4*pi
        flux += dv
        step = (right-left)/(inside if j < n else outer)
        accumulated.append((left,right,dv,flux,step))
    require(isclose(flux,r**3/3,rel_tol=1e-12), 'radial inventory')
    previous, centre, mean = 0.,0.,0.
    for left,right,dv,flow,step in reversed(accumulated):
        centre += flow*(step+previous)/(2*right*right)
        mean += centre*dv
        previous = step
    return centre,mean/flux


def seeds(out):
    scores = inputs('seed/scores.csv','4bb8ac22772ff82ce24325476fc0304af66f1a9eaa50de502ca9c8cbf6c28955')
    for temp,best,mae in [('24',6,32.79887),('55',5,23.25387)]:
        group = [p for p in scores if p['model']=='shell_fit' and p['C']==temp]
        require(len(group)==15 and min(int(p['outside_reading_band']) for p in group)==best,
                'independent discrepancy lost')
        nominal = next(p for p in group if p['count']=='93' and p['E_Jmol']=='25000')
        require(abs(float(nominal['MAE_dry'])-mae) < 1e-5, 'nominal holdout discrepancy')
    r = (3*(.000215/1.1032)*(.99/1450+.01/1550+.1032/997)/.95/(4*pi))**(1/3)
    shell = 59e-6
    inside = 4*1.36e-10*(r/.0030095)**2
    outer = inside*10**-1.75
    centre, mean = times(r,shell,inside,outer)
    require(isclose(times(r,shell,inside,inside)[0],r*r/(6*inside)), 'uniform centre')
    require(isclose(times(r,shell,inside,inside)[1],r*r/(15*inside)), 'uniform mean')
    effective = r*r/(15*mean)
    rows = []
    for label,scale,thick,a,b in [('synthetic',1.,shell,inside,outer),
                                  ('matched_mean',1.,shell,effective,effective),
                                  ('same_times',.5,shell/2,inside/4,outer/4)]:
        x, y = times(r*scale,thick,a,b)
        require(abs(y-mean)<1e-10, 'matched mean')
        require((label=='matched_mean') == (abs(x-centre)>1.), 'centre discrimination')
        rows.append([label,r*scale,thick,a,b,x,y])
    table(out,'seed.csv','limit R_m shell_m D_inner_m2_s D_shell_m2_s centre_s mean_s',rows)
    rows = []
    for s,xc,ym in product((57.2e-6,shell,60.8e-6),(.95,1.,1.05),(.95,1.,1.05)):
        a,b = infer(r,s,centre*xc,mean*ym)
        x,y = times(r,s,a,b)
        require(abs(x-centre*xc)+abs(y-mean*ym)<1e-8, 'inverse residual')
        if s==shell and xc==ym==1:
            require(isclose(a,inside,rel_tol=1e-12) and isclose(b,outer,rel_tol=1e-12),'recovery')
        rows.append([s,xc,ym,a,b,a/inside,b/outer])
    table(out,'inverse.csv','assumed_shell_m centre_scale mean_scale D_inner_m2_s D_shell_m2_s inner_ratio shell_ratio',rows)
    rows = []
    prev = (1.,1.)
    for n in (8,16,32,64,128,256):
        x,y = volumes(r,shell,inside,outer,n)
        # The trapezoidal sum of r/(3 D) from 0 to R is exact here.
        # To test resolution, compare the first cell against its volume average.
        require(abs(x/centre-1)<1e-12, 'exact centre from piecewise linear flux')
        inner_mean = centre - ((r-shell)/n)**2/(10*inside)
        err = abs(x/inner_mean-1),abs(y/mean-1)
        require(all(a<b for a,b in zip(err,prev)), 'mesh trend')
        rows.append([n,n//4,x,y,*err])
        prev = err
    require(max(prev)<1e-5,'mesh limit')
    table(out,'mesh.csv','interior_cells shell_cells first_cell_s mean_s first_cell_relative_error mean_relative_error',rows)


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output',type=Path)
    dest = parser.parse_args().output
    dest.mkdir(parents=True,exist_ok=False)
    ice(dest)
    seeds(dest)
    print('Phase II comparisons preserved. Contact and seed identifiability checks passed.')
