"""Repeat the independent-lot and structural challenges. Python 3.9+, JDK 21."""
import argparse
import csv
from collections import defaultdict
from hashlib import sha256
import json
from math import exp, expm1, fsum, sqrt, isfinite
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parent
MODELS = ('fixed','moving','uniform_fit','shell_fit')
TIMES = (15,30,60,90,120,180)
INPUTS = {
    'haricot/challenge.csv':'0d30d0c6f1ca2d2e764713b9f08d0cda89c29251e6e150586d505255a0e17fea',
    'haricot/reference.csv':'541106611d57ee3aaa58c49bfcb15fb8aea1f4d6e4f4eb661ea06d5ef3be05b5',
    'entry/predictions.csv':'48e311d245bff2de4adba1c6b3ba3c39cbf9a6e213372af5266bedce9d3f8dc6',
    'entry/training.csv':'473ba29a2ebc4f8e03db1a27c848f94a1bc799bf7a1245c1b6bf07c02c840fdb',
}

def require(ok, reason):
    if not ok:
        raise ValueError(reason)

def records(file):
    with file.open(encoding='utf-8') as source:
        return list(csv.DictReader(source))

def emit(path, fields, rows):
    with path.open('x', encoding='utf-8', newline='') as out:
        writer=csv.writer(out,lineterminator='\n')
        writer.writerow(fields.split())
        writer.writerows(rows)

def mean(seq):
    x=list(seq)
    return fsum(x)/len(x)

def read_trials(path):
    trials=defaultdict(dict)
    for row in records(path):
        key=(row.pop('model'),row.pop('set'),int(row['C']),int(row['count']),int(row['E_Jmol']))
        minute=int(row['min'])
        x={k:float(v) for k,v in row.items()}
        require(all(map(isfinite,x.values())), 'Non-finite output')
        require(minute not in trials[key], 'Duplicate state')
        x0=.1032 if x['C']==16 else .136
        gain=100*(x['X']-x0-x['leached_per_dry'])
        require(abs(gain-x['gain_g_per100dry'])<1e-9, 'Blotted mass, leach and water disagree')
        require(x['V_V0']>0 and x['max_error_J']<1e-4 and x['max_error_kg']<1e-10
                and x['max_error_K']<1e-8, 'Invalid geometry, ledger or boundary')
        trials[key][minute]=x
    require(len(trials)==152, 'Trial count')
    for key,q in trials.items():
        minutes=range(0,481 if key[2]==16 else 181,15)
        require(sorted(q)==list(minutes), 'Incomplete series')
    return trials

def texture(out):
    # Nguyen et al., 2024 Table 1. Each response uses its own initial value and plateau.
    data=[]
    for lot,kh,seh,kv,sev in [('fresh',.037,.002,.015,.002), ('aged',.020,.001,.027,.007)]:
        for t in range(0,181,5):
            h,v=-expm1(-kh*t),-expm1(-kv*t)
            lo=exp(-(kv+sev)*t)-exp(-(kh-seh)*t)
            hi=exp(-(kv-sev)*t)-exp(-(kh+seh)*t)
            require(lo-1e-14<=h-v<=hi+1e-14, 'SE sensitivity')
            data.append((lot,t,kh,kv,h,v,h-v,lo,hi))
    emit(out/'texture.csv','lot min kH_per_min kV_per_min softening_progress swelling_progress difference low_scenario high_scenario',data)
    return data

def analyse(out,base):
    values=read_trials(out/'trials.csv')
    training=records(base/'entry/training.csv')
    require(len(training)==234, 'Missing grid')
    for coat,scale,ratio in [('true',4,10**-1.75),('false',sqrt(.5),1)]:
        win=min((r for r in training if r['coated']==coat),key=lambda r:float(r['rmse']))
        require(abs(float(win['scale'])-scale)<1e-14 and abs(float(win['ratio'])-ratio)<1e-14,
                'Calibration differs from Phase I')
    target={int(r['s'])//60:r for r in records(base/'haricot/reference.csv') if r['variant']=='sphere'}
    old={(r['trial'],int(r['temp_C']),int(r['minutes'])):float(r['gain_g_per100dry'])
         for r in records(base/'entry/predictions.csv')}
    graph={(int(r['C']),int(r['t_min'])):float(r['graph_estimate'])
           for r in records(base/'haricot/challenge.csv') if r['case']=='sphere'}
    audit=['Core transport and identifiability check. All four input digests match the Phase I checkpoint.',
           '152 isothermal runs. Blotted gain independently reconstructed from retained water and leachate.']
    view={}
    similarity=[]
    coverage=[]
    calibration=[]
    scores=[]
    envelope=[]
    for model in MODELS:
        nominal=values[model,'target',16,100,25000]
        errors=[]
        for m,r in nominal.items():
            t=m*60
            y=(r['X']-.1032)/(1.1437-.1032)
            u=float(target[m]['published_Weibull'])
            if t: errors.append((y-u)**2)
            first=-expm1(-7.7e-5*t)
            calibration.append((model,m,u,first,float(target[m]['Fick_full']),y,y-u))
        rms=sqrt(mean(errors))
        audit.append(f'{model}   16 C Weibull RMSE {rms:.6f}')
        for c in (16,24,55):
            n,tag=(100,'target') if c==16 else (93,'grid')
            nominal=values[model,tag,c,n,25000]
            alias=values[model,'similar',c,n*8,25000]
            diffs=[max(abs(q[k]-alias[m][k]) for m,q in nominal.items())
                   for k in ('X','core_X','edge_X','V_V0','leached_per_dry')]
            require(max(diffs)<1e-9 and abs(nominal[0]['r0_m']/alias[0]['r0_m']-2)<1e-12,'Scale invariance')
            require(nominal[0]['D16_m2s']==4*alias[0]['D16_m2s']
                    and nominal[0]['coat_m']==2*alias[0]['coat_m'], 'Inconsistent similarity parameters')
            similarity.append((model,c,*diffs))
            if c==16: continue
            grid=[(count,ea,v) for (h,s,temp,count,ea),v in values.items() if (h,s,temp)==(model,'grid',c)]
            require(len(grid)==15,'Unexpected factorial')
            for count,ea,run in grid:
                z=[run[m]['gain_g_per100dry'] for m in TIMES]
                d=[g-graph[c,m] for g,m in zip(z,TIMES)]
                e=[g/1.136-graph[c,m] for g,m in zip(z,TIMES)]
                misses=sum(abs(error)>2 for error in d)
                scores.append((model,c,count,ea,mean(d),mean(map(abs,d)),mean(map(abs,e)),misses))
            key=model+'_'+str(c)
            view[key]=[]
            for m,r in nominal.items():
                g=r['gain_g_per100dry']
                scenarios=[v[m]['gain_g_per100dry'] for _,_,v in grid]
                narrow=[v[m]['gain_g_per100dry'] for count,_,v in grid if 87<=count<=100]
                ref=graph.get((c,m))
                wide_lo,wide_hi=min(scenarios),max(scenarios)
                space=values[model,'space',c,n,25000][m]['gain_g_per100dry']-g
                time=values[model,'time',c,n,25000][m]['gain_g_per100dry']-g
                if ref is not None:
                    # Scale-only check. Keep the four models and every setting.
                    low=max(0,ref-2-wide_hi)
                    high=max(0,wide_lo-ref-2)
                    coverage.append((model,c,m,low,high,low*(20/1.136)/100))
                if model.endswith('_fit'):
                    require(abs(g-old[model,c,m])<1e-9,'Changed Phase I fit challenge')
                envelope.append((model,c,m,ref,g,wide_lo,wide_hi,min(narrow),max(narrow),space,time))
                view[key].append([m,ref,g,wide_lo,wide_hi,min(narrow),max(narrow),r['core_X'],r['edge_X']])
            d=next(row for row in scores if row[:4]==(model,c,93,25000))
            audit.append(f'    {c} C MAE dry {d[5]:.5f}   as received {d[6]:.5f} g per 100 g')
    emit(out/'calibration.csv','model min Weibull first_order Fick_full simulated error_vs_Weibull',calibration)
    emit(out/'envelopes.csv','model C min graph nominal minimum maximum min_UK_size max_UK_size delta_grid delta_step',envelope)
    emit(out/'scores.csv','model C count E_Jmol bias_dry MAE_dry MAE_as_received outside_reading_band',scores)
    emit(out/'disagreement.csv','model C min below_g_per100dry above_g_per100dry below_g_per_sample',coverage)
    emit(out/'similarity.csv','model C max_X max_core_X max_edge_X max_V_V0 max_leached_per_dry',similarity)
    audit.append('Maximum dimensionless absolute similarity discrepancy %.4g'%max(max(x[2:]) for x in similarity))
    audit.append('Largest change on separate spatial and temporal refinement at nominal size and activation %.5f, %.5f g/100 g dry'%
                 tuple(max(abs(x[j]) for x in envelope) for j in (-2,-1)))
    for c in (24,55):
        pts=[x for x in envelope if x[:2]==('shell_fit',c) and x[3] is not None and x[3]-2>x[6]]
        audit.append(f'{c} C shell hypothesis. Lower graph reading exceeds largest grid gain at minutes {[x[2] for x in pts]}')
    require(len(coverage)==48 and len(similarity)==12, 'Challenge incomplete')
    curves=texture(out)
    for lot,m,kh,kv,h,v,d,lo,hi in curves:
        if m==30: audit.append(f'{lot} red kidney 95 C. 30 min softening progress {h:.5f}, swelling progress {v:.5f}, difference {d:.5f}, one-SE corners {lo:.5f} to {hi:.5f}')
    audit.append('All numerical checks passed. Calibration and external disagreement are retained. No physical validation.')
    (out/'audit.txt').write_bytes(('\n'.join(audit)+'\n').encode())
    data=json.dumps(view,allow_nan=False,separators=(',',':'))
    html=(ROOT/'inspect.html.in').read_text(encoding='utf-8').replace('/*SERIES*/{}',data)
    (out/'inspect.html').write_bytes(html.encode())

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output',type=Path)
    parser.add_argument('classpath')
    parser.add_argument('phase1',type=Path)
    args=parser.parse_args()
    for name,digest in INPUTS.items():
        require(sha256((args.phase1/name).read_bytes()).hexdigest()==digest,'Phase I digest mismatch '+name)
    out=args.output
    out.mkdir(parents=True,exist_ok=False)
    subprocess.run(['java','-Xmx256m','--class-path',args.classpath,str(ROOT/'SeedChallenge.java'),
                    str(out/'trials.csv')],check=True)
    analyse(out,args.phase1)

if __name__=='__main__':
    main()
