"""Finite contact study. Usage: run.py NEW_OUTPUT JAVA_CLASSPATH PHASE_I_RESULTS."""
import csv
import math
import json
import hashlib
from pathlib import Path
import subprocess
import sys

CW, CI, L = 4180, 2060, 333600

def require(condition, reason):
    if not condition:
        raise ValueError(reason)

def rows(path):
    with path.open(encoding='utf-8', newline='') as stream:
        for row in csv.DictReader(stream):
            values = {k: float(v) for k, v in row.items() if k != 'case'}
            require(all(math.isfinite(v) for v in values.values()), 'Nonfinite ' + str(path.name))
            yield row.get('case'), values

def audit(root):
    inputs = dict(rows(root / 'inputs.csv'))
    require(set(inputs) == {'hot_0.0', 'hot_0.25', 'hot_1.0', 'hot_4.0', 'colder', 'limited'}, 'Missing case')
    traces = {name: [] for name in inputs}
    errors = {'mass_kg': 0, 'H_J': 0, 'sensible_J': 0, 'fusion_J': 0, 'preheat_J': 0,
              'partition_K': 0, 'partition_J': 0}
    for case, x in rows(root / 'contact.csv'):
        p = inputs[case]
        m, t, s, i = (p[c] for c in ('liquid_kg','liquid_C','ice_kg','ice_C'))
        w, u, b, j = (x[c] for c in ('liquid_kg','liquid_C','ice_kg','ice_C'))
        require(x['s'] == len(traces[case]), 'Missing time point')
        if p['preparation_s']:
            require(abs(t - (95 - 73*math.exp(-8*112/(CW*m)))) < 1e-8, 'Preheat')
            errors['preheat_J'] = max(errors['preheat_J'],abs(p['preheat_J'] - CW*m*(t-22)))
        elif p['preheat_J']:
            raise ValueError('Unexpected preheat')
        old = traces[case][-1] if traces[case] else p
        require(0 <= b <= old['ice_kg'] and w >= old['liquid_kg'] and
                0 <= u <= old['liquid_C'] + 1e-12 and old['ice_C'] <= j <= 0, 'Phase monotonicity')
        require(j == 0 or b == s, 'Premature melting')
        if x['s'] == 0 or p['G_W_K'] == 0:
            require((w, u, b, j) == (m, t, s, i), 'Flux without contact')
        h0 = CW*m*t + (CI*i - L)*s
        h = CW*w*u + (CI*j - L)*b
        errors['mass_kg'] = max(errors['mass_kg'], abs((w+b)-(m+s)))
        errors['H_J'] = max(errors['H_J'], abs(h-h0), abs(x['H_J']-h),abs(x['error_J']),
                            abs(CW*(m*t-w*u)-x['warming_J']-x['fusion_J']))
        errors['sensible_J'] = max(errors['sensible_J'], abs((j-i)*s*CI - x['warming_J']))
        errors['fusion_J'] = max(errors['fusion_J'], abs((s-b)*L - x['fusion_J']))
        traces[case].append(x)
    for name, trail in traces.items():
        require(len(trail) == 1201, 'Incomplete trace')
        end = trail[-1]
        p = inputs[name]
        if end['ice_kg'] == 0:
            require(p['ideal_ice_kg'] == 0 and abs(end['liquid_C']-p['ideal_C']) < 1e-10,
                    'Expected equilibrium mismatch')
        if name == 'limited':
            require(end['ice_kg'] >= p['ideal_ice_kg'] > 0, 'Insufficient energy must leave ice')
    cases = 0
    for _, x in rows(root / 'partition.csv'):
        c = x['water_kg']*CW
        cap = (.811*2010 + .179*4180 + .009*2030 + .001*1590)*x['butter_kg']
        require(abs(cap - x['charge_J_K']) < 1e-11 and x['butter_C'] == 4, 'Charge')
        f = .811*x['butter_kg']
        extra = f*x['L_J_kg']/52
        t = (c*x['water_C'] + (cap+extra)*4)/(c+cap+extra)
        if t > 36:
            t = (c*x['water_C'] + cap*4 - extra*32)/(c+cap)
        solid = f*max(0,36-t)/52
        errors['mass_kg'] = max(errors['mass_kg'], abs(solid-x['remaining_solid_kg']),
                                abs(f-x['fat_kg']),abs(f-solid-x['liquid_fat_kg']),
                                abs(f*32/52-x['initial_solid_kg']))
        errors['partition_K'] = max(errors['partition_K'], abs(x['limit_C']-t))
        errors['partition_J'] = max(errors['partition_J'],abs(x['error_J']),
                abs(x['transfer_J']-c*(x['water_C']-t)),abs(x['sensible_J']-cap*(t-4)),
                abs(x['fusion_J']-extra*min(32,t-4)))
        cases += 1
    require(cases == 16, 'Partition case count')
    for key, value in errors.items():
        require(value < (1e-12 if key.endswith('_kg') else 1e-8), key)
    return inputs, traces, errors

def melt_time(p, n, shrinking):
    # Simpson quadrature on the radius fraction. The mass differential cancels
    # the vanishing area in the constant-h shrinking-sphere alternative.
    m, t, s, i, g = (p[c] for c in ('liquid_kg','liquid_C','ice_kg','ice_C','G_W_K'))
    a, b = m*CW, s*CI
    q = (a*t+b*i)/L
    require(q > s and g > 0, 'No finite melt time')
    onset = a*b/(g*(a+b))*math.log(a*(t-i)/(a*t+b*i))
    def curve(r):
        x = s*(1-r**3)
        return 3*s*(m+x)/(q-x) * (1 if shrinking else r*r)
    terms = [curve(k/n) * (1 if k in (0,n) else 4 if k%2 else 2) for k in range(n+1)]
    return onset, onset + CW/g*math.fsum(terms)/(3*n)

def benchmark(root, inputs, traces):
    # Independent explicit heat-increment discretisation. Approximate heat absorbed
    # over uniform steps, spanning phase onset. Test convergence to the Core value.
    with (root / 'convergence.csv').open('x', newline='', encoding='utf-8') as stream:
        w = csv.writer(stream, lineterminator='\n')
        w.writerow(['dt_s','at_s','explicit_J','core_J','absolute_error_J'])
        p, ref = inputs['hot_1.0'], traces['hot_1.0'][90]
        m, t, s, i, g = (p[c] for c in ('liquid_kg','liquid_C','ice_kg','ice_C','G_W_K'))
        expected = ref['warming_J'] + ref['fusion_J']
        last = math.inf
        for k in (1,2,4,8,16,32,64):
            energy = 0.
            for _ in range(45*k):
                melt = max(0,energy + s*CI*i)/L
                require(melt < s, 'Convergence test is for two phases')
                liquid = (CW*m*t - energy)/((m + melt)*CW)
                solid = min(0,i + energy/(s*CI))
                energy += 2/k*g*(liquid-solid)
            error = abs(energy-expected)
            require(error < last, 'Explicit refinement failed')
            last = error
            w.writerow([2/k,90,format(energy,'.10f'),format(expected,'.10f'),format(error,'.10f')])
        require(last < 1, 'Discretisation error over 1 J')
    with (root / 'timing.csv').open('x', newline='', encoding='utf-8') as stream:
        w = csv.writer(stream, lineterminator='\n')
        w.writerow(['case','start_melt_s','first_zero_sample_s','constant_G_s','shrinking_area_s',
                    'quadrature_change_s','Bi_1','Bi_125','constant_cp_rise_J','variable_cp_rise_J',
                    'core_limit_C','alternate_limit_C'])
        for name, p in inputs.items():
            if p['G_W_K'] == 0 or p['ideal_ice_kg'] > 0:
                continue
            onset, fixed = melt_time(p,384,False)
            _, shrink = melt_time(p,384,True)
            change = max(abs(melt_time(p,96,k)[1]-t) for k,t in [(False,fixed),(True,shrink)])
            require(change < 1e-4, 'Sensitivity quadrature')
            first = next(r['s'] for r in traces[name] if r['ice_kg']==0)
            require(first-1 < fixed <= first, 'Full melt outside sample bracket')
            m,t,s,i,g = (p[c] for c in ('liquid_kg','liquid_C','ice_kg','ice_C','G_W_K'))
            def bi(n):
                r = (3*s/(4*math.pi*916.89*n))**(1/3)
                return g/(12*math.pi*n*r*2.2196)
            # Choi and Okos integration and Harvey fusion value, same liquid capacity.
            warming = -s*(2062.3*i + 6.0769*i*i/2)
            alt = (m*CW*t-warming-s*333400)/((m+s)*CW)
            w.writerow([name,format(onset,'.8f'),int(first)] +
                [format(v,'.8g') for v in (fixed,shrink,change,bi(1),bi(125),-s*i*CI,warming,p['ideal_C'],alt)])

def viewer(root,inputs,traces):
    keys = ('liquid_kg','liquid_C','ice_kg','ice_C','warming_J','fusion_J','error_J')
    payload = dict(inputs=inputs, traces={k:[[r[key] for key in keys] for r in trail]
                                          for k,trail in traces.items()},
                   limits=[r for _,r in rows(root / 'partition.csv')],
                   timing=dict(rows(root / 'timing.csv')),
                   hashes={file.name:hashlib.sha256(file.read_bytes()).hexdigest()
                           for file in sorted(root.glob('*.csv'))})
    serialized = json.dumps(payload,separators=(',',':'),allow_nan=False)
    template = Path(__file__).with_name('view.template').read_text(encoding='utf-8')
    with (root / 'Phase.html').open('x',encoding='utf-8',newline='\n') as stream:
        stream.write(template.replace('__PHASE_DATA__',serialized))

def main():
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    root, cp = Path(sys.argv[1]).resolve(), sys.argv[2]
    # The uniform water/charge assay needs no historical recording.
    root.mkdir(parents=True, exist_ok=False)
    subprocess.run(['java','-cp',cp,'HeatContactStudy',str(root)],check=True)
    inputs, traces, errors = audit(root)
    benchmark(root, inputs, traces)
    viewer(root, inputs, traces)
    with (root / 'checks.txt').open('x',encoding='utf-8',newline='\n') as stream:
        print('PASS 6 phase pairs, 7206 times, 16 partition limits. No physical validation.',file=stream)
        print('Maximum numerical discrepancies',file=stream)
        for k,v in errors.items():
            print(k,format(v,'.8g'),file=stream)
        print('PASS explicit step refinement and melt time quadrature.',file=stream)

if __name__ == '__main__':
    main()
