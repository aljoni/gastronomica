"""Regenerate all Phase VI experiments in a new directory. No downloaded dependencies."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
BASE = HERE.parents[1]


def run(*command):
    subprocess.run(command, cwd=BASE, check=True)


def generate(dest,work):
    classes = work/'classes'
    src = work/'sources'
    main = BASE/'engine/core/src/main'
    paths = sorted(p.relative_to(BASE).as_posix() for p in
                   [*(main/'java').rglob('*.java'),HERE.parent/'iii/ExpansionStudy.java',HERE.parent/'iv/SeparationStudy.java',HERE.parent/'v/SpatialStudy.java',*HERE.glob('*.java')])
    with src.open('x',encoding='utf-8',newline='\n') as f:
        f.writelines('"'+s+'"\n' for s in paths)
    run('javac','--release','21','-Xlint:all','-Werror','-encoding','UTF-8','-d',classes,'@'+str(src))
    java = ['java','-Xmx400m','-cp',os.pathsep.join(map(str,(classes,main/'resources')))]
    py = [sys.executable,'-EB','-X','utf8']
    with ThreadPoolExecutor(2) as jobs:
        grid = jobs.submit(run,*java,'ConnectedGrid',dest)
        run(*java,'org.gastronomica.Bench',dest)
        run(*java,'ConnectedStudy',dest)
        run(*java,'ConnectedRestart','prepare',dest/'kitchen')
        run(*java,'ConnectedRestart','resume',dest/'kitchen')
        run(*py,HERE/'restart_check.py',dest/'kitchen',dest/'traces.csv')
        run(*java,'EndpointProbe',dest)
        for name in ('audit','audit_failures','support','viewer'):
            run(*py,HERE/(name+'.py'),dest)
        grid.result()
    run(*py,HERE/'analyse.py',dest)
    run(*py,HERE.parent/'v/measurement/challenge.py','--self-test')
    run(*py,HERE.parent/'v/measurement/challenge.py',dest/'predictions.csv')
    run(*py,HERE/'render/challenge.py',dest)
    with (dest/'SHA256SUMS').open('x',encoding='utf-8',newline='\n') as f:
        for path in sorted(dest.rglob('*'),key=lambda p:p.relative_to(dest).as_posix()):
            if path.is_file() and path!=dest/'SHA256SUMS':
                f.write(hashlib.sha256(path.read_bytes()).hexdigest()+'  '+path.relative_to(dest).as_posix()+'\n')
    print('Recorded Phase VI. Research only. No assessment of food safety.')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output',type=Path)
    dest=parser.parse_args().output.resolve()
    dest.mkdir(parents=True,exist_ok=False)
    with tempfile.TemporaryDirectory() as temp:
        generate(dest,Path(temp))
