"""Independent algebra, integration checks and matched comparisons on drying records."""
import csv
import math
import sys
from collections import defaultdict
from pathlib import Path


def check(ok, message):
    if not ok:
        raise ValueError(message)


def rows(folder, name):
    with (folder/(name+'.csv')).open(encoding='utf8', newline='') as data:
        yield from csv.DictReader(data)


def read(item):
    data = {k:float(v) for k,v in item.items() if k not in ('case','region','law') and v}
    check(all(map(math.isfinite, data.values())), 'Nonfinite observation')
    return data


def near(a,b,tol=1e-10):
    check(abs(a-b)<=tol, f'{a} versus {b} exceeds {tol}')


def analyses(folder):
    history = list(rows(folder,'lab'))
    check(len({r['case'] for r in history})==12 and all(r['matches']=='true' for r in history),
          'Lab byte comparison')
    check(not list(rows(folder,'limits')), 'Investigate incomplete trials before accepting new references')
    trajectory = defaultdict(list)
    ref = {}
    meta = {}
    mass = water = energy = 0.
    for r in rows(folder,'trace'):
        case, law = r['case'],r['law']
        t = read(r)
        trace = trajectory[case]
        near(t['s'],len(trace)*(120 if t['pan_C']==53 else 10))
        trace.append(t)
        ref[case] = r
        meta[case] = (law,r['region'])
        start = trace[0]
        out = t['evap_g']-t['cond_g']
        mass_err = (start['mass_g']-t['mass_g']-out)/1000
        water_err = (start['water_g']-t['water_g']-out)/1000
        energy_err = start['stored_J']+t['base_J']+t['air_J']+t['conversion_J']-t['vapor_J']-t['stored_J']
        near(t['error_J'], energy_err, 1e-8)
        near(t['error_kg'], mass_err, 1e-16)
        mass = max(mass,abs(mass_err))
        water = max(water,abs(water_err))
        energy = max(energy,abs(energy_err))
        v = t['volume_ml']
        near(v,t['area_cm2']*t['depth_mm']/10)
        near(v,t['condensed_ml']+t['pore_ml']-t['deficit_ml'])
        near(t['pore_ml']/v,t['transport_pore_fraction'])
        near(t['density_kg_m3'],1000*t['mass_g']/v)
        near(t['contact_cm2'],t['area_cm2'])
        near(out/start['water_g'],t['water_loss'])
        check(0<=t['steam_g']<=t['evap_g']+1e-12, 'Double counted steam')
        check(0<t['mass_g'] and 0<=t['water_g']<=t['mass_g'], 'Inventory')
        if law in ('fixed','half','ideal'):
            near(v,start['volume_ml']-out*dict(fixed=0,half=.5,ideal=1)[law],3e-9)
        if law=='pinned':
            near(t['area_cm2'], start['area_cm2'])
        if law in ('free','soft','resistant'):
            near(t['restraint'],0)
        if law=='similar':
            near(t['depth_mm']/start['depth_mm'],(v/start['volume_ml'])**(1/3))
    check(mass<1e-12 and water<1e-12 and energy<1e-6, 'External balance')
    final = list(rows(folder,'summary'))
    check(len(trajectory)==len(final)==90 and len({r['case'] for r in final})==90,'Trial inventory')
    for r in final:
        check(r==ref[r['case']], 'Endpoint mismatch')
        near(float(r['s']),10800 if r['pan_C']=='53' else 600)
    cells = defaultdict(list)
    for r in rows(folder,'profiles'):
        t = read(r)
        cellset = cells[(r['case'],t['s'])]
        near(t['i'],len(cellset))
        cellset.append(t)
    check(len(cells)==234,'Profile inventory')
    for (case,s), items in cells.items():
        rec = next(t for t in trajectory[case] if t['s']==s)
        near(rec['cells'],len(items))
        for field in ('water_g','mass_g','condensed_ml'):
            near(rec[field],sum(t[field] for t in items))
        x = 0.
        area = rec['area_cm2']
        for t in items:
            near(t['center_mm'],x+.5*t['width_mm'])
            x += t['width_mm']
            v = area*t['width_mm']/10
            near(v,t['condensed_ml']+t['signed_void_ml'])
            near(t['porosity'],max(0,t['signed_void_ml']/v))
            if 'mismatch' in t:
                near(t['volume_ratio'],math.exp(3*t['preferred_log_stretch']))
                near(t['mismatch']+t['preferred_log_stretch'],
                     .5*math.log(area/trajectory[case][0]['area_cm2']))
        near(x,rec['depth_mm'])

    # Reconstruct the latent and sensible parts of net vapour enthalpy.
    # hv(T) = 2500900 + 1735*T, including negative incoming contributions.
    def save(name,header,records):
        with (folder/(name+'.csv')).open('x',encoding='utf8',newline='') as stream:
            w = csv.writer(stream,lineterminator='\n')
            w.writerow(header.split(','))
            w.writerows(records)

    totals = []
    for temp in (53,184):
        for law in ('fixed','half','ideal','free','similar','pinned'):
            trials = [trajectory[f'{r}_{temp}_{law}'] for r in ('thin','thick','dome')]
            for sec in ([0,600,10800] if temp==53 else [0,600]):
                a = [next(t for t in tr if t['s']==sec) for tr in trials]
                def total(field):
                    return sum(t[field] for t in a)
                net = (total('evap_g')-total('cond_g'))/1000
                sensible = (total('vapor_J')-2500900*net)*4180/1735
                fields = ['mass_g','water_g','volume_ml','area_cm2','pore_ml','deficit_ml',
                          'evap_g','cond_g','steam_g','internal_liquid_g','internal_vapor_g',
                          'base_J','air_J','stored_J','conversion_J','vapor_J']
                totals.append([temp,law,sec,*[total(k) for k in fields],sensible,total('vapor_J')-sensible,
                               *[t['depth_mm'] for t in a]])
    save('egg','pan_C,law,s,'+','.join(fields)+',sensible_J,latent_J,thin_mm,thick_mm,dome_mm',totals)
    delta = []
    for case,tr in trajectory.items():
        law,region = meta[case]
        if law!='free' or len(case.split('_'))!=5:
            continue
        base = trajectory[f"{region}_{int(tr[0]['pan_C'])}_free"]
        metrics = ('water_g','depth_mm','mean_C','top_C','area_cm2')
        diffs = [max(abs(a[k]-b[k]) for a,b in zip(base,tr)) for k in metrics]
        delta.append([case,*diffs])
    check(len(delta)==32,'Refinement inventory')
    save('refinement','case,'+','.join('max_difference_'+k for k in metrics),delta)
    with (folder/'audit.txt').open('x',encoding='utf8',newline='\n') as out:
        print('Lab terminal checkpoints exactly matched',len(history),file=out)
        print('Completed trials',len(trajectory),file=out)
        print('Samples',sum(map(len,trajectory.values())),file=out)
        print('Profiles',len(cells),'cells',sum(map(len,cells.values())),file=out)
        print('Refinement comparisons',len(delta),file=out)
        print('Maximum absolute recomputed mass residual kg',format(mass,'.8e'),file=out)
        print('Maximum absolute recomputed water residual kg',format(water,'.8e'),file=out)
        print('Maximum absolute recomputed thermal residual J',format(energy,'.8e'),file=out)


if __name__=='__main__':
    analyses(Path(sys.argv[1]))
