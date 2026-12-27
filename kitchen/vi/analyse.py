"""Matched comparisons from recorded steps. Refuse to mix failed/partial trajectories with completed pairs."""
import csv,itertools,math,sys
from pathlib import Path
from support import require,write,records,open_gap

root=Path(sys.argv[1])
prior=Path(__file__).resolve().parents[1]/'v/reference'
def table(file):
    with file.open(encoding='utf8',newline='') as f:
        yield from csv.DictReader(f)
def key(r):
    return (r['arm'],int(r['rings']),int(r['cells']),int(r['hz']))
def bounded(a,b):
    require(abs(a-b)<1e-10)
arms=[r['arm'] for r in table(root/'inputs.csv')]
require(len(arms)==len(set(arms))==26)
steps={key(r):r for r in table(root/'steps.csv')}
modes='inherited blocked internal legacy_ports legacy_vent no_weight no_links narrow wide no_seal thick_seal soft_face stiff_face fixed_area high_flow stronger_wall'.split()
expected=set(itertools.product(['closed','opened'],[2,4,8],[8,16,32],[2,4,8]))
expected.update((a+b,4,16,h) for a in modes for b in ('','_door') for h in (2,4,8))
require(set(steps)==expected)
grid={}
for k,rows in itertools.groupby(table(root/'grid.csv'),key):
    require(k not in grid)
    s=steps[k]
    require(s['status']=='complete' and float(s['accepted_s'])==1500)
    require(0<=float(s['max_error_kg'])<1e-11 and 0<=float(s['max_error_J'])<1e-5)
    data=list(rows)
    require([int(r['s']) for r in data]==list(range(0,1501,5)))
    require(all(all(math.isfinite(float(r[c])) for c in r if c!='arm') and float(r['depth_m'])>0 for r in data))
    grid[k]=[1000*float(r['depth_m']) for r in data]
require(set(grid)==expected)
contrasts=[]; ref=[]
for (a,n,m,h),x in grid.items():
    if a=='opened' or a.endswith('_door'): continue
    other='opened' if a=='closed' else a+'_door'
    y=grid[other,n,m,h]
    require(x[:97]==y[:97])
    d=[j-i for i,j in zip(x,y)]
    i=max(range(len(x)),key=lambda i:abs(d[i]))
    contrasts.append([a,n,m,h,d[100],d[120],d[240],d[300],d[i],5*i])
    for name,v in [(a,x),(other,y)]:
        for j,dim in enumerate(('rings','cells','hz')):
            q=[n,m,h]; q[j]*=2
            if tuple([name]+q) not in grid: continue
            delta=[f-e for e,f in zip(v,grid[tuple([name]+q)])]
            ref.append([name,n,m,h,dim,max(map(abs,delta)),delta[120],delta[240],delta[-1]])
require(len(contrasts)==75)
write(root,'door-grid','arm rings cells hz change_500_mm change_600_mm change_1200_mm change_1500_mm largest_signed_mm largest_s',contrasts)
write(root,'refinement','arm rings cells hz doubled max_abs_mm at600_mm removal_mm rest_mm',ref)
summaries=[]; preds=[]; gains={}
for arm,rows in itertools.groupby(records(root/'traces.csv'),lambda r:r['arm']):
    z=list(rows)
    require([r['s'] for r in z]==list(range(0,1501,5)))
    if (arm,4,16,4) in grid: require([1000*r['depth_m'] for r in z]==grid[arm,4,16,4])
    if arm in ('closed','opened'):
        for i in (0,96,100,120,240,300): preds.append(list(z[i].values())[:19])
    if arm=='closed': original=z
    if arm=='repeat': require(all(list(i.values())[1:]==list(j.values())[1:] for i,j in zip(z,original)))
    b=z[240]; end=z[-1]; peak=max(z,key=lambda r:r['depth_m'])
    gains[arm]=1000*(z[120]['depth_m']-z[0]['depth_m'])
    summaries.append([arm,1000*z[0]['depth_m'],peak['depth_m']*1000,peak['s'],1000*z[120]['depth_m'],
        1000*b['depth_m'],1000*end['depth_m'],b['axis_m']*1000,b['rim_m']*1000,b['mass_kg']*1000,
        b['mean_C'],b['contact_m2']*1e4,b['free_m2']*1e4,b['support'],max(r['peak_dispersed'] for r in z),
        max(r['largest_gap_m'] for r in z)*1000,max(r['peak_Pa'] for r in z)-101325,
        end['broken'],end['detached'],b['components'],b['edges'],b['gap_m3']*1e6,b['vapor_kg']*1e6,
        (b['out_vapor_kg']-b['in_vapor_kg'])*1000,b['face_J'],b['gravity_J']])
require(arms==[r[0] for r in summaries])
write(root,'predictions',' '.join(list(original[0])[:19]),preds)
write(root,'summary','arm start_mm peak_sample_mm peak_sample_s at600_mm bake_mm rest_mm axis_bake_mm rim_bake_mm bake_g mean_bake_C side_bake_cm2 free_bake_cm2 support_bake peak_dispersed largest_gap_mm peak_gauge_Pa broken detached components_bake links_bake gaps_ml vapor_mg net_vapor_out_g face_J gravity_J',summaries)
v=next(table(prior/'summary.csv'))
for i,k in enumerate('start_mm peak_mm peak_s at600_mm bake_mm rest_mm axis_bake_mm rim_bake_mm bake_g'.split(),1):
    bounded(summaries[arms.index('inherited')][i],float(v[k]))
data=[]
for r in records(prior/'analogue.csv'):
    gain=gains[r['arm']]; error=gain-r['graph_gain_mm']
    data.append([*list(r.values())[:10],gain,error,error-r['read_mm'],error+r['read_mm']])
write(root,'analogue','arm seconds oven_C mean_air_C graph_oven_C graph_gain_mm read_mm phase_III_mm phase_IV_mm phase_V_mm phase_VI_mm VI_minus_graph_mm lower_mm upper_mm',data)
jumps=[]
for a,rows in itertools.groupby(records(root/'fields.csv'),lambda r:r['arm']):
    peak=(0,0,0,0,0,0)
    for t,block in itertools.groupby(rows,lambda r:r['s']):
        p=[r for r in block if open_gap(r)]
        for l in p:
            for r in p:
                if r['ring']!=l['ring']+1: continue
                h=min(r['gap_high_m'],l['gap_high_m'])-max(r['gap_low_m'],l['gap_low_m'])
                if h>0:
                    peak=max(peak,(abs(l['pressure_Pa']-r['pressure_Pa']),t,l['ring'],l['cell'],r['cell'],h))
    jumps.append([a,*peak])
write(root,'overlap','arm max_jump_Pa s inner_ring cell next_cell overlap_m',jumps)
out=[]
for col,label in enumerate(('500','600','1200','1500'),4):
    d=[r[col] for r in contrasts if r[0]=='closed']
    out.append(f'Door {label} s: {min(d):.9f} to {max(d):.9f} mm, {sum(x>0 for x in d)}/27 positive')
for a in ('closed','opened'):
    nominal=grid[a,4,16,4]
    dev=max((abs(x-y),n,m,h,t*5) for (arm,n,m,h),z in grid.items() if arm==a for t,(x,y) in enumerate(zip(z,nominal)))
    out.append(f'Maximum {a} vs nominal mm, rings, layers, Hz, seconds: {dev}')
for col in ('max_error_kg','max_error_J','peak_dispersed'):
    out.append(col+' '+str(max(float(r[col]) for r in steps.values())))
out.append('150 full runs, 75 matched interventions, 26 detailed arms, exact nominal repeat. No incomplete trajectories.')
(root/'grid-audit.txt').write_bytes(('\n'.join(out)+'\n').encode())
print(*out,sep='\n')
