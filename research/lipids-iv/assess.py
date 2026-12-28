"""Checks and summary of observations. Source data retained separately."""
from pathlib import Path
from collections import defaultdict
import csv,json,sys,math
p=Path(sys.argv[1])
def check(ok,why):
    if not ok:raise ArithmeticError(why)
def table(name,expected,interval):
    results=defaultdict(dict)
    with (p/(name+'.csv')).open() as f:
        for row in csv.DictReader(f):
            ident=row.pop('id');t=int(row.pop('time_s'));vals={k:float(v) for k,v in row.items()}
            check(all(math.isfinite(v) for v in vals.values()),ident)
            check(t not in results[ident],'duplicate')
            results[ident][t]=vals
    check(len(results)==expected and all(list(z)==list(range(interval,10801,interval)) for z in results.values()),name)
    return results
allcases=table('sweep',42,600)
prior=table('independent-paths',4,60)
end={i:r[10800] for i,r in allcases.items()}
def catch(i,t=10800):
    v=allcases[i][t]
    return 1000*(v['W_kg']+v['E_kg'])
peak=defaultdict(float)
for i,run in allcases.items():
    factor=.5 if 'thin' in i else 1
    fat=(.1139328 if i=='seam' else .1221888)*factor
    water=(.4997856 if i=='seam' else .4910496)*factor
    for t,r in run.items():
        for key,v in r.items():
            if key.endswith(('_kg','_Pa','_mg')) and key not in ('cross_kg','oil_error_kg','tag_error_kg'):
                check(v>=0,(i,key,v))
            if 'error' in key or key in ('pressure_factor','fill_peak'):
                peak[key]=max(peak[key],abs(v))
        check(r['pressure_factor']<=.5 and r['fill_peak']<=1,i)
        check(abs(sum(r[k+'_kg'] for k in ['trapped','mobile','Wstore','Estore','W','E'])-fat)<1e-11,(i,fat))
        check(abs(r['water_kg']-water)<1e-11,(i,r['water_kg'],water))
        check(abs(r['charge_kg']+r['trapped_kg']-fat)<1e-11,(i,'charge'))
        check(abs(r['Wstore_kg']+r['Estore_kg']+r['mobile_kg']-(r['charge_kg']-catch(i,t)/1000))<1e-11,i)
        check(r['Wrich_kg']<=r['W_kg']+1e-13 and r['Erich_kg']<=r['E_kg']+1e-13,i)
        if t>600:check(catch(i,t)>=catch(i,t-600),i)
        if i in ('marbled','blocked'):
            check(abs(sum(v for k,v in r.items() if k.startswith('probe'))-724)<1e-7,i)
check(allcases['marbled-doubleK']==allcases['marbled-halfMu'],'K/mu')
check(allcases['blocked'][3600]==allcases['marbled'][3600],'pre-gate')
check(catch('marbled-slow')==catch('marbled')==catch('marbled-lowh')==catch('marbled-highh'),'thermal null')
check(catch('marbled-visc-slow')<catch('marbled-visc'),'thermal alternate')
check(catch('base-sealed')==catch('cap-sealed')==catch('marbled-sealed')==0,'shut')
check(end['blocked']['E_kg']>end['marbled']['E_kg'] and end['blocked']['W_kg']<end['marbled']['W_kg'],'diversion')
def series(ids):
    return [dict(id=i,catch_g=catch(i),center_C=end[i]['center_C'],up_midplane_g=1000*end[i]['up_center_kg'],
                 west_mg=end[i]['probeWest_mg'],east_mg=end[i]['probeEast_mg']) for i in ids]
obj=dict(role='DERIVED',residual_and_bound_maxima=peak,terminal_oil_g={i:catch(i) for i in end},
         old_paths_g={i:1000*a[10800]['oil_kg'] for i,a in prior.items()},
         fixed_1s=series(['marbled-dt1','marbled-fine-dt1','marbled-finer']),
         fixed_10mm=series(['marbled','marbled-dt2','marbled-dt1']),
         west_g_after_reopening_600s={i:1000*(allcases[i][7800]['W_kg']-allcases[i][7200]['W_kg']) for i in ('marbled','blocked')},
         blockage_difference_g={s:catch('blocked'+s)-catch('marbled'+s) for s in ('','-dt1','-fine-dt1')})
with (p/'analysis.json').open('x') as f:json.dump(obj,f,indent=2,sort_keys=True,allow_nan=False)
