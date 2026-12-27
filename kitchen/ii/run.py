"""Rebuild British Kitchen II from source. Use a fresh output directory each time."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
PYTHON = [sys.executable, '-EB', '-X', 'utf8']


def run(command, log=None):
    if log is None:
        subprocess.run(command, check=True, cwd=ROOT)
    else:
        with log.open('xb') as target:
            subprocess.run(command, check=True, cwd=ROOT, stdout=target)


def manifest(base):
    for path in sorted(base.rglob('*'), key=lambda p:p.relative_to(base).as_posix()):
        if path.is_file() and path != base/'SHA256SUMS':
            yield hashlib.sha256(path.read_bytes()).hexdigest()+'  '+path.relative_to(base).as_posix()+'\n'


def write_text(target, lines):
    with target.open('x', encoding='utf-8', newline='\n') as stream:
        stream.writelines(lines)


def generate(dest, work, prior):
    if prior is None:
        prior = work/'original'
        run(PYTHON + ['kitchen/run.py',prior,'--sweep'])
    ref = (HERE/'reference.sha256').read_text().splitlines()
    if sorted(line.rstrip('\n') for line in manifest(prior)) != sorted(ref):
        raise SystemExit('Phase I inventory or digest differs from the accepted checkpoint')
    print('Matched',len(ref),'Phase I digests.',flush=True)
    dest.mkdir(parents=True)
    world = dest/'world'
    world.mkdir()
    classes = work/'classes'
    packages = ('engine/core/src/main/java', 'labs/macos/Engine', 'kitchen')
    sources = sorted(p.relative_to(ROOT).as_posix() for name in packages for p in (ROOT/name).rglob('*.java'))
    write_text(work/'sources', ('"'+s+'"\n' for s in sources))
    run(['javac','--release','21','-Xlint:all','-Werror','-encoding','UTF-8',
         '-d',classes,'@'+str(work/'sources')])
    cp = os.pathsep.join(map(str, (classes, ROOT/'engine/core/src/main/resources')))

    def arm(name):
        run(['java','-Xmx500m','-cp',cp,'Integrated',prior,world/name,name,
             world/'reference'], world/(name+'.log'))
        print('Recorded',name,flush=True)

    with ThreadPoolExecutor(3) as jobs:
        first = jobs.submit(arm,'reference')
        tasks = [jobs.submit(arm,'fine')]
        for case in ('phase','batter','seed'):
            tasks.append(jobs.submit(run,PYTHON+[HERE/case/'run.py',dest/case,cp,prior]))
        first.result()
        tasks.extend(jobs.submit(arm,n) for n in ('open','held','resume'))
        for task in tasks:
            task.result()
    run(PYTHON+[HERE/'check_world.py',world,prior],world/'audit.txt')
    run(PYTHON+[HERE/'viewer.py',world,dest/'Kitchen.html'])
    write_text(dest/'SHA256SUMS', manifest(dest))
    print('Passed the integrated numerical checks. No food safety assessment.')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output',type=Path)
    parser.add_argument('--prior',type=Path,help='reuse the original complete Phase I Results after checking every digest')
    opts=parser.parse_args()
    if opts.output.exists():
        parser.error('choose an unused path')
    with tempfile.TemporaryDirectory() as temp:
        generate(opts.output.resolve(), Path(temp), opts.prior.resolve() if opts.prior else None)
