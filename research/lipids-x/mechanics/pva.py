"""Read the published PVA workbook without recalculating, editing or extracting it."""
import argparse
import hashlib
import io
import json
import xml.etree.ElementTree as ET
from pathlib import Path
from zipfile import ZipFile

import numpy as np
import relaxation as model

HERE = Path(__file__).resolve().parent
DIGEST = '70cfe35e93ee1421fc5ae4c752f61d11fe83972ae36d2d4321d8e511feeb470f'
NOTICE = ('Data adapted from Schelkow, Peyrow Hedayati, Doß & Böhm (2026), '
          'https://doi.org/10.5281/zenodo.21333840 CC BY 4.0 '
          'https://creativecommons.org/licenses/by/4.0/ . Gastronomica re-referenced, '
          'resampled and fitted the axial data and calculated diagnostic comparisons.')


def read(path):
    payload = path.read_bytes()
    if hashlib.sha256(payload).hexdigest() != DIGEST:
        raise ValueError('Unexpected PVA workbook digest')
    with ZipFile(io.BytesIO(payload)) as book:
        strings = [e.findtext('{*}t').strip() for e in
                   ET.fromstring(book.read('xl/sharedStrings.xml'))]

        def sheet(idx):
            table = ET.fromstring(book.read(f'xl/worksheets/sheet{idx}.xml'))
            return {e.attrib['r']: strings[int(v)] if e.get('t')=='s' else float(v)
                    for e in table.findall('.//{*}c') if (v:=e.findtext('{*}v'))}

        setup = sheet(1)
        if [float(setup[f'C{k}']) for k in range(3,7)] != [.5,3.,30.,30.]:
            raise ValueError('Check test settings')
        geometry = sheet(2)
        info, trials = {}, {}
        for i in range(3,6):
            data = sheet(i)
            name = geometry[f'B{i}']
            length, diameter = (float(geometry[c+str(i)]) for c in 'CD')
            for j,cols in enumerate(('CDE','HIJ','MNO'),1):
                if ([data[k+'3'] for k in cols] != ['s','mm','N'] or name != f'S{i-2}'
                        or data[cols[0]+'1'] != f'Cycle {j}'):
                    raise ValueError('Check sample and units')
                numbers = sorted({int(k[1:]) for k in data if k[0] in cols and int(k[1:])>=4})
                if numbers != list(range(4,4+len(numbers))):
                    raise ValueError('Missing sheet row')
                t,h,f = np.array([[data[c+str(n)] for n in numbers] for c in cols])
                dt = np.diff(t)
                if (abs(t[0])>1.e-8 or abs(t[-1]-36)>.03 or dt.max()>.101
                        or abs(h[0])>.001 or abs(f[0]-.5)>.05 or np.max(abs(h[t>=6.1]-3))>.001):
                    raise ValueError('Check preload, displacement or hold')
                key = f'{name}.{j}'
                e = (h-h[0])/length
                y = (f-f[0])*1.e6/(np.pi*(diameter/2)**2)
                w = .5*(np.r_[dt,0.] + np.r_[0.,dt])/(t[-1]-t[0])
                trials[key] = model.Trial(t,e,y,w)
                info[key] = dict(length_mm=length, diameter_mm=diameter,
                                 first_N=f[0], first_mm=h[0], samples=len(t),
                                 time_s=t[-1], hold_range_mm=np.ptp(h[t>=6.1]))
    return trials, info


def changes(t, y, shift=0.):
    def mean(start):
        z = start+shift
        u = np.r_[z,t[(t>z)&(t<z+.5)],z+.5]
        return np.trapezoid(np.interp(u,t,y),u)*2
    return np.diff([mean(i) for i in (6.,11.,31.)]).tolist()


def rmse(r, y):
    return np.sqrt(np.sum(r.w*(r.y-y)**2))


def fit(train):
    return {mode+'_'+k:v for mode in ('eng','log')
            for k,v in model.calibrate(train,mode).items()}


def sample(t,y):
    return np.round(np.interp(np.arange(145)/4,t,y),3).tolist()


def run(path):
    trials, info = read(path)
    primary = ('S1.1','S2.1')
    train = [trials[k] for k in primary]
    challenge = trials['S3.1']
    fits = fit(train)
    omit = {k:fit([trials[k]]) for k in primary}
    out = dict(source=NOTICE, SHA256=DIGEST, train=primary, protocol=info, models={}, series={})
    for name,r in trials.items():
        out['series'][name] = dict(measured=dict(
            change_Pa=changes(r.t,r.y), shifted_Pa=changes(r.t,r.y,.2),
            stress_Pa=sample(r.t,r.y), strain=sample(r.t,r.e*100)))
    for name,(best,near) in fits.items():
        scores = []
        for f in near:
            y = model.predict(challenge,f,False)[0]
            scores.append([rmse(challenge,y), *changes(challenge.t,y)])
        envelope = model.envelope(near)
        envelope['S3_1_RMSE_early_late_Pa'] = [model.span(v) for v in np.asarray(scores).T]
        sensitivity = {}
        for key in primary:
            f = omit[key][name][0]
            y = model.predict(challenge,f)[0]
            sensitivity[key] = dict(fit=f,S3_1_RMSE_Pa=rmse(challenge,y),
                                    S3_1_change_Pa=changes(challenge.t,y))
        repeat = []
        for key,r in trials.items():
            y,budget = model.predict(r,best)
            err = rmse(r,y)
            if key not in primary and not key.startswith('S3'):
                repeat.append(err**2)
            out['series'][key][name] = dict(RMSE_Pa=err,change_Pa=changes(r.t,y),
                                            shifted_Pa=changes(r.t,y,.2),
                                            stress_Pa=sample(r.t,y),**budget)
        out['models'][name] = dict(fit=best, envelope=envelope, trained_on_one=sensitivity,
                                   S1_S2_repeat_RMSE_Pa=np.sqrt(np.mean(repeat)))
        print(name,best,flush=True)
    for key,v in out['series'].items():
        print(key,*(f'{n} {a.get("RMSE_Pa",0):.1f} {np.round(a["change_Pa"],1)}'
                   for n,a in v.items()))
    return out


def check(got, ref, key=''):
    if isinstance(ref, dict) and ref.keys()==got.keys():
        for k in ref:
            check(got[k],ref[k],key+'/'+k)
    elif isinstance(ref,list) and isinstance(got,list) and len(got)==len(ref):
        for i,(a,b) in enumerate(zip(got,ref)):
            check(a,b,key+'/'+str(i))
    elif isinstance(ref,float) and isinstance(got,float):
        if not np.isclose(got,ref,atol=1.e-8,rtol=1.e-8):
            raise ValueError('Numerical mismatch at '+key)
    elif got != ref:
        raise ValueError('Reference mismatch at '+key)


def save(output, result, filename):
    data = json.dumps(result, allow_nan=False, separators=(',',':'))+'\n'
    reference = HERE/filename
    if reference.is_file():
        check(json.loads(data), json.loads(reference.read_text()))
        print('Numerical checks passed for',filename)
    with output.open('x') as f:
        f.write(data)


if __name__=='__main__':
    p = argparse.ArgumentParser()
    p.add_argument('workbook',type=Path)
    p.add_argument('output',type=Path)
    args = p.parse_args()
    save(args.output,run(args.workbook),'pva.json')
