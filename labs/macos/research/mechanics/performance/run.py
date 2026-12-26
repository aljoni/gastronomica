"""Time Lab experiment stepping against its matching Core JARs. Requires Java 21."""
from pathlib import Path
import csv
import hashlib
import os
import statistics
import subprocess
import tempfile

here = Path(__file__).resolve().parent
lab = here.parents[2]
data = ['core,mode,cells,columns,rep,mass_g,cpu_ms,wall_ms']
sources = [here/'run.py', here/'BaconTime.java', here/'CurrentBacon.java']
results = {}
for v, engine, driver in [('0.5.0', here.parent/'legacy', 'BaconTime'),
                          ('0.6.0', here.parent/'frozen'/'Engine', 'CurrentBacon')]:
    jar = lab/'lib'/('gastronomica-'+v+'.jar')
    files = sorted(engine.glob('*.java'))
    sources.extend([jar]+files)
    print('Compiling and running', v, flush=True)
    with tempfile.TemporaryDirectory() as d:
        files.append(here/'BaconTime.java')
        if driver != 'BaconTime':
            files.append(here/'CurrentBacon.java')
        subprocess.run(['javac','--release','21','-cp',jar,'-d',d,*files],check=True)
        lines = subprocess.check_output(['java','-Xms256m','-Xmx512m','-cp',
                d+os.pathsep+str(jar),driver],text=True).splitlines()
        data.extend(lines)

for row in csv.DictReader(data):
    key = row['core'], row['mode'], int(row['cells'])
    results.setdefault(key, []).append(row)
assert len(results)==21
for n in [16,40,96]:
    assert results['0.5.0','moving',n][0]['mass_g']==results['0.6.0','moving',n][0]['mass_g']
summary = ['core,mode,cells,columns,mass_g,cpu_med_ms,cpu_min_ms,cpu_max_ms,wall_med_ms']
for key,rows in sorted(results.items()):
    assert len(rows)==5
    cpu = [float(r['cpu_ms']) for r in rows]
    wall = [float(r['wall_ms']) for r in rows]
    summary.append(','.join([*map(str,key),rows[0]['columns'],rows[0]['mass_g'],
                  *(f'{v:.3f}' for v in [statistics.median(cpu),min(cpu),max(cpu),statistics.median(wall)])]))
(here/'observed.csv').write_text('\n'.join(data)+'\n')
(here/'summary.csv').write_text('\n'.join(summary)+'\n')
(here/'inputs.sha256').write_text(''.join(
    hashlib.sha256(p.read_bytes()).hexdigest()+'  '+str(p.relative_to(lab))+'\n' for p in sources))
print('\n'.join(summary))
