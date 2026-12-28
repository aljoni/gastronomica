"""Phase XII independent droplet temperature and sensor contrasts. Offline with Python 3.9+ and JDK 21."""
import argparse
import hashlib
import os
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]


def sources():
    main = ROOT/'engine/core/src/main'
    files = sorted((main/'java').rglob('*.java')) + sorted(HERE.glob('*.java'))
    for phase, name in [('iii','Expansion'), ('iv','Separation'), ('v','Spatial'), ('vi','Connected'), ('ix','Chamber'), ('x','Film'), ('xi','Mist')]:
        files.append(HERE.parent/phase/(name+'Study.java'))
    return files


def generate(dest):
    dest.mkdir(parents=True, exist_ok=False)
    with tempfile.TemporaryDirectory() as temp:
        arg = Path(temp)/'sources'
        arg.write_text(''.join('"'+p.relative_to(ROOT).as_posix()+'"\n' for p in sources()), encoding='utf8')
        subprocess.run(['javac','--release','21','-encoding','UTF-8','-Xlint:all','-Werror',
                        '-d',temp,'@'+str(arg)], cwd=ROOT, check=True)
        cp = os.pathsep.join([temp,str(ROOT/'engine/core/src/main/resources')])
        java=['java','-Xmx384m','-Djava.io.tmpdir='+temp,'-cp',cp]
        for mode in ('create','resume'):
            subprocess.run(java+['SeedBench',mode,dest,temp], cwd=ROOT, check=True)
        subprocess.run(java+['SeedStudy',dest], cwd=ROOT, check=True)
        subprocess.run([sys.executable,'-IB',HERE/'audit.py',dest], cwd=ROOT, check=True)
    with (dest/'SHA256SUMS').open('x',encoding='utf8',newline='\n') as out:
        for p in sorted(dest.glob('*')):
            if p.is_file() and p.name!='SHA256SUMS':
                out.write(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('dest',type=Path)
    generate(parser.parse_args().dest.resolve())
