"""Check ledgers, profiles and release work independently from the Java driver."""
from collections import Counter, defaultdict
import csv
import math
from pathlib import Path
import sys


HERE = Path(__file__).resolve().parent


def require(ok, label):
    if not ok:
        raise ValueError(label)


def near(a, b, abs_tol=1e-10):
    require(math.isclose(a, b, rel_tol=2e-11, abs_tol=abs_tol), (a, b))


def load(path):
    with path.open(newline='', encoding='utf-8') as f:
        for row in csv.DictReader(f):
            for key, val in row.items():
                if key not in ('case', 'regime', 'region', 'law'):
                    row[key] = float(val) if val else None
                    require(row[key] is None or math.isfinite(row[key]), key)
            yield row


def edge_work(arm, k, rigidity, q, cost):
    # Independent integration of the bending energy decrease less gravity and separation work.
    # Three Gauss-Legendre points integrate this quartic exactly.
    result = 0.
    offset = math.sqrt(.6)
    for xi, w in ((-offset, 5/9), (0., 8/9), (offset, 5/9)):
        x = (1+xi)*arm/2
        curvature = k-q*(arm-x)**2/(2*rigidity)
        lift = k*x*x/2 - q*x*x*(6*arm*arm-4*arm*x+x*x)/(24*rigidity)
        result += w*(rigidity*curvature*(k-curvature/2)-q*lift-cost)
    return arm*result/2


def audit(out):
    data = defaultdict(list)
    residuals = Counter()
    outside = 0
    for t in load(out/'trace.csv'):
        group = data[t['case']]
        step = 120 if t['pan_C']==53 else 10
        require(t['s']==step*len(group), 'time')
        group.append(t)
        start = group[0]
        outside += int(t['outside'])
        require((t['outside']==1)==(t['max_slope']>.2 or t['max_mismatch']>.1 or t['h_over_L']>.1), 'screen')
        for field in ('mass_g','water_g'):
            err = (start[field]-t[field]-t['net_export_g'])/1000
            residuals[field] = max(residuals[field],abs(err))
            near(err,0,1e-12)
        err = start['stored_J']+t['heat_J']+t['conversion_J']-t['vapor_J']-t['stored_J']
        near(err,t['error_J'],1e-8)
        near(err,0,1e-6)
        residuals['heat'] = max(residuals['heat'],abs(err))
        near(t['water_loss'],t['net_export_g']/start['water_g'])
        near(t['volume_ml'],t['area_cm2']*t['depth_mm']/10)
        near(t['volume_ml'],t['condensed_ml']+t['pore_ml']-t['deficit_ml'])
        near(t['area_cm2'],start['area_cm2']*t['stretch']**2)
        near(t['flat_cm2'],t['contact_fraction']*t['area_cm2'])
        near(t['length_mm'],t['span0_mm']*t['stretch'])
        near(t['load_Pa'],t['mass_g']*98.0665/t['area_cm2'])
        near(t['moment_N'],t['bending_Nm']*t['natural_inv_m'])
        require(0<t['mass_g'] and 0<=t['water_g']<=t['mass_g'], 'inventory')
        require(0<=t['contact_fraction']<=1 and min(t['edge_mm'],t['center_mm'])>=-1e-12, 'obstacle')
        require(t['free_Jm2']>=0 and t['flat_Jm2']>=t['free_Jm2']-1e-12, 'release energy')
        reactions = [t[k] for k in ('root_Nm','tip_Nm','distributed_Nm')]
        require(min(reactions)>=-1e-12, 'tensile reaction')
        err = sum(reactions)-t['load_Pa']*t['length_mm']/2000
        residuals['load'] = max(residuals['load'],abs(err))
        near(err,0)
        if t['regime']=='HELD':
            near(t['peak_mm'],0)
            near(t['stretch'],1)
        else:
            near(t['axial_Nm'],0)
            residuals['axial'] = max(residuals['axial'],abs(t['axial_Nm']))
            near(t['flat_Jm2']-t['free_Jm2'],t['natural_inv_m']*t['moment_N']/2)
    count = sum(map(len,data.values()))
    require(len(data)==102 and count==7752,'matrix size')
    require(list(load(out/'summary.csv'))==[x[-1] for x in data.values()], 'endpoints')
    old = {r['case']:r for r in load(HERE.parent/'drying/reference/summary.csv')}
    shared = data.keys() & old.keys()
    require(len(shared)==46,'shared endpoint count')
    for name in shared:
        t = data[name][-1]
        prior = old[name]
        for key in prior.keys() & t.keys():
            require(prior[key]==t[key], (name,key))
        near(t['coagulation'],prior['coagulated'])
    states = {(name,t['s']):t for name,line in data.items() for t in line}
    for (name,s),t in states.items():
        if name.endswith(('_short','_long','_weak','_stiff','_uniform')):
            parent = states[name.rsplit('_',1)[0]+'_free',s]
            for field in ('mass_g','water_g','volume_ml','heat_J','low_water','high_water','coagulation'):
                near(t[field],parent[field])
            if not name.endswith('_uniform'):
                near(t['natural_inv_m'],parent['natural_inv_m'])

    samples = Counter()
    for r in load(out/'profiles.csv'):
        key = (r['case'],r['s'])
        t = states[key]
        require(r['half_step']==samples[key], 'profile order')
        samples[key] += 1
        near(r['x_mm'],t['length_mm']*r['half_step']/64)
        y = r['lift_mm']
        require(-1e-10<=y<=t['peak_mm']+1e-10,'extrema')
        if r['half_step']==0:
            near(y,t['center_mm'])
        if r['half_step']==32:
            near(y,t['edge_mm'])
        if t['contact_fraction']>0 and r['half_step']<=32*t['contact_fraction']:
            near(y,0)
    require(len(samples)==608 and set(samples.values())=={33}, 'profiles')

    costs = defaultdict(list)
    for r in load(out/'adhesion.csv'):
        key = (r['case'],r['s'])
        t = states[key]
        near(t['edge_G_Jm2'], r['drive_Jm2'])
        u,k,d,q,cost = r['arm_mm']/1000,t['natural_inv_m'],t['bending_Nm'],t['load_Pa'],r['cost_Jm2']
        require(k>0 and r['net_drop_Jm']>=-1e-12, 'unsupported release')
        if cost==0:
            near(r['edge_mm'],t['edge_mm'])
        if 0<r['flat_fraction']<1:
            near(cost,r['front_G_Jm2'])
        if costs[key]:
            require(u<=costs[key][-1][1], 'monotonic release')
        costs[key].append((cost,u))
        err = r['net_drop_Jm']-edge_work(u,k,d,q,cost)
        near(err,0)
        residuals['work'] = max(residuals['work'],abs(err))
    require(len(costs)==240 and all([i for i,_ in items]==[0,.0001,.001,.01,.1,1] for items in costs.values()),
            'separation costs')

    beam = defaultdict(list)
    for b in load(out/'bench.csv'):
        beam[b['k_per_m']].append(b['node_error_mm'])
        require(b['limited']==0, 'beam limit')
        near(b['reaction_error_N'],0)
    require(len(beam)==7, 'benchmarks')
    for k,errors in beam.items():
        require(len(errors)==6 and errors[-1]<.008 and (k==0 or errors[-1]<errors[0]), 'beam discrepancy')

    with (out/'refinement.csv').open('x', encoding='utf-8',newline='') as f:
        write = csv.writer(f,lineterminator='\n').writerow
        fields = ('water_g','depth_mm','natural_inv_m','peak_mm','contact_fraction')
        write(['case','reference','different_regimes','outside_either']+['max_abs_'+k for k in fields])
        for key,line in data.items():
            if '_free_' in key:
                nominal = key.split('_free_')[0]+'_free'
                pairs = list(zip(line,data[nominal]))
                write([key,nominal,sum(a['regime']!=b['regime'] for a,b in pairs),
                       sum(bool(a['outside'] or b['outside']) for a,b in pairs)]+
                      [max(abs(a[k]-b[k]) for a,b in pairs) for k in fields])

    with (out/'audit.txt').open('x',encoding='utf-8',newline='\n') as f:
        print('Cases',len(data),'samples',count,'outside the geometric screen',outside,file=f)
        print('Overlapping parent endpoints',len(shared),'all shared fields identical',file=f)
        print('Half profiles',len(samples),'samples',sum(samples.values()),file=f)
        print('Positive-curvature release comparisons',sum(map(len,costs.values())),file=f)
        print('Discrete beam comparisons',sum(map(len,beam.values())),file=f)
        print('Maximum absolute discrepancies',file=f)
        for field,unit in zip(('mass_g','water_g','heat','axial','load','work'),('kg','kg','J','N/m','N/m','J/m')):
            print(field.split('_')[0],format(residuals[field],'.6e'),unit,file=f)
        print('Static probes do not feed back into transport. No experimental validation.',file=f)


if __name__=='__main__':
    audit(Path(sys.argv[1]))
