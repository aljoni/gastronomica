"""Repeat the one-way thermal intervention and the independent chamber experiments."""
import csv
from collections import defaultdict
import hashlib
import math
import runpy
from pathlib import Path
import subprocess
import sys

SOURCES = {
    'batch.gast': '2a7ffa8bf3f0902c7c319abcc6e275b66bc8092b4b1c000def7cc311c8eb1230',
    'loaded.gko': '1fc55a8e8cb836fb6f3b88f10c2dface3ec477ff9484565197bbb399ef0d12c5',
    'closed.csv': '79384f6b8e9acd47bf854f1f02fac5a4ce9db2fc9be599b3c7f7e26f4cfde816',
    'opened.csv': '2e8d3d4981f611e93b19468786ce21472a70b504b5a151fb6cb4081d0b49761b'
}


def require(ok, context):
    if not ok:
        raise ArithmeticError(context)


def read(folder, file):
    with (folder / (file + '.csv')).open(encoding='utf8') as f:
        for row in csv.DictReader(f):
            for k in row.keys() - {'source','mode','stage','response','arm'}:
                row[k] = float(row[k])
                require(math.isfinite(row[k]), k)
            yield row


def condensed(x):
    w,p,l = x['water_kg'],x['protein_kg'],x['fat_kg']
    return w/997+p/1330+l/925+(x['mass_kg']-w-p-l)/1550


def verify(folder, log):
    """Reconstruct occupation and pressure from the exported inventories."""
    limits = {'kg':1e-10,'J':1e-4,'m3':1e-16,'pressure_Pa':1e-7,
              'pocket_kg':1e-17,'pocket_J':1e-9,'porosity':1e-10,'C':1e-8}
    errors = {k:0 for k in limits}

    def check(k, x):
        require(abs(x)<limits[k], (k,x))
        errors[k] = max(errors[k],abs(x))

    raw = {r['source']:r for r in read(folder,'volume')}
    for r in raw.values():
        check('m3',r['condensed_m3']-condensed(r))
    for k in 'mass_kg water_kg protein_kg fat_kg catalogue_m3 condensed_m3'.split():
        check('kg' if k.endswith('kg') else 'm3',
              raw['combined'][k]-sum(raw[i][k] for i in ['egg','flour','milk']))
    batch = raw['prepared']
    require(batch['condensed_m3']>batch['catalogue_m3'],'lost volume discrepancy')
    print('Occupied volume minus catalogue, mL',file=log)
    for k,r in raw.items():
        print(k,'%.9f'%((condensed(r)-r['catalogue_m3'])*1e6),file=log)

    traces = defaultdict(dict)
    def key(r):
        return (r['response'],int(r['cells']),int(r['hz']),r['arm'])

    times = sorted(set(range(0,1201,5))|set(range(480,601)))
    for x in read(folder,'columns'):
        series = traces[key(x)]
        require(x['s'] not in series,'duplicate output')
        series[x['s']]=x
        check('kg',batch['mass_kg']+x['condensed_kg']-x['evaporated_kg']-x['mass_kg'])
        check('J',x['initial_J']+x['low_J']+x['high_J']+x['conversion_J']-x['vapor_J']-x['stored_J'])
        check('kg',x['residual_kg'])
        check('J',x['residual_J'])
        check('porosity',x['peak_excess'])
        check('m3',x['total_m3']-x['depth_m']*math.pi*.032**2)
        require(0<=x['water_kg']<=x['mass_kg'] and 0<=x['mean_support']<=1,'invalid column')
        if x['s']==0:
            check('m3',x['total_m3']-condensed(batch))
        if x['response']=='RELAXED':
            check('m3',x['total_m3']-x['condensed_m3'])
    require(len(traces)==18 and all(list(s)==times for s in traces.values()),'incomplete columns')
    fields = defaultdict(list)
    for f in read(folder,'fields'):
        require(f['total_m3']>0 and 0<=f['porosity']<=1 and 0<=f['support']<=1,'invalid cell')
        check('m3',f['condensed_m3']-condensed(f))
        check('porosity',1-condensed(f)/f['total_m3']-f['porosity'])
        fields[key(f),f['s']].append(f)
    require(len(fields)==18*22,'missing profile')
    for (k,t),values in fields.items():
        tr=traces[k][t]
        require([v['cell'] for v in values]==list(range(k[1])),'invalid material order')
        left=0
        for v in values:
            width=v['total_m3']/(math.pi*.032**2)
            require(abs(v['z_m']-left-width/2)<1e-12,'invalid depth')
            left+=width
        for name in ['mass_kg','water_kg','condensed_m3','total_m3']:
            check(name.split('_')[-1],math.fsum(v[name] for v in values)-tr[name])
        e=math.fsum(v['temp_C']*v['capacity_JK'] for v in values)
        check('J',e-tr['stored_J'])
        check('C',e/math.fsum(v['capacity_JK'] for v in values)-tr['mean_C'])
    print('Independent reconstruction, 18 columns, 396 profiles, 8800 cells.',file=log)
    comparisons=[]
    for (law,n,hz,arm),a in traces.items():
        if arm!='closed':
            continue
        b=traces[law,n,hz,'opened']
        for t in times:
            if t<=480:
                require(all(a[t][k]==b[t][k] for k in a[t] if k!='arm'),'divergent prehistory')
        def delta(t,k):
            return b[t][k]-a[t][k]
        peak=min(times,key=lambda t:delta(t,'centre_C'))
        comparisons.append([law,n,hz,delta(500,'centre_C'),peak,delta(peak,'centre_C'),
                            a[1200]['mass_kg']*1000,delta(1200,'mass_kg')*1000,
                            a[1200]['depth_m']*1000,delta(1200,'depth_m')*1000,
                            max(a[1200]['peak_excess'],b[1200]['peak_excess'])])

    groups=defaultdict(list)
    for r in read(folder,'chambers'):
        groups[r['mode'],int(r['hz'])].append(r)
    require(len(groups)==18,'chamber protocols')
    for (mode,hz),series in groups.items():
        expected=list(range(361))
        if mode=='release':
            expected.insert(181,180)
        require([r['s'] for r in series]==expected,'chamber times')
        initial=series[0]
        p=101325
        before=initial
        for r in series:
            air,w,v,c,V,pa = (r[k] for k in ['air_kg','water_kg','vapor_kg','temp_C','gas_m3','pressure_Pa'])
            T=c+273.15
            require(air>0 and 0<=v<=w and V>0 and 20-1e-10<=c<=80+1e-10,'invalid pocket')
            check('pressure_Pa',pa-(287.05*air+461.5*v)*T/V)
            ps=611.21*math.exp((18.678-c/234.5)*c/(257.14+c))
            check('pocket_kg',v-min(w,ps*V/(461.5*T)))
            check('pocket_kg',initial['air_kg']-air-r['out_air_kg'])
            check('pocket_kg',initial['water_kg']-w-r['out_vapor_kg'])
            delta=V-1e-6
            if mode in ['rigid','release']:
                check('m3',delta)
                work=elastic=0
            else:
                k=p if mode=='elastic' else 0
                check('pressure_Pa',pa-p-k*delta/1e-6)
                work=p*delta
                elastic=(pa-p)*delta/2
            check('pocket_J',work-r['work_J'])
            check('pocket_J',elastic-r['spring_J'])
            # Gas internal energy from H - pV. The liquid reservoir has its own moving boundary.
            h=(w-v)*4180*c+1006*air*c+v*(2500900+1735*c)
            check('pocket_J',h-pa*V-r['fluid_J'])
            check('pocket_J',initial['fluid_J']+r['heat_J']-work-elastic-r['out_J']-h+pa*V)
            if r['stage']=='vent':
                check('pressure_Pa',pa-p)
                check('pocket_kg',r['out_vapor_kg']-v*math.log(before['air_kg']/air))
                check('pocket_J',1006*c*r['out_air_kg']+(2500900+1735*c)*r['out_vapor_kg']-r['out_J'])
            elif hz==1 and r['s']>0:
                check('pocket_J',r['heat_J']-before['heat_J']-r['G_WK']*(r['reservoir_C']-c))
            before=r
        print(mode,hz,'at 180 s before release', '%.5f C  %.6f mL  %.5f kPa'%
              (series[180]['temp_C'],series[180]['gas_m3']*1e6,series[180]['pressure_Pa']/1000),file=log)
    for k,x in errors.items():
        print('Peak discrepancy', k,'%.8g'%x,file=log)
    return comparisons


def run(dest,classpath,phase1):
    source=phase1/'oven'
    for name,digest in SOURCES.items():
        require(hashlib.sha256((source/name).read_bytes()).hexdigest()==digest,
                'Supply original Phase I oven source '+name)
    dest.mkdir(parents=True)
    subprocess.run(['java','-Xmx256m','-cp',classpath,'BatterStudy',str(dest),str(source)],check=True)
    with (dest/'audit.txt').open('x',encoding='utf8',newline='\n') as report:
        scores=verify(dest,report)
    with (dest/'doors.csv').open('x',encoding='utf8',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow('response cells hz centre_gap_500_K peak_s min_centre_gap_K closed_final_g gap_g closed_depth_mm gap_mm peak_excess'.split())
        w.writerows(scores)
    runpy.run_path(str(Path(__file__).with_name('view.py')))['render'](dest)
    print('Volume and pressure study passed 9 door comparisons and 18 chamber controls.')


if __name__=='__main__':
    run(Path(sys.argv[1]),sys.argv[2],Path(sys.argv[3]))
