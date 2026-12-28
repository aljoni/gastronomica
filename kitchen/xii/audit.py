"""Independent balance, droplet exchange and sensitivity checks using only the saved records."""
import csv
import math
import runpy
import sys
from collections import defaultdict
from pathlib import Path

RA, RV, ATM, ZERO = 287.05, 461.5, 101325, 273.15
G, CV, CL, HV = 9.80665, 1735, 4180, 2500900


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def saturation(t):
    theta = 1 - min(500., max(t, 273.16))/647.096
    terms = (-7.85951783, 1.84408259, -11.7866497, 22.6807411, -15.9618719, 1.80122502)
    return 22064000*math.exp(math.fsum(a*theta**b for a,b in
        zip(terms, (1,1.5,3,3.5,4,7.5)))/(1-theta))


def exchange(x, check):
    # Independent bisection, absolute temperature equations in degrees C.
    a,v,d = x['air_kg'],x['vapor0_kg'],x['water0_kg']
    g,t = x['gas0_K']-ZERO,x['drop0_K']-ZERO
    h = x['dt_s']*x['conductance_WK']
    lo,hi = -v,d
    for _ in range(95):
        n = .5*(lo+hi)
        ag = a*(1006-RA)+(v+n)*(CV-RV)
        ad = (d-n)*CL
        e = (ag-n*(CV-RV))*g+d*CL*t-n*(HV-RV*ZERO)
        f = d*CL*t-n*HV
        b = ad+n*CV+h
        tg = (e*b-ad*f)/(ag*b+ad*h)+ZERO
        td = (ag*f+h*e)/(ag*b+ad*h)+ZERO
        ts = min(500.,max(td,273.16))
        dp = saturation(ts)-(v+n)*RV*tg/x['volume_m3']
        if n < min(d, x['active_m2']*x['speed_ms']*x['dt_s']*dp/(RV*ts)):
            lo = n
        else:
            hi = n
    check('exchange_kg',n-x['transfer_kg'],1e-18)
    check('exchange_K',tg-x['gas_K'],1e-8)
    check('exchange_K',td-x['drop_K'],1e-8)
    check('exchange_J',x['phase_J']-n*(HV+CV*(td-ZERO)),1e-11)
    check('exchange_J',x['heat_J']-h*(td-tg),1e-11)


def frame(x,z,s,check):
    def delta(k):
        return x[k]-z[k]
    v,a,d,l = (x[k+'_mg'] for k in ('vapor','air','drop','film'))
    require(min(v,a,d,l)>=0 and x['volume_ml']>0,'Negative or empty state')
    tg = x['gas_C']+ZERO
    check('eos_Pa',x['gauge_Pa']+ATM-(a*RA+v*RV)*tg/x['volume_ml'],1e-6)
    check('thrust_N',x['thrust_N']-x['force_gauge_Pa']*s['pressure_mm2']*1e-6,1e-9)
    check('displacement_mm',x['upper_mm']-x['base_mm']-x['gap_gain_mm'],1e-10)
    check('volume_ml',delta('volume_ml')-s['pressure_mm2']*x['gap_gain_mm']*.001,1e-10)
    check('ambient_J',x['ambient_J']-ATM*delta('volume_ml')*1e-6,1e-10)
    check('water_mg',delta('vapor_mg')+delta('film_mg')+delta('drop_mg')+x['vapor_out_mg'],1e-9)
    check('air_mg',delta('air_mg')+x['air_out_mg']-x['air_in_mg'],1e-9)
    check('inventory_J',x['gas_J']-1e-6*(a*(1006*x['gas_C']-RA*tg)+v*(HV+CV*x['gas_C']-RV*tg)),1e-10)
    check('inventory_J',x['film_J']-(s['film_JK']+l*CL*1e-6)*x['film_C'],1e-10)
    check('inventory_J',x['drop_J']-d*CL*1e-6*x['drop_C'],1e-10)
    check('inventory_J',x['backing_J']-s['backing_JK']*x['backing_C'],1e-10)
    q = 0.
    for k in ('film','drop'):
        flow = x[k+'_heat_J']+x[k+'_phase_J']
        q += flow
        check('node_J',delta(k+'_J')+flow-(x['backing_heat_J'] if k=='film' else 0),1e-7)
        check('phase_mg',delta(k+'_mg')+x[k+'_evaporated_mg']-x[k+'_condensed_mg'],1e-9)
    check('node_J',delta('gas_J')-q+x['work_J']+x['ambient_J']-x['enthalpy_J'],1e-7)
    check('node_J',delta('backing_J')+x['backing_heat_J'],1e-7)
    check('guided_J',sum(delta(k+'_J') for k in ('kinetic','gravity','elastic','damping','impact','fracture'))-x['work_J'],1e-7)
    impulse = x['internal_Ns']
    for k,load in [('upper',impulse),('lower',x['floor_Ns']-impulse)]:
        check('body_Ns',s[k+'_kg']*(delta(k+'_ms')+.001*G*x['ms'])-load-x[k+'_fixture_Ns'],1e-10)
    if d:
        check('spheres_mg',s['effective_count']*(4*math.pi/3)*x['radius_um']**3*1e-9-d,1e-10)
        check('area_mm2',x['geometric_mm2']-3000*d/x['radius_um'],1e-8)


def audit(dest):
    here = Path(__file__).resolve().parent
    worst = defaultdict(float)
    def check(key, diff, threshold):
        require(abs(diff)<threshold, f'{key} discrepancy {diff}')
        worst[key] = max(worst[key],abs(diff))
    def rows(file):
        with (dest/(file+'.csv')).open(encoding='utf8') as f:
            for x in csv.DictReader(f):
                require(None not in x and None not in x.values(),'Malformed row')
                yield {k:v if k in ('case','setting','order','model','support','area','thermal','reason')
                       else float(v) for k,v in x.items()}
    inputs = {x['case']:x for x in rows('inputs')}
    traces = defaultdict(list)
    for x in rows('trace'):
        key = x['case']
        traces[key].append(x)
        require(all(math.isfinite(q) for q in list(x.values())[1:]),'Nonfinite trace')
        check('spacing_ms',x['ms']-.05*(len(traces[key])-1),1e-10)
        frame(x,traces[key][0],inputs[key],check)
    require(len(traces)==len(inputs)==49,'Trace missing')
    failed = list(rows('limits'))
    require(len(failed)==10 and all(x['case'].startswith('leak_frozen') and abs(x['last_gauge_Pa'])<.001
            and x['reason']=='No pressure root within 90 trials' for x in failed),'Unexpected limit')
    finished = list(rows('summary'))
    require(len(finished)==167 and len({x['case'] for x in finished+failed})==177,'Grid incomplete')
    for x in finished:
        if x['case'] in traces:
            seq=traces[x['case']]
            require(len(seq)==201,'Missing frame')
            check('sample_Pa',seq[20]['gauge_Pa']-x['gauge_1ms_Pa'],1e-9)
    for c,h in [('closed','twin'),('surface_area','surface_speed'),('cloud_area','cloud_speed')]:
        for a,b in zip(traces[c],traces[h]):
            for k in a:
                if k not in ('case','radius_um','geometric_mm2','active_mm2'):
                    require(a[k]==b[k],f'Broken invariance {c} {h} {k}')
    events = {(x['case'],i):x[field] for x in finished for i,field in enumerate(('first_ms','second_ms'))
              if x[field]>=0}
    for x in rows('failures'):
        stamp = events.pop((x['case'],int(x['tie'])))
        require(x['prior_N']<=x['limit_N']<x['demand_N'] and x['loss_J']>=0,'Invalid tie event')
        check('tie_ms',x['ms']-stamp,1e-10)
    require(not events,'Unreported failure')
    samples=list(rows('exchange'))
    require(len(samples)==21,'Missing exchanges')
    for x in samples:
        exchange(x,check)
    require((dest/'direct.csv').read_bytes()==(dest/'restarted.csv').read_bytes()
            and len(list(rows('direct')))==32,'Restart discrepancy')
    aliases = {(x['steps'],x['model'],round(x['ms'],5)):x for x in rows('alias')}
    require(len(aliases)==32,'Inversion incomplete')
    for steps in (4000,16000):
        a,b = [aliases[steps,k,1.] for k in ('leak','leak_film')]
        check('one_match_Pa',a['gauge_Pa']-b['gauge_Pa'],1e-5)
        require(abs(a['drop_C']-b['drop_C'])>20,'Aliased thermal histories lost')
    runpy.run_path(str(here/'sensors.py'))['analyse'](dest)
    runpy.run_path(str(here/'radial.py'))['solve'](dest)
    with (dest/'audit.txt').open('x',encoding='utf8',newline='\n') as out:
        print('COMPUTATIONAL CHECKS ONLY',file=out)
        print('Completed',len(finished),'limits',len(failed),'trace cases',len(traces),
              'frames',sum(map(len,traces.values())),'failure events',len(list(rows('failures'))),file=out)
        print('21 constant-volume exchanges, 3 invariances, 16 fresh-process restores, 2 single-sample inversions',file=out)
        print('Maximum absolute discrepancies from saved data',file=out)
        for key in sorted(worst):
            print(key,format(worst[key],'.6g'),file=out)


if __name__=='__main__':
    audit(Path(sys.argv[1]))
