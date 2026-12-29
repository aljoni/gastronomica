"""Reanalysis of Lipids IX records with alternative passive memory laws."""
from pathlib import Path
import argparse
import json
import sys
from zipfile import ZipFile

import numpy as np
import relaxation as model
from pva import HERE, save


def trial(r):
    return model.Trial(r.t,r.e,r.y,r.weights(0))


def intervals(r):
    return {name+str(k):[dwell.window(r,i,sign,k*1.e-4) for i in range(3)]
            for name,sign in [('c',1),('t',-1)] for k in (1,2,4)}


def measure(r,y,windows):
    return dict(area_J_m3=c.chord_areas(r,y),
                delta_Pa={k:[None if z is None else dwell.meaning(r,*z,y) for z in v]
                          for k,v in windows.items()},
                RMSE_Pa=[np.sqrt(np.sum(r.weights(i)*(r.y-y)**2)) for i in range(3)])


def metrics(data, name):
    out = dict(stress_RMSE_Pa=np.sqrt(np.mean([np.square(v[name]['RMSE_Pa']) for v in data])))
    for i in [1,2]:
        a,b = [], []
        for v in data:
            if None not in v[name]['area_J_m3'][i-1:i+1]:
                a.append(np.diff(v[name]['area_J_m3'][i-1:i+1])[0])
                b.append(np.diff(v['observed']['area_J_m3'][i-1:i+1])[0])
        out['loop'+str(i)] = describe(a,b)
    for k in data[0][name]['delta_Pa']:
        pack = lambda n:[m for v in data for m in v[n]['delta_Pa'][k] if m is not None]
        out[k] = describe(pack(name),pack('observed'))
    return out


def describe(a,b):
    if len(a)!=len(b):
        raise ValueError('Unequal scoring coverage')
    return dict(n=len(a), mean=np.mean(a), mae=np.mean(abs(np.subtract(a,b)))) if a else None


def evaluate(rs, group, slip_ref, ix, primary):
    train = [trial(c.first(r)) for r in rs[:3]]
    held = rs[3:]
    if group['held'] != [r.specimen for r in held]:
        raise ValueError('Check partition')
    models = model.calibrate(train,'split')
    c.compare(models['one'][0]['fit_Pa'],group['fits']['maxwell']['fit_Pa'])
    fits = {k:dict(best=f,near=model.envelope(fs)) for k,(f,fs) in models.items()}
    details = {}
    for r in rs:
        windows = intervals(r)
        row = dict(observed=measure(r,r.y,windows))
        for name,(f,_) in models.items():
            y,audit = model.predict(trial(r),f)
            row[name] = dict(**measure(r,y,windows), **audit)
        row['slider'] = measure(r,c.predict(r,'slider',group['fits']['slider'])[0],windows)
        row['slip'] = measure(r,slip.predict(r,slip_ref['fit'])[0],windows)
        for k in ('dual','combined'):
            y = coupled.predict(r,ix['fits'][k])[0]
            row[k] = measure(r,y,windows)
        for k in ('slider','slip','dual','combined','one'):
            c.compare(row[k]['delta_Pa']['c2'],[w['predicted_Pa'][k if k!='one' else 'maxwell']
                      if w else None for w in ix['dwells'][r.specimen]['compression2']])
        details[r.specimen] = row
    tests = [details[r.specimen] for r in held]
    scores = {name:metrics(tests,name) for name in tests[0]}
    c.compare(scores['one']['stress_RMSE_Pa'],group['scores']['maxwell']['held_RMSE_Pa'])
    c.compare(scores['one']['loop1']['mae'],group['scores']['maxwell']['area21_MAE'])
    omitted = {}
    if primary:
        for j,r in enumerate(rs[:3]):
            others = model.calibrate(train[:j]+train[j+1:],'split')
            omitted[r.specimen] = {}
            for name,(f,_) in others.items():
                row = [dict(observed=details[u.specimen]['observed'],
                            est=measure(u,model.predict(trial(u),f)[0],intervals(u))) for u in held]
                score = metrics(row,'est')
                omitted[r.specimen][name] = dict(fit=f,stress_RMSE_Pa=score['stress_RMSE_Pa'],
                                                 loop1=score['loop1'],c2=score['c2'])
        for name,(f,near) in models.items():
            if name!='soft':
                continue
            values = []
            for candidate in near:
                row = [dict(observed=details[u.specimen]['observed'],
                            est=measure(u,model.predict(trial(u),candidate,False)[0],intervals(u)))
                       for u in held]
                score = metrics(row,'est')
                values.append([score['stress_RMSE_Pa'],score['loop1']['mean'],score['c2']['mean']])
            fits[name]['near']['test_RMSE_loop1_c2'] = [model.span(v) for v in np.array(values).T]
    return dict(held=group['held'], fits=fits, scores=scores, records=details, omit=omitted)


def run(path,legacy):
    global c,dwell,slip,coupled
    sys.path.insert(0,str(legacy))
    import conditioning as c
    import dwell
    import slip
    import coupled
    from run import compact
    if tuple(c.cycles.GRIDS['maxwell'])!=model.TAU or tuple(slip.SCALES)!=model.SCALES:
        raise ValueError('Check legacy grids')
    c.digest(path)
    with ZipFile(path) as archive:
        data,refused = c.read_all(archive,1)
    out = dict(source=c.NOTICE,SHA256=c.cycles.DIGEST)
    load = lambda n: json.loads((legacy/(n+'.json')).read_text())
    slip_ref, combined = load('slip'),load('coupled')
    for name in ('primary','native'):
        ref = load(name)
        c.compare(refused,ref['exclusions'])
        out[name] = {}
        for g,rs in data.items():
            if name=='primary':
                rs = [compact(r) for r in rs]
            result = evaluate(rs,ref['groups'][g],slip_ref[name][g],combined[name][g],name=='primary')
            out[name][g] = result
            print(name,g,result['fits']['soft'],flush=True)
            for key,score in result['scores'].items():
                print(key,*(round(a,1) for a in [score['stress_RMSE_Pa'],score['loop1']['mean'],
                      score['loop1']['mae'],score['c2']['mean'],score['c2']['mae']]),flush=True)
    return out


if __name__=='__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('archive',type=Path)
    parser.add_argument('output',type=Path)
    parser.add_argument('--legacy',type=Path,default=HERE.parents[1]/'lipids-ix'/'mechanics',
                        help='Trusted directory containing Lipids IX source')
    args = parser.parse_args()
    save(args.output,run(args.archive,args.legacy),'faber.json')
