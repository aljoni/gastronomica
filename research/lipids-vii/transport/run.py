"""Closed 1D moving-interface tests. SI internally except dimensionless geometry and mg reports."""
from argparse import ArgumentParser
import csv
import json
import math
from pathlib import Path

L = 0.016              # m
AREA = 64e-6           # m²
PHI = 0.5
RHO = 1000             # kg/m³
W = L * PHI            # m, pore volume per area
M = RHO * AREA * W * 1e6  # mg
T = 128                # s per half cycle
B = 0.25               # swept share of reference liquid
K = 1 / 8192           # imposed dimensionless diffusivity, reference test only
DISPERSIVITY = W / 256 # m
A = (5/8, 23/32)
D = (7/8, 1)
INITIAL = (A[1] - A[0], D[1] - D[0], 1 - A[1] + A[0] - D[1] + D[0])
MODES = ('ordered', 'donor', 'mixed', 'manufactured', 'constant', 'relative')


def require(condition, detail):
    if not condition:
        raise ValueError(detail)


def overlap(a, b, lo, hi):
    return max(0.0, min(b, hi) - max(a, lo))


def grid(n, beta):
    """Pore-volume faces from the sealed end. Last cell is the receiving tube."""
    require(0 <= beta < 0.5, 'Nonpositive pore stretch at the end')
    return [i/n - beta*(i/n)**2 for i in range(n+1)] + [1.0]


def widths(y):
    return [hi - lo for lo, hi in zip(y, y[1:])]


def charge(n):
    """Origin masses as fractions of total carrier mass."""
    return [[overlap(i/n, (i+1)/n, a, b) for i in range(n)] for a, b in (A, D)] + [
        [sum(overlap(i/n, (i+1)/n, a, b) for a, b in ((0, A[0]), (A[1], D[0])))
         for i in range(n)]]


def remap(state, faces):
    """Read out uniform-volume bins in moving specimen cells without writing back."""
    n = len(state[0])
    require(faces[0] == 0 and faces[-1] == 1 and min(widths(faces)) >= 0, 'Bad map')
    out = [[] for _ in state]
    for lo, hi in zip(faces, faces[1:]):
        pieces = [(i, overlap(i, i+1, n*lo, n*hi))
                  for i in range(math.floor(n*lo), math.ceil(n*hi))]
        for row, dest in zip(state, out):
            dest.append(math.fsum(row[i] * w for i, w in pieces))
    return out


def donor_step(state, old, new):
    """Material-control-volume donor. Includes a perfectly mixed receiver."""
    n = len(old)-2
    delta = [a-b for a,b in zip(old,new)]  # integrated positive flow towards the receiver
    v = widths(old)
    right = [max(0., d) for d in delta[1:]]
    left = [max(0., -d) for d in delta[:-1]]
    for i in range(n+1):
        require(left[i]+right[i] <= v[i], 'Donor swept volume exceeds inventory')
        require(v[i]+delta[i]-delta[i+1] == new[i+1]-new[i], 'Face-volume mismatch')
    result = []
    for row in state:
        require(all(v[i] or row[i] == 0 for i in range(n+1)), 'Tag in empty cell')
        c = [m/size if size else 0 for m, size in zip(row,v)]
        transfers = [0.] + [w*c[i if w >= 0 else i+1] for i,w in enumerate(delta[1:-1])] + [0.]
        result.append([(row[i] + transfers[i])-transfers[i+1] for i in range(n+1)])
    return result


def diffusivity(y, beta, alpha):
    # Invert y=s−beta*s² at a face inside the specimen using the small root.
    s = 2*y/(1+math.sqrt(1-4*beta*y))
    phi = PHI*(1-2*beta*s)/(1-2*beta*PHI*s)
    speed = W * B * s*s / (T*phi)     # relative liquid speed in m/s
    return 4*K*phi**2 + alpha*speed*phi**2*T/W**2


def weights(mode, n, k, beta):
    """Symmetric pair exchanges per step in liquid coordinates. Half step geometry."""
    if mode == 'manufactured':
        faces = [K*n*n/k]*(n-1)
    else:
        require(mode in ('constant','relative'), 'Unknown transport closure')
        alpha = DISPERSIVITY if mode == 'relative' else 0.0
        faces = []
        end = 1-beta
        for i in range(1,n):
            lo,hi = (i-0.5)/n,(i+0.5)/n
            if hi <= end:
                value = diffusivity(i/n,beta,alpha)
            elif lo >= end:
                value = 4*K
            else:
                # Two lengths in series, with one tissue midpoint and one clear tube.
                f = (end-lo)*n
                value = 1/(f/diffusivity((lo+end)/2,beta,alpha) + (1-f)/(4*K))
            faces.append(value*n*n/k)
    rates = [0.] + faces + [0.]
    require(min(rates) >= 0 and all(a+b <= 1 for a,b in zip(rates,rates[1:])),
            'Diffusive exchange exceeds bin capacity')
    return rates


def diffuse(row, rates):
    # Both endpoints reflect. The contribution of each shared face enters twice with opposite signs.
    flux = [0.] + [rates[i]*(row[i-1]-row[i]) for i in range(1,len(row))] + [0.]
    return [m + (flux[i]-flux[i+1]) for i,m in enumerate(row)]


def mix_tube(row):
    start = int(len(row)*(1-B))
    row[start:] = [math.fsum(row[start:])/(len(row)-start)]*(len(row)-start)


def image_mass(interval, lo, hi, exposure):
    """Reflected Gaussian translated from each exact top hat, integrated over [lo,hi]."""
    if exposure == 0:
        return overlap(*interval,lo,hi)
    sigma = math.sqrt(2*exposure)
    def primitive(z):
        return (0.5*z*math.erfc(-z/(math.sqrt(2)*sigma)) +
                sigma/math.sqrt(2*math.pi)*math.exp(-0.5*(z/sigma)**2))
    def rectangle(a,b):
        return (primitive(hi-a)-primitive(lo-a))-(primitive(hi-b)-primitive(lo-b))
    a,b = interval
    return math.fsum(rectangle(a+2*j,b+2*j)+rectangle(-b+2*j,-a+2*j) for j in (-1,0,1))


def cosine_mass(interval, lo, hi, exposure):
    """Independent Neumann heat-kernel integral. Used for positive exposure."""
    a,b = interval
    require(exposure >= K, 'Cosine series too short for this exposure')
    def term(j):
        p = j*math.pi
        return 2*math.exp(-p*p*exposure)*(math.sin(p*b)-math.sin(p*a))*(math.sin(p*hi)-math.sin(p*lo))/(p*p)
    return (b-a)*(hi-lo)+math.fsum(term(j) for j in range(1,257))


def benchmark(interval, lo, hi, exposure):
    # For the synthetic scalar inversion extend the image range via cosine series if needed.
    if exposure == 0 or exposure < K:
        return image_mass(interval,lo,hi,exposure)
    return cosine_mass(interval,lo,hi,exposure)


def image_l1(y, row, exposure, worst):
    errors = []
    for lo,hi,val in zip(y,y[1:],row):
        ref = image_mass(A,lo,hi,exposure)
        if exposure:
            worst['analytical_integrals_mg'] = max(worst['analytical_integrals_mg'],
                abs(ref-cosine_mass(A,lo,hi,exposure))*M)
        errors.append(abs(val-ref))
    return math.fsum(errors)*M


def audit(state, volume, worst):
    for row,expected in zip(state, INITIAL):
        require(len(row)==len(volume), 'Mismatched grid')
        require(min(row)>=0 and all(math.isfinite(x) for x in row), 'Invalid attribution')
        error = abs(math.fsum(row) - expected)
        require(error <= 1e-12, 'Source conservation')
        worst['source_mg'] = max(worst['source_mg'],M*error)
    defects = [abs(a+b+c-v) for a,b,c,v in zip(*state,volume)]
    require(max(defects) <= 1e-12, 'Inventory mismatch')
    worst['inventory_mg'] = max(worst['inventory_mg'],M*max(defects))
    for i,v in enumerate(volume):
        if v:
            worst['partition'] = max(worst['partition'],defects[i]/v)
        else:
            require(defects[i] == 0,'Nonzero empty inventory')
    require(worst['partition'] <= 1e-11, 'Partition failure')


def limit(step, k):
    return B*min(step,2*k-step)/k


def reverse(mode, n, k, forward):
    """Transpose a receiver query at peak load, without per-source state."""
    query = [float(i>=int(n*(1-B))) for i in range(n)]
    for j in range(k-1,-1,-1):
        rates = weights(mode,n,k,limit(j+.5,k))
        query = diffuse(query,rates)    # one-step matrix symmetric, products usually not
    require(min(query)>=0 and max(query)<=1+1e-12, 'Invalid receiver probabilities')
    starts = charge(n)
    return M*max(abs(math.fsum(x*y for x,y in zip(query,row))-actual[-1])
                 for row,actual in zip(starts,forward))


def run(mode,n,k,worst,observations=None,grids=None):
    require(mode in MODES and n>=32 and (n & (n-1))==0 and k>=16 and (k & (k-1))==0,'Bad mode, pulse or sampling')
    state = charge(n)
    y = grid(n,0)
    if mode=='donor':
        for row in state:
            row.append(0.)
    xvol = [1/n]*n
    observations_at = {0,k,2*k}
    if observations is not None:
        observations_at.update(range(0,2*k+1,k//16))
    totals = []
    for step in range(2*k+1):
        beta = limit(step,k)
        if step and mode=='donor':
            new = grid(n,beta)
            state = donor_step(state,y,new)
            y = new
        if step and mode in ('manufactured','constant','relative'):
            f = weights(mode,n,k,limit(step-.5,k))
            state = [diffuse(row,f) for row in state]
        if step==k and mode=='mixed':
            for row in state:
                mix_tube(row)
        audit(state,widths(y) if mode=='donor' else xvol,worst)
        if step not in observations_at:
            continue
        y = grid(n,beta)
        parts = state if mode=='donor' else remap(state,y)
        audit(parts,widths(y),worst)
        if step==k and n==128 and k==128 and mode in ('constant','relative','manufactured'):
            err = reverse(mode,n,k,parts)
            require(err < 1e-10,'Transpose inconsistency')
            worst['reverse_mg'] = max(worst['reverse_mg'],err)
        t = T*step/k
        take = [row[-1]*M for row in parts]
        if observations is not None:
            observations.writerow([mode,t,L*1000*(1-PHI*beta),M*beta,*take])
            for i,(lo,hi) in enumerate(zip(y,y[1:])):
                # Tube is resolved in liquid coordinates but exported as one total at this time.
                s = i/n
                a = (1-PHI)*s + PHI*lo
                b = (1-PHI)*min((i+1)/n,1) + PHI*hi
                grids.writerow([mode,t,i,L*1000*a,L*1000*b,M*(hi-lo),*(M*row[i] for row in parts)])
        if step in (k,2*k):
            right = n if step==k else 3*n//4
            query = [M*math.fsum(row[right:]) for row in parts]
            # Physical test models have no analytic solution. Leave unavailable entries empty.
            l1,exact = '',''
            if mode in ('donor','ordered','manufactured'):
                exposure = K*step/k if mode=='manufactured' else 0.
                l1 = image_l1(y,parts[0],exposure,worst)
                exact = M*benchmark(A,1-B,1,exposure)
            if mode in ('ordered','mixed'):
                require(query==[0.,64.,64.],'Unexpected ideal partition')
            if step==2*k:
                top = M*math.fsum(parts[1][7*n//8:])
                if mode in ('ordered','mixed'):
                    require(top==(64 if mode=='ordered' else 32),'Incorrect effluent memory')
            else:
                top=''
            totals.append([mode,n,k,T/k,t,*query,top,exact,l1])
    return totals


def inverse(rows):
    """Effective coefficient constrained by one peak reading. Fit and test use separate times."""
    for a,b in zip(rows[::2],rows[1::2]):
        mode,n,k=a[:3]
        if mode in ('mixed','ordered'):
            continue
        target=a[5]
        low,high=0.,1/64
        def integral(v):return M*benchmark(A,1-B,1,v)
        if target>integral(high):
            yield [mode,n,k,target,'','','',b[5],'','',b[8],'','outside bracket']
            continue
        for _ in range(60):
            mid=(low+high)/2
            if integral(mid)<target:
                low=mid
            else:
                high=mid
        fit=(low+high)/2
        require(abs(target-integral(fit))<1e-9,'Unmatched calibration')
        pred=integral(2*fit)
        pred_b=M*benchmark(D,D[0],D[1],2*fit)
        yield [mode,n,k,target,fit,fit*W*W/T,pred,b[5],b[5]-pred,pred_b,b[8],b[8]-pred_b,'synthetic fit']


def smooth_refinement():
    """Isolate spatial and temporal errors of the manufactured exchange on a smooth mode."""
    m = 16
    w = m*math.pi
    for n in (32,64,128,256,512):
        decay = 4*K*n**2*math.sin(w/(2*n))**2
        exact = math.exp(-K*w*w)
        semi = math.exp(-decay)
        # Cosine sampled at cell centres is an eigenvector of both the discrete and
        # continuous problem. The common cell-average sinc factor divides out.
        profile = [math.cos(w*(i+.5)/n) for i in range(n)]
        for k in ((64,128,256,512,1024) if n==128 else (512,)):
            u = [0.5+v/4 for v in profile]
            rates = weights('manufactured',n,k,0)
            for _ in range(k):
                u = diffuse(u,rates)
            got = 4*math.fsum(x*(v-.5) for x,v in zip(profile,u))/math.fsum(x*x for x in profile)
            euler = (1-decay/k)**k
            require(abs(got-euler)<1e-12,'Discrete mode verification')
            yield [n,k,exact,semi,got,semi-exact,got-semi,got-euler]


def checks(rows, smooth):
    results = {(r[0],r[1],r[2],r[4]):r for r in rows}
    require(len(results)==144,'Missing configuration')
    ns = [32,64,128,256,512]
    def peaks(mode):
        return [results[mode,n,n,T][5] for n in ns]
    require(all(r[-1]==0 for r in rows if r[0]=='ordered'), 'Loss of analytical order')
    require(peaks('donor') == sorted(peaks('donor'),reverse=True) and peaks('donor')[-1]>0,
            'Expected false arrival not reproduced')
    require(results['donor',128,64,T][5]<results['donor',128,1024,T][5],
            'Expected donor timestep effect not reproduced')
    require(peaks('constant')[-1] < peaks('manufactured')[-1] < peaks('relative')[-1],
            'Dispersion comparison')
    for t in (T,2*T):
        r=results['manufactured',512,512,t]
        require(abs(r[5]-r[-2])<0.001 and r[-1]<0.25,'Analytical positive control')
    # Ratios from the two finest tested spacings. Semi-discrete and time errors can cancel.
    space = [abs(r[5]) for r in smooth if r[1]==512]
    time = [abs(r[6]) for r in smooth if r[0]==128]
    orders = [math.log2(err[-2]/err[-1]) for err in (space,time)]
    require(abs(orders[0]-2)<.01 and abs(orders[1]-1)<.01,'Smooth transport orders')
    return dict(space=orders[0],time=orders[1])


def refusals():
    tests={
        'closed pore':lambda:grid(64,.5),
        'reversed grid':lambda:remap(charge(32),[0,.5,.25,1]),
        'unstable exchange':lambda:weights('manufactured',512,32,.1),
        'donor overdraft':lambda:run('donor',128,16,dict.fromkeys(ERRORS,0.0)),
        'unresolved initial pulse':lambda:run('ordered',40,16,dict.fromkeys(ERRORS,0.0)),
    }
    for name,test in tests.items():
        try:
            test()
        except ValueError as e:
            yield name,str(e)
        else:
            raise ValueError('Missing rejection of '+name)


ERRORS = ('source_mg','inventory_mg','partition','analytical_integrals_mg','reverse_mg')


def table(out,name,stack):
    return csv.writer(stack.enter_context((out/name).open('x',encoding='ascii',newline='')),
                      lineterminator='\n')


def main():
    from contextlib import ExitStack
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('output',type=Path)
    out=parser.parse_args().output
    out.mkdir()
    worst=dict.fromkeys(ERRORS,0.)
    controls=[(n,n) for n in (32,64,128,256,512)]+[(n,512) for n in (32,64,128,256)]
    controls+=[(128,k) for k in (64,256,1024)]
    rows=[]
    with ExitStack() as stack:
        def output(name,header):
            writer=table(out,name,stack)
            writer.writerow(header.split())
            return writer
        obs=output('observations.csv','mode t_s specimen_mm tube_mg tube_A_mg tube_B_mg tube_C_mg')
        slices=output('slices.csv','mode t_s i x_left_mm x_right_mm liquid_mg A_mg B_mg C_mg')
        for mode in MODES:
            for n,k in controls:
                args = [obs,slices] if n==k==128 else []
                rows.extend(run(mode,n,k,worst,*args))
        smooth = list(smooth_refinement())
        output('smooth.csv','n steps_half continuum semidiscrete computed_amplitude space_error time_error euler_residual').writerows(smooth)
        output('convergence.csv','mode n steps_half dt_s t_s right_A_mg right_B_mg right_C_mg top_B_mg ordered_or_heat_A_mg L1_A_mg').writerows(rows)
        output('inference.csv','mode n steps_half peak_A_mg fit_dimensionless fit_m2_s projected_return_A_mg computed_return_A_mg residual_mg projected_top_B_mg computed_top_B_mg residual_B_mg status').writerows(inverse(rows))
    require(worst['analytical_integrals_mg']<1e-10,'Analytical comparisons')
    report=dict(cycles=len(rows)//2,worst=worst,smooth_orders=checks(rows,smooth),refusals=dict(refusals()))
    with (out/'audit.json').open('x',encoding='ascii') as f:
        json.dump(report,f,indent=2,allow_nan=False)
        f.write('\n')
    print(report)


if __name__=='__main__':
    main()
