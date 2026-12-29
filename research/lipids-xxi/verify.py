"""Audit the open numerical records, separate from the simulation process."""
import sys, csv, math
from pathlib import Path
from collections import defaultdict

root=Path(sys.argv[1])
def read(path):
    with path.open(newline="") as f:
        for r in csv.DictReader(f):
            d={k:v if k in ('case','reason') else float(v) for k,v in r.items()}
            assert all(isinstance(v,str) or math.isfinite(v) for v in d.values())
            yield d
def table(name):
    return list(read(root/(name+'.csv')))
def fmt(*v):
    return ' '.join(f'{x:.8g}' for x in v)
checks=table('checks')
assert len(checks)==29 and len(table('refused'))==2
for k,cap in zip(list(checks[0])[1:6],[1e-12,3e-17,3e-17,1e-8,1e-10]):
    worst=max(checks,key=lambda r:r[k])
    print(k,worst['case'],fmt(worst[k]))
    assert 0<=worst[k]<=cap
rows=defaultdict(dict)
for r in table('samples')+table('history'):
    t=r['s']
    b=rows[r['case']]
    assert t not in b or r==b[t]
    b[t]=r
    assert abs(r['height_mm']+r['total_out_g']/.36-6)<7.5e-11
    assert abs(r['in_liquid_g']+r['crystal_g']+r['total_out_g']-1.404)<=3e-9
    assert abs(r['thermal_J']+r['elastic_J']+r['out_J']-r['bath_J']-r['work_J'])<=1e-8
    assert min(r[k] for k in r if k.endswith('_g'))>=0
for key,b in rows.items():
    assert max(b)==dict(Continuous=497,SameRateCold=503).get(key,720)
    for k in ['out_oil_g','out_a_g','out_b_g','plastic_J','hydraulic_J']:
        vals=[b[i][k] for i in sorted(b)]
        assert vals==sorted(vals)
    for k in ('oil_g','a_g','b_g'):
        assert all(abs(r[k]+r['out_'+k]-b[0][k])<1e-9 for r in b.values())
for c in ('Closed','NoForce','NoPath'):
    assert rows[c][720]['total_out_g']==0 and rows[c][180]['in_liquid_g']>.432
assert rows['Cold'][720]['out_a_g']==rows['Cold'][720]['out_b_g']==0
assert rows['Elastic'][720]['mean_set']==0
for c in ['SameRateCold','Piston']:
    for t,r in rows[c].items():
        assert abs(r['total_out_g']-t*.000144)<1e-9
cells=defaultdict(lambda:defaultdict(list))
sat=0
for r in table('layers'):
    k,t,i=r['case'],r['s'],int(r['i'])
    g=rows[k][t]
    assert len(cells[k][t])==i
    cells[k][t].append(r)
    v=2.4e-6/g['n']
    assert 0<=r['la_kg']<=r['a_kg'] and 0<=r['lb_kg']<=r['b_kg'] and r['oil_kg']>=0
    assert abs(r['e'])<=.2 and 0<=r['z']<=.2 and r['p_Pa']>-101325
    assert abs(g['load_Pa']-r['frame_Pa']-r['p_Pa'])<1e-8
    mobile=r['la_kg']+r['lb_kg']+r['oil_kg']
    assert abs(r['phi']*(1-r['e'])-mobile/900/v)<1e-11
    m=r['oil_kg']+r['a_kg']+r['b_kg']
    assert abs((m+.35*v*1000)*2000*(r['T_C']-15)+75000*(mobile-r['oil_kg'])-r['H_J'])<1e-10
    sat=max(sat,abs(.35*v+m/900-r['dx_m']*.0004))
assert sat<=3e-17
print('including partial histories, local volume m3',fmt(sat))
oracle=list(read(Path('oracle/oracle.csv')))
assert len(oracle)==36
for key in list(oracle[0])[2:]+['e']:
    errs=[]
    for o in oracle:
        a=cells['Oracle'][o['s']][int(o['i'])]
        expected= o[key] if key!='e' else .65-(o['oil_kg']+o['a_kg']+o['b_kg'])/(2.4e-6*900/6)
        errs.append(abs(a[key]-expected))
    print('independent',key,fmt(max(errs)))
    assert max(errs)<{'T_C':1e-7,'z':1e-9,'e':1e-9,'H_J':1e-8}.get(key,1e-12)
for k,cap in [('T_C',1e-7),('oil_kg',1e-12),('a_kg',1e-12),('b_kg',1e-12),('H_J',1e-8),('e',1e-9),('z',1e-9)]:
    delta=max(abs(r[k]-s[k]) for t in cells['Reference'] for r,s in zip(cells['Reference'][t],cells['Order'][t]))
    print('reverse order',k,fmt(delta))
    assert delta<=cap
u=1-sum(2*math.exp(-b*b*.1)/(b*b) for b in [(j+.5)*math.pi for j in range(32)])
errors=[abs(r['mean_U']-u) for r in table('slab')]
print('Terzaghi U(36), absolute errors',fmt(u,*errors))
assert errors[-3]>errors[-2]>errors[-1] and errors[-1]<.001
# Each count represents one nested material partition of the full initial volume.
def profile(p,r):
    return r['phi']*(1-r['e']) if p=='liq' else r[p]
def diffs(a,b,p):
    for t,layers in cells[a].items():
        fine=cells[b][t]
        ratio=len(fine)//len(layers)
        assert ratio in (1,2) and len(fine)==ratio*len(layers)
        for i,r in enumerate(layers):
            yield abs(profile(p,r)-sum(profile(p,y) for y in fine[i*ratio:(i+1)*ratio])/ratio),int(t),i
print('pair, end absolute differences (carrier A B g, mm, K, set) | transient out g | max (Pa and liquid/reference) @ second,cell | 1% fine peak Pa | local pass')
for label,grid in [('time',[2,4,8,16,32,64,128]),('space',[4,8,16,32,64,128])]:
    resolved=[]
    for i,j in zip(grid,grid[1:]):
        a,b=label+str(i),label+str(j)
        end=[abs(rows[a][720][k]-rows[b][720][k]) for k in ['out_oil_g','out_a_g','out_b_g','height_mm','mean_C','mean_set']]
        resolved.append(all(x<tol for x,tol in zip(end,[.002,.002,.002,.005,.03,.0005])))
        peak=max(abs(r['p_Pa']) for layer in cells[b].values() for r in layer)
        p=max(diffs(a,b,'p_Pa'))
        q=max(diffs(a,b,'liq'))
        print(a,b,fmt(*end),'|',fmt(max(abs(rows[a][t]['total_out_g']-rows[b][t]['total_out_g']) for t in rows[a])),
              '|',fmt(*p),'|',fmt(*q),'|',fmt(.01*peak),p[0]<.01*peak and q[0]<.01)
    print(label,'endpoints',resolved,'finest two',all(resolved[-2:]))
    assert all(resolved[-2:])
print('PASS for budgets, matched snapshots, endpoint and elastic screens. Local screens reported separately.')
if (root/'fine').is_dir():
    root=root/'fine'
    for r in table('samples'):
        rows[r['case']][r['s']]=r
    for r in table('layers'):
        cells[r['case']][r['s']].append(r)
    print('Follow-up | differences in terminal carrier A B (g), height (mm), mean T (K), mean set | max pressure (Pa), liquid/reference with coordinates | terminal collection (g)')
    for a,b in [('space64','Reference64'),('space128','Reference128'),('Reference64','Reference128'),
                ('Reference128','Reference256'),('FixedMobility64','FixedMobility128'),('FixedYield64','FixedYield128')]:
        print(a,b,fmt(*(abs(rows[a][720][k]-rows[b][720][k]) for k in ['out_oil_g','out_a_g','out_b_g','height_mm','mean_C','mean_set'])),
              '|',fmt(*max(diffs(a,b,'p_Pa'))),'|',fmt(*max(diffs(a,b,'liq'))),'|',fmt(rows[b][720]['total_out_g']))
        if a=='Reference128':
            for k in ['p_Pa','liq']:
                print('  ',k,'worst 5',sorted(diffs(a,b,k),reverse=True)[:5])
    print('peak initial outlet rates m3/s')
    for r in table('checks'):
        print(r['case'],fmt(r['peak_exit_rate_m3_s']))
    for a,b in [('Reference64','Reference128'),('Reference128','Reference256')]:
        sums=defaultdict(float)
        for error,t,i in diffs(a,b,'liq'):
            sums[t]+=error/len(cells[a][t])
        print('max spatial mean absolute liquid difference',a,b,fmt(max(sums.values())))
    for k,cap in zip(list(checks[0])[1:6],[1e-12,3e-17,3e-17,1e-8,1e-10]):
        value=max(r[k] for r in table('checks'))
        print('fine',k,fmt(value))
        assert value<=cap
    root=root.parent
if (root/'timing.csv').is_file():
    with (root/'timing.csv').open() as f:
        loads={(r['stroke'],int(r['hz']),int(float(r['s']))):r for r in csv.DictReader(f)}
    for hz in (1,16,256):
        a,b=(loads[c,hz,601] for c in ('early','late'))
        assert a['height_mm']==b['height_mm'] and a['out_g']==b['out_g'] and a['load_Pa']==b['load_Pa']
        assert abs(float(a['T_C'])-float(b['T_C']))<2e-5
        predicted=(float(b['stress_Pa'])-1000)*math.exp(-300/200)
        assert abs(float(a['stress_Pa'])-1000-predicted)<1e-7
        print('stroke, Hz, difference at 721 s in mg',hz,fmt(1000*(float(loads['early',hz,721]['out_g'])-float(loads['late',hz,721]['out_g']))))
