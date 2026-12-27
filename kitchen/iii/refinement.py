"""Compare full histories on the common output clock, including non-monotone mesh effects."""
import csv
import itertools
import math
from pathlib import Path
import sys


def read(root,name):
    with (root/(name+'.csv')).open(encoding='utf-8') as f:
        for r in csv.DictReader(f):
            name = r.pop('arm')
            row = {k:float(v) for k,v in r.items()}
            if not all(map(math.isfinite, row.values())):
                raise ValueError('Nonfinite sample in '+name)
            yield name,row


def table(path,header,rows):
    with path.open('x',encoding='utf-8',newline='') as stream:
        w = csv.writer(stream,lineterminator='\n')
        w.writerow(header.split())
        for row in rows:
            w.writerow(format(v,'.10g') if isinstance(v,float) else v for v in row)


def histories(root):
    traces = {}
    rows = []
    for name,group in itertools.groupby(read(root,'traces'),lambda p:p[0]):
        h = [r for _,r in group]
        if name in traces or [r['s'] for r in h]!=list(range(0,1501,5)):
            raise ValueError(name)
        traces[name] = h
        peak = max(h,key=lambda r:r['depth_m'])
        end = h[240]
        rest = h[-1]
        rows.append([name,h[0]['depth_m']*1e3,peak['depth_m']*1e3,peak['s'],
                     h[120]['depth_m']*1e3,end['depth_m']*1e3,rest['depth_m']*1e3,
                     end['mass_kg']*1e3,rest['mass_kg']*1e3,end['centre_C'],end['top_C'],
                     end['gelatinized'],end['coagulated'],end['support'],
                     end['gas_m3']*1e6,rest['gas_m3']*1e6,end['vapor_kg']*1e6,
                     end['air_kg']*1e6,end['vent_vapor_kg']*1e3,end['vent_air_kg']*1e6,
                     max(r['peak_Pa'] for r in h)-101325,rest['dissipation_J'],rest['endpoint_defect_J']])
    table(root/'summary.csv','arm start_mm peak_mm peak_s at600_mm bake_mm rest_mm bake_g rest_g '
          'bake_centre_C bake_top_C bake_gel bake_coag bake_support bake_gas_ml rest_gas_ml '
          'bake_vapor_mg bake_air_mg gross_vapor_g_at_bake gross_air_mg_at_bake peak_gauge_Pa '
          'dissipation_J endpoint_defect_J',rows)
    return traces


def analyze(root):
    traces = histories(root)
    keys = ('closed','opened','popover_240')
    axes = list(itertools.product(keys,(8,16,32,64),(2,4,8)))
    data = {}
    error = {'max_error_J':1e-5,'max_error_kg':1e-10}
    running = list(error)+['peak_gauge_Pa','peak_void','peak_speed_ms','total_variation_m',
                           'peak_reversal_ms','dissipation_J','endpoint_defect_J']
    def group_key(p):
        return p[0],p[1]['cells'],p[1]['hz']
    for key,group in itertools.groupby(read(root,'grid'),group_key):
        h = [r for _,r in group]
        if key in data or [r['s'] for r in h]!=list(range(1501)):
            raise ValueError(key)
        if any(a[k]>b[k] for a,b in zip(h,h[1:]) for k in running):
            raise ValueError(('cumulative diagnostic decreased',key))
        for r in h:
            if (not 0<r['peak_void']<1 or not 0<r['base_high_m']<r['depth_m']
                or not 0<=r['base_support']<=1 or not 0<r['base_gas_m3']<r['gas_m3']
                or r['mass_kg']<=0 or any(r[k]>=limit for k,limit in error.items())):
                raise ValueError((key,r))
        if key[0]=='opened' and h[:481]!=data['closed',key[1],key[2]][:481]:
            raise ValueError('pre-intervention trajectory changed')
        data[key]=h
    if list(data)!=axes:
        raise ValueError('incomplete factor matrix')
    checks={(name,16,4):name for name in keys}
    checks.update({('closed',8,4):'coarse_space',('closed',32,4):'fine_space',
                   ('closed',16,2):'coarse_time',('closed',16,8):'fine_time'})
    for key,name in checks.items():
        for a,b in zip(data[key][::5],traces[name]):
            for k in ('s','depth_m','centre_C','mass_kg','gas_m3','dissipation_J','endpoint_defect_J'):
                if a[k]!=b[k]:
                    raise ValueError((key,a['s'],k))
    rows=[]
    for name,n,hz in axes:
        h=data[name,n,hz]
        last=h[-1]
        deep=data[name,64,8]
        # The finest grid is a comparator only. Do not assume convergence.
        def distance(k):
            return max(abs(r[k]-s[k]) for r,s in zip(h,deep))
        door=[1e3*(r['depth_m']-s['depth_m']) for r,s in zip(h,data['closed',n,hz])]
        t=max(range(len(door)),key=lambda i:abs(door[i]))
        peak=max(h,key=lambda r:r['depth_m'])
        rows.append([name,n,hz,peak['depth_m']*1000,peak['s'],h[600]['depth_m']*1000,
                     h[1200]['depth_m']*1000,last['depth_m']*1000,h[80]['base_high_m']*1000,
                     h[80]['base_support'],h[80]['base_gas_m3']/h[80]['gas_m3'],
                     last['peak_void'],last['peak_gauge_Pa'],last['peak_speed_ms']*1000,
                     last['peak_reversal_ms']*1000,last['total_variation_m']*1000,
                     distance('depth_m')*1000,distance('centre_C'),distance('mass_kg')*1000,
                     last['max_error_J'],last['max_error_kg'],last['dissipation_J'],last['endpoint_defect_J']]
                    +([door[600],door[1200],door[1500],door[t],t] if name=='opened' else ['']*5))
    table(root/'refinement.csv','arm cells hz peak_mm peak_s at600_mm bake_mm rest_mm '
          'base_mm_at80 support_base_at80 base_share_gas_at80 peak_void peak_gauge_Pa '
          'peak_speed_mm_s peak_reversal_mm_s TV_mm max_diff_mm max_diff_centre_K max_diff_g '
          'error_J error_kg dissipation_J endpoint_defect_J door600_mm door1200_mm door1500_mm '
          'largest_signed_door_mm at_s',rows)
    print('Matched seven overlapping runs and all twelve pre-intervention prefixes.')


if __name__=='__main__':
    analyze(Path(sys.argv[1]))
