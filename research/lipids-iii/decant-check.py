"""Rebuild each oil debit, sensible transfer and film integral from recorded points."""
import csv
import json
import math
from pathlib import Path
import sys

root=Path(sys.argv[1])
peaks={}


def read(name):
    with (root/(name+'.csv')).open(encoding='utf8') as f:
        yield from csv.DictReader(f)


def require(ok,key):
    if not ok:
        raise ValueError(key)


def close(key,x,y,tol):
    error=abs(x-y)
    require(error<=tol,(key,x,y))
    peaks[key]=max(peaks.get(key,0.),error)


source=list(read('decant-source'))
require(len(source)==768,'origin coverage')


def total(field,rows=source):
    return math.fsum(float(r[field]) for r in rows)


grams=total('received_g')
entry=total('entry_J')
cup=total('draw_J')+total('reserve_J')
cp=2010
kg=grams/2000
for i,r in enumerate(source):
    x,y,z=i%12,i//12%8,i//96
    require((i,x,y,z)==tuple(int(r[k]) for k in ('i','x','y','z')),'order')
    require(r['origin']==('deposit' if (x+3*y+5*z)%8==0 else 'lean'),'zone')
    fraction=float(r['received_g'])/grams
    require(0<=fraction<=1,'fraction')
    close('fraction',float(r['mass_fraction']),fraction,1e-13)
    for suffix in ('reserve','draw'):
        close('split_g',float(r[suffix+'_g']),grams*fraction/2,1e-13)
        close('split_J',float(r[suffix+'_J']),cup*fraction/2,1e-10)
require(grams>0,'positive receipt')
if (root/'histories.csv').is_file():
    terminal,=(r for r in read('histories') if r['id']=='marbled' and float(r['t_s'])==10800)
    close('joint_g',grams,float(terminal['oil_g']),1e-9)
    close('joint_J',cup,float(terminal['cup_oil_J']),1e-8)
if (root/'fields.csv').is_file():
    i=0
    for r in read('fields'):
        if r['id']=='marbled' and float(r['t_s'])==10800:
            for k,j in [('x','x'),('y','y'),('z','z'),('region','origin'),('oil_g','received_g'),('oil_J','entry_J')]:
                require(r[k]==source[i][j],(k,i))
            i+=1
    require(i==768,'source rows')
profile=list(read('decant-profile'))
require(len(profile)==9*240,'saved profile size')
study=list(read('decant'))
require(len(study)==99,'scenario count')
history={(r['id'],int(r['t_s'])):r for r in study}
require(len(history)==99,'duplicate row')
for (case,t),r in history.items():
    close('film_kg',float(r['mass_g'])/1000,kg,1e-13)
    close('placing_J',float(r['placement_J']),kg*9.80665*kg/(2*900*.012),1e-12)
    close('work_J',float(r['potential_J'])+float(r['dissipated_J']),float(r['placement_J']),1e-12)
    close('film_J',total('reserve_J')+float(r['stored_J']),cup+float(r['conditioning_J'])+float(r['plate_J']),1e-7)
    close('start_J',float(r['start_C'])*kg*cp,cup/2+float(r['conditioning_J']),1e-8)
    close('mean_J',float(r['mean_C'])*kg*cp,float(r['stored_J']),1e-7)
    if case!='reference':
        continue
    xs=profile[t*240:(t+1)*240]
    require(all(int(x['i'])==i and int(x['t_s'])==t for i,x in enumerate(xs)),'profile order')
    require(all(float(x['depth_mm'])>=0 and bool(x['T_C'])==(float(x['depth_mm'])>0) for x in xs),'dry probe')
    dm=[float(x['depth_mm'])/1000*.002*.1*900 for x in xs]
    close('profile_kg',math.fsum(dm),kg,1e-13)
    close('profile_J',math.fsum(m*cp*float(x['T_C'] or 0) for m,x in zip(dm,xs)),float(r['stored_J']),1e-7)
    close('potential_J',math.fsum(m*9.80665*float(x['depth_mm'])/2000 for m,x in zip(dm,xs)),float(r['potential_J']),1e-12)
    rms=math.sqrt(math.fsum(m*float(x['x_mm'])**2 for m,x in zip(dm,xs))/kg)
    close('rms_mm',rms,float(r['rms_mm']),1e-9)
if len({history[tag,t]['rms_mm'] for tag,t in [('reference',4),('low-mu',2),('high-mu',8)]})!=1:
    raise ValueError('scaling')
print(json.dumps(dict(schema='oil-transfer-audit/1',origin_rows=len(source),temperature_C=cup/(2*kg*cp),
    deposited_g=grams,entry_J=entry,mixed_J=cup,receiver_gain_J=cup-entry,draw_g=total('draw_g'),
    reserve_g=total('reserve_g'),deposit_share=total('mass_fraction',(r for r in source if r['origin']=='deposit')),
    peaks=peaks,status='computational accounting check, no physical validation'),
    sort_keys=True,allow_nan=False,indent=2))
