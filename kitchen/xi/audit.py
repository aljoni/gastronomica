"""Offline independent balances and independent single and dual fixed-volume phase solvers. Python 3.9+."""
import argparse
import csv
import math
from collections import defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
RA, RV, REF, ATM, G = 287.05, 461.5, 273.15, 101325, 9.80665


def require(value, message):
    if not value:
        raise ValueError(message)


def rows(path):
    with path.open(encoding='utf8', newline='') as f:
        for r in csv.DictReader(f):
            require(None not in r and None not in r.values(), f'Malformed record in {path.name}')
            yield r


def numbers(r):
    v = {k:float(x) for k,x in r.items() if k not in ('case','support')}
    require(all(map(math.isfinite, v.values())), 'Nonfinite record')
    return v


def saturation(t):
    z = 1-t/647.096
    p = sum(c*z**e for c,e in zip((-7.85951783,1.84408259,-11.7866497,22.6807411,-15.9618719,1.80122502),
                                  (1,1.5,3,3.5,4,7.5)))
    return 22064000*math.exp(p*647.096/t)


def gas(a, v, t):
    return a*(1006*(t-REF)-RA*t) + v*(2674400+1735*(t-REF-100)-RV*t)


def isolated(test, source):
    # Re-solve 200 steps by scalar bisection at fixed volume, with neither
    # conductive path. Eliminate Ti from the latent balance and Tg from gas U.
    # The initial film is dry. The upper bound permits only net condensation here.
    t, i = source['gas_C']+REF, source['interface_C']+REF
    a, v, vol = source['air_kg'], source['vapor_kg'], source['volume_m3']
    initial = v
    ci = .05
    for _ in range(200):
        lo, hi = 0., v/4
        for _ in range(60):
            dl = (lo+hi)/2
            rem = v-dl
            heat = ci+4180*(initial-v)
            surface = (i*heat+dl*(2500900+2445*REF))/(heat+2445*dl)
            # Condensing dl transfers its full interface enthalpy from the gas.
            target = gas(a,v,t) - dl*(2500900+1735*(surface-REF))
            temp = REF + (target-gas(a,rem,REF))/((1006-RA)*a+(1735-RV)*rem)
            demand = 5e-6*source['active_m2']*(RV*rem*temp/vol-saturation(min(surface,500)))/(RV*surface)
            if demand > dl:
                lo = dl
            else:
                hi = dl
        t, i, v = temp, surface, rem
    require(abs(test['interface_C']+REF-i)<1e-8 and abs(test['gas_C']+REF-t)<1e-8 and
            abs(test['pressure_Pa']-(a*RA+v*RV)*t/vol)<1e-5 and abs(test['liquid_kg']-initial+v)<1e-14,
            'Independent fixed-volume solution differs')


def dual(seq):
    # Independent fixed-volume check using two simultaneous mass residuals
    # and a numerical 2 by 2 Jacobian. Here positive mass means condensation.
    z = seq[0]
    a,v,vol = z['air_kg'],z['vapor_kg'],z['volume_m3']
    t,i = z['gas_C']+REF,z['interface_C']+REF
    l = d = 0.0
    for j in range(1,201):
        c = .05+4180*l
        energy = gas(a,v,t)+4180*d*(t-REF)

        def residual(e,s):
            w = v-e-s
            film = (i*c+e*(2500900+2445*REF))/(c+2445*e)
            target = energy-e*(2500900+1735*(film-REF))
            temp = REF+(target-gas(a,w,REF))/((1006-RA)*a+(1735-RV)*w+4180*(d+s))
            de = 5e-6*z['active_m2']*(RV*w*temp/vol-saturation(film))/(RV*film)
            ds = 5e-6*z['mist_active_m2']*(w/vol-saturation(temp)/(RV*temp))
            return e-max(-l,de),s-max(-d,ds),film,temp

        e = s = 0.
        h = 1e-14
        for _ in range(12):
            u,w,film,temp = residual(e,s)
            if max(abs(u),abs(w))<1e-20:
                break
            a11,a21 = residual(e+h,s)[:2]
            a12,a22 = residual(e,s+h)[:2]
            a11,a21,a12,a22 = (a11-u)/h,(a21-w)/h,(a12-u)/h,(a22-w)/h
            det = a11*a22-a12*a21
            e -= (a22*u-a12*w)/det
            s -= (a11*w-a21*u)/det
        else:
            raise ValueError('Dual solver iteration limit')
        v,l,d,i,t = v-e-s,l+e,d+s,film,temp
        if j%10==0:
            r = seq[j//10]
            require(abs(r['pressure_Pa']-(RA*a+RV*v)*t/vol)<1e-4 and
                    abs(r['gas_C']+REF-t)<1e-7 and abs(r['interface_C']+REF-i)<1e-7 and
                    abs(r['liquid_kg']-l)<1e-14 and abs(r['mist_kg']-d)<1e-14,'Dual solution')


def sites(root,by_name):
    # Counterfactual geometry, never used to advance the state.
    with (root/'sites.csv').open('x',encoding='utf8',newline='') as f:
        writer = csv.writer(f,lineterminator='\n')
        writer.writerow('case ms mass_kg assumed_area_m2 implied_radius_m implied_count implied_number_per_m3'.split())
        for name in ('probe_both','both','cold_both'):
            for j in (1,2,10,20,100,200):
                r = by_name[name][j]
                d, area = r['mist_kg'], r['mist_active_m2']
                if d>0:
                    radius = 3*d/(1000*area)
                    n = area/(4*math.pi*radius**2)
                    writer.writerow([name,r['ms'],d,area,radius,n,n/r['volume_m3']])


def trace_checks(d, seq, projection):
    start = seq[0]
    ml, mu = d['lower_kg'], d['upper_kg']
    last = start
    require(len(seq)==201 and start['ms']==0, 'Sampling')
    for j,r in enumerate(seq):
        a,v,l = r['air_kg'],r['vapor_kg'],r['liquid_kg']
        t,i,w = (r[k]+REF for k in ('gas_C','interface_C','wall_C'))
        V,b,g = r['volume_m3'],r['base_m'],r['gap_m']
        elapsed = r['ms']/1000
        require(abs(elapsed-d['steps']*d['dt_s']*j/200)<1e-12, 'Sample clock')
        require(min(a,v,l,b,g,r['mist_kg'],r['floor_N'],r['contact_N'],r['port_m2'])>=0 and V>0 and
                273.16<=min(t,i,w)<=max(t,i,w)<=500, 'Domain')
        require(abs(a+r['air_out_kg']-r['air_in_kg']-start['air_kg'])<1e-16 and
                abs(v+l+r['vapor_out_kg']+r['mist_kg']+r['mist_out_kg']-start['vapor_kg'])<1e-16 and
                abs(r['mist_kg']+r['mist_out_kg']+r['mist_evaporated_kg']-r['mist_condensed_kg'])<1e-16 and
                abs(l+r['evaporated_kg']-r['condensed_kg'])<1e-16, 'Species')
        require(abs(r['pressure_Pa']-(RA*a+RV*v)*t/V)<1e-7 and
                abs(r['thrust_N']-r['gauge_Pa']*d['area_m2'])<1e-9 and
                abs(V-start['volume_m3']-r['area_m2']*r['gap_gain_m'])<1e-17 and
                abs(r['surface_ratio']-RV*v*t/V/saturation(i))<1e-11 and
                abs(r['saturation']-RV*v*t/V/saturation(t))<1e-11, 'Pressure or surface')
        require(abs(r['lid_rise_m']-b-g+start['base_m']+start['gap_m'])<1e-13 and
                b*r['floor_N']==g*r['contact_N']==0 and int(r['mask'])|int(last['mask'])==int(r['mask']),
                'Kinematics and contact')
        require(abs(ml*(r['base_ms']+G*elapsed)-r['floor_Ns']-r['lower_fixture_Ns']+r['internal_Ns'])<1e-10 and
                abs(mu*(r['upper_ms']+G*elapsed)-r['upper_fixture_Ns']-r['internal_Ns'])<1e-10, 'Impulse')
        q,h,u = r['heat_J'],r['backing_heat_J'],r['phase_J']
        # Latent and transferred sensible enthalpy should give the signed total
        # with the model's temperature-dependent hv and hl, even over repeated cycles.
        require(abs(u-2500900*(r['evaporated_kg']-r['condensed_kg'])-
                    1735/4180*(u-r['latent_J']))<1e-8, 'Latent partition')
        mu_phase = r['mist_phase_J']
        require(abs(mu_phase-2500900*(r['mist_evaporated_kg']-r['mist_condensed_kg'])-
                    1735/4180*(mu_phase-r['mist_latent_J']))<1e-8,'Mist partition')
        require(abs(r['mist_kg']*4180*r['gas_C']-r['mist_J'])<1e-10 and
                abs(gas(a,v,t)-r['fluid_J'])<1e-10 and
                abs(r['fluid_J']-start['fluid_J']+r['mist_J']-start['mist_J']-q-u-r['enthalpy_J']+r['gauge_work_J']+ATM*(V-start['volume_m3']))<1e-8,
                'Gas balance')
        require(abs(d['wall_JK']*(r['wall_C']-start['wall_C'])+h-r['external_J'])<1e-8 and
                abs(d['surface_JK']*(r['interface_C']-start['interface_C'])+l*4180*r['interface_C']+q+u-h)<1e-8,
                'Solid and liquid balance')
        mask = int(r['mask'])
        k = 15000*projection  # ties keep their section in reduced pressure-area arms
        elastic = .5*k*((0 if mask&1 else .03/.010)+(0 if mask&2 else .05/.015))*r['gap_gain_m']**2
        mechanical = .5*(ml*r['base_ms']**2+mu*r['upper_ms']**2)+G*(ml*r['base_lift_m']+mu*r['lid_rise_m'])+elastic
        require(abs(mechanical-r['gauge_work_J']+r['impact_J']+r['fracture_J']+r['implicit_J'])<1e-8,
                'Solid work and losses')
        last = r
    for k in ('air_in_kg','air_out_kg','vapor_out_kg','condensed_kg','evaporated_kg','floor_Ns',
              'mist_out_kg','mist_condensed_kg','mist_evaporated_kg','mist_out_J',
              'implicit_J','impact_J','fracture_J'):
        require(all(x[k]<=y[k] for x,y in zip(seq,seq[1:])), 'Cumulative meter '+k)
    for k in ('gauge_Pa','base_lift_m','gap_gain_m','liquid_kg','mist_kg','mist_out_kg','heat_J','latent_J','mist_latent_J'):
        require(d[k]==last[k], 'Trace and summary '+k)


def verify(root):
    summary = list(rows(root/'summary.csv'))
    detailed = {}
    all_cases = set()
    for s in summary:
        d = numbers(s)
        require(d['max_error_J']<1e-8 and d['max_node_J']<1e-8 and d['max_air_kg']<1e-16 and
                d['max_water_kg']<1e-16 and d['max_error_Ns']<1e-10, 'All-step limits')
        key = (s['case'],s['dt_s'])
        require(key not in all_cases,'Duplicate trial')
        all_cases.add(key)
        if d['steps'] in (2000,12000) and not s['case'].startswith(('threshold_','split_')):
            detailed[s['case']] = d
    by_name = defaultdict(list)
    for r in rows(root/'trace.csv'):
        by_name[r['case']].append(numbers(r))
    require(len(all_cases)==117 and len(by_name)==37 and by_name.keys()==detailed.keys(),'Trial inventory')
    for name,seq in by_name.items():
        trace_checks(detailed[name],seq,detailed['nominal']['area_m2'])
    for a,b,key in (('probe_patch','probe_rates','mist_active_m2'), ('both','bare_mist','active_m2')):
        for x,y in zip(by_name[a],by_name[b]):
            require(all(x[k]==y[k] for k in x if k!=key),'Identical product or inactive control '+a)
    isolated(by_name['probe_surface'][20],by_name['probe_surface'][0])
    dual(by_name['probe_both'])
    controls = list(rows(root/'controls.csv'))
    require(len(controls)==18, 'Controls')
    for r in controls:
        x = numbers(r)
        require(abs(x['reference_Pa']-x['candidate_Pa'])<1e-6 and abs(x['gas_difference_K'])<1e-8 and
                abs(x['liquid_difference_kg'])<1e-16 and x['gap_difference_m']==x['base_difference_m']==0, 'Limits')
    failures = list(rows(root/'failures.csv'))
    require(all(float(x['prior_N'])<=float(x['limit_N'])<float(x['demand_N']) for x in failures),'Threshold')
    require(len(failures)==sum(float(s[k])>=0 for s in summary for k in ('first_ms','second_ms')), 'Failure log')
    require(not list(rows(root/'limits.csv')) and 'No mutation' in (root/'rejection.txt').read_text(),'Limits')
    require(len(list(rows(root/'direct.csv')))==18 and
            (root/'direct.csv').read_bytes()==(root/'restarted.csv').read_bytes(),'Continuations')
    sites(root,by_name)
    report = (f'{len(summary)} trajectories, {len(by_name)} detailed, {sum(map(len,by_name.values()))} frames.\n'
              f'{len(failures)} failed ties logged. Nine independent process restorations.\n'
              'Air, water, internal and external impulse, geometry, pressure, surface and gas ratios,\n'
              'three thermal balances, latent partition, solid work and contact checked from CSV.\n'
              'Independent fixed-volume scalar and two-variable solutions, IX and X limits passed.\n'
              'These checks establish computational consistency only.\n')
    with (root/'audit.txt').open('x', encoding='utf8', newline='\n') as f:
        f.write(report)
    print(report,end='')


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory',type=Path)
    verify(parser.parse_args().directory.resolve())
