"""Rebuild every perturbation from the original study, preserve rejected solves."""
import csv
import io
from contextlib import redirect_stdout
from pathlib import Path
import subprocess
from concurrent.futures import ThreadPoolExecutor
import sys

from audit import audit, compare


def run(case):
    hz, grid, rate, warm = case
    dest = root / ('hz%d-n%d-r%s-w%d' % case)
    command = ['java', '-Xmx256m', '-cp', str(lib / '*'), 'org.gastronomica.cli.Main',
               '--kitchen', 'pair', str(dest), *map(str, case)]
    status = subprocess.run(command, capture_output=True, text=True)
    if status.returncode:
        (root/(dest.name+'.log')).write_text(status.stdout+status.stderr)
        return list(case)+['failed']
    a, p = audit(dest, 'closed')
    b, q = audit(dest, 'opened')
    with_text = io.StringIO()
    with redirect_stdout(with_text):
        compare(a,b)
    (dest/'audit.txt').write_text(with_text.getvalue())
    delta = lambda t, key: b[t][key]-a[t][key]
    peak = max(range(480,1201), key=lambda t: abs(delta(t,'centreC')))
    # Same coordinate within each specimen, at half of the current depth.
    for rec in ('opened', 'closed'):
        fields = list(csv.DictReader((dest/(rec+'-field.csv')).open()))
        if len(fields) != 121*grid:
            raise ValueError('wrong field count')
        trace = a if rec == 'closed' else b
        for i in range(121):
            block = fields[i*grid:(i+1)*grid]
            for j, c in enumerate(block):
                if not (float(c['bakeS']) == i*10 and float(c['cell']) == j and float(c['co2Kg']) == 0
                        and float(c['volumeM3']) > 0 and 0 <= float(c['waterKg']) <= float(c['massKg'])
                        and 0 <= float(c['temperatureC']) <= 280 and 0 <= float(c['gelatinized']) <= 1
                        and 0 <= float(c['coagulated']) <= 1):
                    raise ValueError('Unexpected cell inventory')
            for k,v in [('waterKg','waterG'),('massKg','massG')]:
                if abs(sum(float(c[k]) for c in block)*1000-trace[10*i][v]) > 1e-9:
                    raise ValueError('field sum differs')
    values = [a[480]['heater'],a[480]['airC'],delta(500,'airC'),delta(500,'tinC'),
              delta(500,'topC'),delta(500,'centreC'),delta(peak,'centreC'),peak,
              a[-1]['centreC'],a[-1]['massG'],delta(-1,'massG'),delta(-1,'centreC'),
              delta(-1,'electricJ'),max(p['energy_J'],q['energy_J']),max(p['mass_kg'],q['mass_kg'])]
    return list(case)+['pass']+values


if __name__ == '__main__':
    lib = Path(sys.argv[1]).resolve()
    root = Path(sys.argv[2])
    root.mkdir()
    cases = [(h,16,.3,1800) for h in (1,2,4,8,16)] + [(4,n,.3,1800) for n in (8,32,64,128)]
    cases += [(4,16,r,1800) for r in (.10,.20,.45,.60)] + [(4,16,.3,t) for t in range(1820,1961,20)]
    with ThreadPoolExecutor(max_workers=3) as team:
        rows = list(team.map(run,cases))
    with (root/'sensitivity.csv').open('w',newline='') as out:
        w = csv.writer(out,lineterminator='\n')
        w.writerow('Hz,cells,openPerS,preheatS,status,heater480,air480,dAir500,dTin500,dTop500,dCentre500,dCentrePeak,peakS,centreClosed1200,massClosedG1200,dMassG1200,dCentre1200,dElectricJ1200,maxJ,maxKg'.split(','))
        w.writerows(rows)
    print(len(rows),'pairs, failures',sum(r[4]!='pass' for r in rows))
    if any(r[4]!='pass' for r in rows):
        raise SystemExit(1)
