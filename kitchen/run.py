"""Portable research client. JDK 21 + Python 3.9+. No Gradle download or network."""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
MODES = ('oven','egg','pickup','seed')
args = argparse.ArgumentParser(description=__doc__)
args.add_argument('output', type=Path, help='new evidence directory')
args.add_argument('--only', choices=MODES)
args.add_argument('--sweep', action='store_true', help='also run all 21 oven pairs')
opts = args.parse_args()
dest = opts.output.resolve()
dest.mkdir(parents=True)
py = [sys.executable, '-EB']
modes = [opts.only] if opts.only else MODES

def run(cmd, out=None, err=None):
    print('Running', next((str(t) for t in cmd if str(t).endswith('.py')),cmd[0]), out or '', flush=True)
    with (dest/out).open('xb') if out else open(os.devnull,'wb') as a, \
         (dest/err).open('xb') if err else open(os.devnull,'wb') as b:
        status = subprocess.run(cmd, cwd=ROOT, stdout=a if out else None, stderr=b if err else None)
    if status.returncode:
        if err:
            print((dest/err).read_text(encoding='utf-8',errors='replace')[-1600:],file=sys.stderr)
        status.check_returncode()

with tempfile.TemporaryDirectory() as td:
    classes=Path(td)/'classes'
    files=[]
    for folder in ('engine/core/src/main/java','engine/cli/src/main/java','labs/macos/Engine','kitchen'):
        files.extend(sorted(f.relative_to(ROOT) for f in (ROOT/folder).rglob('*.java')))
    # Same name collision and two substitutions as engine/cli/build.gradle.
    wok = Path(td)/'WokTrial.java'
    driver=(ROOT/'wok/Trial.java').read_text(encoding='utf-8')
    wok.write_text(driver.replace('public final class Trial {','public final class WokTrial {')
                   .replace('private Trial() {}','private WokTrial() {}'),encoding='utf-8')
    files.extend([Path('fire/Trial.java'),Path('stir/Study.java'),wok])
    argfile=Path(td)/'sources'
    argfile.write_text(''.join('"'+f.as_posix()+'"\n' for f in files),encoding='utf-8')
    run(['javac','--release','21','-encoding','UTF-8','-Xlint:all','-Werror','-d',classes,'@'+str(argfile)])
    cp=os.pathsep.join((str(classes),'engine/core/src/main/resources'))
    j=['java','-Xmx512m','-cp',cp]
    if 'oven' in modes:
        run(j+['org.gastronomica.cli.Main','--kitchen','pair',dest/'oven'])
        run(py+['kitchen/audit.py',dest/'oven'],'oven-audit.txt')
        run(py+['labs/kitchen/view.py',dest/'oven',dest/'Oven.html'])
        pairs=[dest/'oven']
        if opts.sweep:
            lib=Path(td)/'lib'
            lib.mkdir()
            run(['jar','--create','--file',lib/'research.jar','-C',classes,'.','-C','engine/core/src/main/resources','.'])
            run(py+['kitchen/sweep.py',lib,dest/'sweep'])
            pairs += [dest/'sweep'/('hz4-n%d-r0.3-w1800'%n) for n in (32,64)]
        run(j+['Occupancy',*pairs],'occupancy.csv')
    if 'pickup' in modes:
        run(j+['Carry'],'carry.csv')
        run(j+['Pickup'],'pickup.csv')
        run(j+['Crust','kitchen/observations.csv'],'traces.csv','summary.csv')
        run(py+['kitchen/check_crust.py',dest],'crust-audit.txt')
    if 'seed' in modes:
        run(j+['Haricot',dest/'haricot'])
        run(py+['kitchen/check_seeds.py',dest/'haricot'],'haricot-audit.txt')
        run(j+['Entry',dest/'entry'],'fit.txt')
        run(py+['kitchen/check_entry.py',dest/'haricot',dest/'entry'],'entry-audit.txt')
        run(py+['labs/kitchen/seed.py',dest/'haricot',dest/'entry',dest/'Haricot.html'])
    if 'egg' in modes:
        run(j+['EggStudy',dest/'egg'],'egg-runs.txt')
        run(py+['kitchen/check_eggs.py',dest/'egg'],'egg-audit.txt')
        run(py+['labs/kitchen/egg.py',dest/'egg',dest/'Egg.html'])
with (dest/'SHA256SUMS').open('x',encoding='utf-8',newline='\n') as manifest:
    for file in sorted(dest.rglob('*')):
        if file.is_file() and file != dest/'SHA256SUMS':
            print(hashlib.sha256(file.read_bytes()).hexdigest(), ' '+file.relative_to(dest).as_posix(), file=manifest)
print('Complete. Experimental calculations only. No food safety assessment.')
