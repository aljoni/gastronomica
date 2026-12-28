"""Analytical volumes, limiting controls and non-probabilistic sensitivity checks."""
import csv, json, math, sys
from pathlib import Path

root=Path(sys.argv[1])


def read(name):
    with (root/(name+'.csv')).open(encoding='utf-8') as f:
        return [{k:(v if k in ('id','path') else float(v)) for k,v in row.items()} for row in csv.DictReader(f)]


def check(ok,detail):
    if not ok:
        raise ValueError(detail)


def axis(L,t,d):
    # Unit initial excess over oven, insulated symmetry plane to Robin wall.
    # Integrate the mode over the central pair of FV cells or full thickness.
    cp=.25*2010+.60*4180+.15*2030
    bi=20*L/.4
    fo=.4*t/(1000*cp*L**2)
    series=[]
    for i in range(50):
        a,b=i*math.pi,(i+.5)*math.pi
        for _ in range(60):
            z=(a+b)/2
            if z*math.tan(z)>bi:
                b=z
            else:
                a=z
        v=4*math.sin(z)/(2*z+math.sin(2*z))*math.exp(-z*z*fo)
        u=z*(d/L if d else 1)
        series.append(v*math.sin(u)/u)
    return math.fsum(series)


def ref(t,d):
    return 90-40*axis(.06,t,d)*axis(.04,t,d)**2


controls=read("controls")
trials=read("histories")
pairs={(r['id'],r['t_s']):r for r in trials}
check(len(pairs)==len(trials),'duplicate trials')
seen=set()
for r in controls:
    key=(r['id'],r['t_s'])
    check(key not in seen,('duplicate control',key))
    seen.add(key)
    if key in pairs:
        check(key[0]=='warm-up' and pairs[key]==r,('repeat mismatch',key))
    pairs[key]=r
reports={}
reports["residual_max_abs"]={}
for key,bound in [('residual_J',1e-5),('residual_oil_kg',1e-11),('residual_water_kg',1e-11),('residual_gravity_J',1e-10)]:
    peak=max(abs(r[key]) for r in controls+trials)
    check(peak<bound,(key,peak))
    reports['residual_max_abs'][key]=peak
for key in ('mean_C','center_C'):
    e=[]
    for r in (1,2,3):
        e.append(max(abs(pairs['sensible-'+str(r),t][key]-ref(t,.02/r if key=='center_C' else None))
                     for t in range(600,3601,600)))
    check(e[0]>e[1]>e[2] and e[-1]<.2,(key,e))
    reports['max_error_'+key]=e


def end(name,key='oil_g'):
    return pairs[name,10800][key]


for key in ('oil_g','center_C'):
    times=[end('dt-'+str(dt),key) for dt in (8.,4.,2.,1.,.5)]
    grid=[end(name,key) for name in ('marbled','marbled-refined','n3')]
    check(times[2]==grid[0],times)
    err=[abs(x-y) for x,y in zip(times,times[1:])]
    check(all(.46<x/y<.54 for x,y in zip(err[1:],err)),times)
    check(abs(grid[2]-grid[1])<abs(grid[1]-grid[0]),grid)
    reports[key]=dict(time_8_to_half_s=times,grids_1_2_3=grid)
for id in ('marbled','base','cap'):
    check(end(id)>0 and end(id+'-refined')>0,id)
for suffix in ('','-refined','-equal','-peak'):
    reports['base_minus_cap_g'+suffix]=end('base'+suffix)-end('cap'+suffix)
for name in ('K','a','plate','contact','latent','k','cup','mu'):
    reports[name+'_half_double_g']=[end(name+'-'+str(f)) for f in (.5,2.)]
for key in ('center_C','oil_g','mobile_g'):
    check(end('mu-0.5',key)==end('K-2.0',key) and end('mu-2.0',key)==end('K-0.5',key),key)
for name in ('warm-up','marbled'):
    row,=[r for r in controls if r['id']==name+'-first65']
    check(65<=row['center_C']<65.02,row)
    reports[name+'_at_first_65C']={k:row[k] for k in ('t_s','center_C','mean_C','oil_g','trapped_g','mobile_g')}
isolated=read('isolated')
for mode in ('peak','sfc'):
    rows=[r for r in isolated if r['path']==mode]
    check([r['T_C'] for r in rows]==list(range(10,91)),mode)
    check(all(0<=r['solid_fraction']<=1 and abs(r['inverse_C']-r['T_C'])<1e-10 for r in rows),mode)
    check(all(r['transition_J_kg']<=s['transition_J_kg'] for r,s in zip(rows,rows[1:])),mode)
    check(rows[-1]['transition_J_kg']==58790 and rows[-1]['solid_fraction']==0,mode)
    reports[mode+'_transition_20_to_35_J_kg']=rows[25]['transition_J_kg']-rows[10]['transition_J_kg']
filters=read("filter")
check(len(filters)==17*18,'filter count')
outcomes={}
for row in filters:
    outcomes.setdefault(row['id'],[]).append(row)
check(len(outcomes)==17,'filter cases')
for tag,case in outcomes.items():
    check([r['t_s'] for r in case]==list(range(600,10801,600)),tag)
    check(all(0<=a['oil_g']<=b['oil_g'] for a,b in zip(case,case[1:])),tag)
    for key,bound in [('residual_J',1e-5),('residual_oil_kg',1e-11),('residual_water_kg',1e-11),('residual_gravity_J',1e-10)]:
        check(max(abs(r[key]) for r in case)<bound,(tag,key))
reports['filter_base_minus_cap_g']={}
for suffix in ('1.0-nominal','0.25-nominal','0.0625-nominal','0.25-refined','0.25-short','0.25-equal','0.25-peak'):
    delta=outcomes['base-'+suffix][-1]['oil_g']-outcomes['cap-'+suffix][-1]['oil_g']
    check(delta>0 if suffix=='1.0-nominal' else delta<0,(suffix,delta))
    reports['filter_base_minus_cap_g'][suffix]=delta
print(json.dumps(reports,indent=2,sort_keys=True,allow_nan=False))
