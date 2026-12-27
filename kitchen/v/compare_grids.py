"""Cross-grid comparisons. The finest run is a peer, never treated as ground truth."""
from array import array
import csv
from itertools import groupby, product
from math import isfinite
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
SHAPES = (8,16,32)
RATES = (2,4,8)


def check(ok, why):
    if not ok:
        raise ValueError(why)


def rows(path):
    with path.open(encoding='utf8',newline='') as f:
        for row in csv.DictReader(f):
            check(None not in row and None not in row.values(),path.name)
            yield row


def write(path, header, data):
    with path.open('x',encoding='ascii',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow(header.split())
        for row in data:
            check(len(row)==len(header.split()),header)
            w.writerow(format(x,'.12g') if type(x) is float else x for x in row)


def key(r):
    return (r['arm'],int(r['rings']),int(r['cells']),int(r['hz']))


def trials(dest):
    data={}
    out=[]
    pred=[]
    for arm,g in groupby(rows(dest/'traces.csv'),lambda row:row['arm']):
        raw=list(g)
        a=[{k:float(v) for k,v in r.items() if k!='arm'} for r in raw]
        check(arm not in data and [r['s'] for r in a]==list(range(0,1501,5)),arm)
        data[arm]=a
        if arm in ('closed','opened'):
            keys=list(raw[0])[:19]
            pred.extend([[r[k] for k in keys] for r in raw if int(r['s']) in (0,480,500,600,1200,1500)])
        top=max(a,key=lambda r:r['depth_m'])
        b=a[240]
        out.append([arm,a[0]['depth_m']*1000,top['depth_m']*1000,top['s'],a[120]['depth_m']*1000,
                    b['depth_m']*1000,a[-1]['depth_m']*1000,b['axis_m']*1000,b['rim_m']*1000,
                    b['mass_kg']*1000,b['mean_C'],b['contact_m2']*1e4,b['free_m2']*1e4,b['support'],
                    max(r['peak_dispersed'] for r in a),max(r['largest_gap_m'] for r in a)*1000,
                    max(r['peak_Pa'] for r in a)-101325,max(r['max_move_m'] for r in a)*1000,
                    a[-1]['broken'],a[-1]['detached'],a[-1]['max_correction_K']])
    check(len(data)==30 and data['repeat']==data['closed'],'repeat')
    write(dest/'summary.csv','arm start_mm peak_mm peak_s at600_mm bake_mm rest_mm axis_bake_mm rim_bake_mm '
          'bake_g mean_bake_C side_bake_cm2 free_bake_cm2 support_bake peak_dispersed largest_gap_mm '
          'peak_gauge_Pa max_move_mm broken detached max_correction_K',out)
    write(dest/'predictions.csv',' '.join(keys),pred)
    comparisons=[]
    for r in rows(HERE.parent/'iv/reference/analogue.csv'):
        ts=data[r['arm']]
        gain=1000*(ts[120]['depth_m']-ts[0]['depth_m'])
        delta=gain-float(r['graph_gain_mm'])
        width=float(r['read_mm'])
        comparisons.append(list(r.values())[:9]+[gain,delta,delta-width,delta+width])
    write(dest/'analogue.csv','arm seconds oven_C mean_air_C graph_oven_C graph_gain_mm read_mm phase_III_mm '
          'phase_IV_mm phase_V_mm V_minus_graph_mm lower_mm upper_mm',comparisons)
    return data


def mechanisms(dest,history):
    earlier={r['arm']:float(r['phase_IV_mm']) for r in rows(dest/'analogue.csv')}
    seen=set()
    modes=[('column',1,16,4),('closed',1,16,4),('closed',8,32,8),('closed',8,16,4),('closed',2,16,4)]
    modes.extend((k,4,16,4) for k in ('column','fixed_area','no_radial','closed','exposed'))
    for r in rows(dest/'attribution.csv'):
        arm,n,m,h=key(r)
        tag=(arm,r['mode'],n,m,h)
        check(tag not in seen,tag)
        seen.add(tag)
        check(all(isfinite(float(v)) for k,v in r.items() if k not in ('arm','mode')),tag)
        check(0<=float(r['mass_error_kg'])<1e-12 and 0<=float(r['energy_error_J'])<1e-5,tag)
        if (n,m,h)==(4,16,4) and (r['mode']=='closed' or arm=='closed' and r['mode']!='column'):
            label=arm if r['mode']=='closed' else r['mode']
            check(abs(float(r['at600_mm'])-history[label][120]['depth_m']*1000)<1e-10,tag)
        if n==1 and r['mode']=='column' and arm in earlier:
            check(abs(float(r['gain_mm'])-earlier[arm])<1e-10,tag)
    check(seen=={(name,*mode) for name in ('closed',*earlier) for mode in modes},'mechanism controls')


def expected():
    return (set(product(('quadratic','quadratic_door'),[4],[16],[4])) |
            set(product(('column','column_door','wet_contact','permanent','no_drag','closed'),[1],SHAPES,RATES)) |
            set(product(('closed','opened'),[2,4,8],SHAPES,RATES)) |
            set(product(('wet_contact','permanent','no_drag','exposed','exposed_door','high_flow'),[4],[16],RATES)))


def check_grid(dest,history):
    steps=list(rows(dest/'steps.csv'))
    index={key(r):r for r in steps}
    check(len(steps)==len(index)==128 and set(index)==expected(),'inventory')
    old={(r['arm'],int(r['cells']),int(r['hz'])):r for r in rows(HERE.parent/'iv/reference/steps.csv')}
    series={}
    count=matched=overlaps=0
    for ident,g in groupby(rows(dest/'grid.csv'),key):
        check(ident in index and ident not in series,ident)
        arm,n,m,h=ident
        s=index[ident]
        stop=float(s['accepted_s'])
        if arm.startswith('quadratic'):
            check(stop<1500 and s['status'].startswith('area must be in '),ident)
        else:
            check(stop==1500 and s['status']=='complete',ident)
        check(all(isfinite(float(v)) for k,v in s.items() if k not in ('arm','status')),ident)
        check(0<=float(s['max_energy_error_J'])<1e-5 and 0<=float(s['max_mass_error_kg'])<1e-12,ident)
        check(0<float(s['min_area_ratio'])<=1 and 0<=float(s['peak_dispersed'])<1,ident)
        if arm.startswith('column'):
            prev=old['closed' if arm=='column' else 'opened',m,h]
            for k in ('peak_depth_m','peak_dispersed','gauge_Pa','openings','closures'):
                v=float(prev['peak_gauge_Pa' if k=='gauge_Pa' else k])
                check(abs(float(s[k])-v)<1e-14,(ident,k,v,s[k]))
            matched+=1
        shared=m==16 and h==4 and n==(1 if arm.startswith('column') else 4) and arm in history
        fields=('depth_m','axis_m','rim_m','mass_kg','gap_m3','contact_m2','gauge_Pa')
        series[ident]=a={k:array('d') for k in fields}
        for t,r in enumerate(g):
            check(int(r['s'])==t,ident)
            values={k:float(v) for k,v in r.items() if k!='arm'}
            check(all(isfinite(v) for v in values.values()),ident)
            check(all(values[k]>=0 for k in fields) and values['depth_m']>0,ident)
            check(abs(values['residual_kg'])<=float(s['max_mass_error_kg']) and
                  abs(values['residual_J'])<=float(s['max_energy_error_J']),ident)
            for k in fields:
                a[k].append(values[k])
            if shared and t%5==0:
                for k in fields[:-1]:
                    check(abs(values[k]-history[arm][t//5][k])<1e-14,(ident,t,k))
                overlaps+=1
            count+=1
        check(len(a['depth_m'])==int(stop)+1,ident)
    check(set(series)==set(index) and matched==18 and overlaps==10*301,(matched,overlaps))
    def gap(x,y,k):
        return max(abs(p-q) for p,q in zip(x[k],y[k]))
    refine=[]
    for (arm,n,m,h),a in series.items():
        if n==1 or arm not in ('closed','opened'):
            continue
        b=series[arm,8,32,8]
        refine.append([arm,n,m,h,*(1000*gap(a,series[k],'depth_m') for k in
                       [(arm,8,m,h),(arm,n,32,h),(arm,n,m,8)]),
                       *[scale*gap(a,b,k) for k,scale in zip(fields,(1000,1000,1000,1000,1e6,1e4,.001))],
                       *[a['depth_m'][t]*1000 for t in (600,1200,1500)]])
    write(dest/'refinement.csv','arm rings cells hz radial_mm axial_mm temporal_mm joint_mm joint_axis_mm '
          'joint_rim_mm joint_mass_g joint_gap_ml joint_side_cm2 joint_gauge_kPa at600_mm bake_mm rest_mm',refine)
    pairs=[]
    for n,m,h in product((2,4,8),SHAPES,RATES):
        a=series['closed',n,m,h]['depth_m']
        b=series['opened',n,m,h]['depth_m']
        delta=[(v-u)*1000 for u,v in zip(a,b)]
        check(all(d==0 for d in delta[:481]),'pre-intervention')
        peak=max(range(len(delta)),key=lambda i:abs(delta[i]))
        pairs.append([n,m,h,delta[500],delta[600],delta[1200],delta[-1],delta[peak],peak])
    write(dest/'door-grid.csv','rings cells hz change_500_mm change_600_mm change_1200_mm change_1500_mm '
          'largest_signed_mm largest_s',pairs)
    with (dest/'grid-audit.txt').open('x',encoding='ascii',newline='\n') as f:
        print(len(steps),'runs, 126 complete, 2 rejected quadratic branches retained.',file=f)
        print(count,'whole-second samples,',overlaps,'trace matches and',matched,'Phase IV controls.',file=f)
        for k in ('max_mass_error_kg','max_energy_error_J','peak_local_m','peak_dispersed'):
            print(k,max(float(s[k]) for s in steps),file=f)
        for i,t in enumerate((500,600,1200,1500),3):
            values=[r[i] for r in pairs]
            print(t,'s door minus uninterrupted range (mm)',min(values),max(values),file=f)


if __name__=='__main__':
    root=Path(sys.argv[1])
    samples=trials(root)
    mechanisms(root,samples)
    check_grid(root,samples)
