"""Target vector search. Only the calibration fold may select a mesh."""
import csv, importlib.util, json, sys, time
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location("ix", HERE.parent.parent/"lipids-ix/adaptive/audit.py")
ix=importlib.util.module_from_spec(spec)
spec.loader.exec_module(ix)
out=ix.D
settings=json.loads((HERE/"targets.json").read_text())
cols=['origin_mg','liquid_by_origin_mg','heat_J','temperature_K','false_A_mg']
thresholds=settings["targets"]
assert set(thresholds)==set(cols) and all(x>0 for x in thresholds.values())
rows=[]
def evaluate(policy,n,steps=320,dose=384):
    values=ix.trial(policy,'linear',n,steps,32,0,dose,'nested')
    frames,_,_=ix.read(out/(values['case']+'.csv'))
    worst=[0.]*9
    for i,frame in enumerate(frames):
        ref=ix.geometry(i,32,dose)
        for j in range(9):
            err=ix.S(abs(a[j]-b[j]) for a,b in zip(frame[4],ref))/(64 if j==8 else 1)
            worst[j]=max(worst[j],err)
    metrics=[max(worst[:3]),max(worst[5:8]),worst[3],worst[8],values['A_probe_peak_mg']]
    ratio=max(x/thresholds[k] for k,x in zip(cols,metrics))
    row=dict(policy=policy,n=n,steps=steps,dose=dose,cost=values['updates']+values['remap_visits'],
             ratio=ratio,**dict(zip(cols,metrics)),**{k:values[k] for k in (
             'min_active','max_active','splits','merges','mass_mg','heat_J','remap_mg','remap_J',
             'partition','projection_mg','phase_drift_mg','guards') if k!='heat_J'},
             ledger_J=values['heat_J'])
    rows.append(row)
    print(values['case'],row['cost'],ratio,flush=True)
    return row

for n in settings['grids']:
    for policy in ('uniform','joint','tags','heat'):
        evaluate(policy,n)
candidates=rows.copy()
for r in candidates:
    if r['ratio']<=1 and r['cost']<=settings['budget']:
        evaluate(r['policy'],r['n'],352,350)
choice=min((r for r in candidates if r['ratio']<=1 and r['cost']<=settings['budget']),
           key=lambda r:r['cost'],default=None)
(out/'choice.json').write_text(json.dumps(choice,indent=2)+'\n')
for k in (160,640,1280):
    evaluate('joint',8192,k)
if '--large' in sys.argv:
    for n in settings['extended']:
        evaluate('joint',n)
ix.save('accuracy.csv',[list(rows[0])]+[list(r.values()) for r in rows])
ix.save('resources.csv',[['run','seconds','rss','units']]+ix.timings)
