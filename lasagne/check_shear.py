"""Cross-check data flow from SI coefficients to Core, blocking and temporal results."""
import csv, json, math, sys
from pathlib import Path

def require(ok, error):
    if not ok:
        raise ValueError(error)

def records(path):
    with path.open(encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f))

def check(fit, run):
    modes = json.loads((fit/'coefficients.json').read_text())
    shapes = ('original','five','nine')
    frequencies = records(fit/'frequencies.csv')
    answers = {(row['model'],float(row['omegaRadS'])):row for row in frequencies}
    timed = records(run/'harmonic.csv')
    require(len(timed)==729, '3 families × 81 frequencies × 3 discretisations required')
    discrepancies = []
    for i,row in enumerate(timed):
        family = shapes[i//243]
        w = 10**(((i//3)%81-40)/40)
        point = answers[family,w]
        require(row['model']==family and int(row['steps'])==(128,512,2048)[i%3]
                and math.isclose(w,float(row['omegaRadS']),rel_tol=1e-14), 'Mismatched harmonic grid')
        for estimate,exact,observed in [('storagePa','storagePa','fourierStoragePa'),
                                       ('lossPa','lossPa','fourierLossPa')]:
            reference = float(point[estimate])
            delta = abs(float(row[exact])/reference-1)
            require(delta < 1e-13,'Core and analysis differ')
            discrepancies.append(delta)
            err=abs(float(row[observed])/reference-1)
            require(err < (.005,.0004,.0001)[i%3],'Inaccurate harmonic response')
        require(abs(float(row['energyResidualJm3']))<1e-13 and float(row['workJm3'])>0
                and abs(float(row['maxCycleClosure']))<1e-14,'Cycle failed')
    holds=records(run/'relaxation.csv')
    require(len(holds)==27,'Incomplete hold')
    for j,row in enumerate(holds):
        key=shapes[j//9]
        t=(.001,.01,.1,1,8,10,30,100,300)[j%9]
        require(row['model']==key and float(row['seconds'])==t,'Mismatched hold')
        expected=math.fsum(g*math.exp(-t/u) for u,g in zip(modes[key]['tauS'],modes[key]['moduliPa']))
        for k in ('relaxationPa','recoveredPa'):
            require(math.isclose(float(row[k]),expected,rel_tol=1e-12,abs_tol=1e-16),'Hold mismatch')
    histories=records(run/'schedule.csv')
    require(len(histories)==321,'Incomplete shear schedule')
    out={}
    for index,name in enumerate(shapes):
        r=histories[107*index:107*(index+1)]
        require(all(x['model']==name and float(x['sourceS'])==2355+i and float(x['elapsedS'])==i
                    and abs(float(x['residualJm3']))<1e-13 for i,x in enumerate(r)), 'Bad timeline')
        require(float(r[-1]['shear'])==.0002,'Unexpected total shear')
        out[name]=[float(r[j]['stressPa'])/float(r[88]['stressPa']) for j in (96,106)]
    print('PASS 729 harmonic cycles, 27 holds and 321 samples in three shear histories')
    print('Maximum fractional difference in analytical moduli',max(discrepancies))
    print('Fraction of end-of-loading stress remaining after 8 and 18 s (small shear only)',out)
    for n in (128,512,2048):
        rows=[r for r in timed if int(r['steps'])==n]
        print(n, 'steps per cycle. Peak modulus error (fraction)',max(float(x['maxRelativeError']) for x in rows),
              'max energy closure error (J/m³)',max(abs(float(x['energyResidualJm3'])) for x in rows))

if __name__=='__main__':
    check(*map(Path,sys.argv[1:]))
