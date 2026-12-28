"""Regenerate the thermal-joint study offline with JDK 21 and Python 3.9+."""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]


def generate(dest):
    dest.mkdir(parents=True, exist_ok=False)
    main = ROOT/'engine/core/src/main'
    sources = sorted((main/'java').rglob('*.java')) + [HERE.parent/'drying'/'DryingStudy.java',HERE.parent/'contraction'/'ContractionStudy.java',HERE/'ContactStudy.java']
    sources += [ROOT/'labs/macos/Engine'/name for name in ('Experiment.java', 'StripTrial.java')]
    with tempfile.TemporaryDirectory() as temp:
        arg = Path(temp)/'sources'
        arg.write_text(''.join('"'+p.relative_to(ROOT).as_posix()+'"\n' for p in sources), encoding='utf8')
        subprocess.run(['javac', '--release', '21', '-encoding', 'UTF-8', '-Xlint:all', '-Werror',
                        '-d', temp, '@'+str(arg)], cwd=ROOT, check=True)
        cp = os.pathsep.join([temp, str(main/'resources')])
        subprocess.run(['java', '-Xmx384m', '-Djava.io.tmpdir='+temp, '-cp', cp,
                        'ContactStudy', dest], cwd=ROOT, check=True)
        subprocess.run([sys.executable, '-IB', HERE/'audit.py', dest], cwd=ROOT, check=True)
    with (dest/'SHA256SUMS').open('x', encoding='utf8', newline='\n') as out:
        for path in sorted(dest.glob('*')):
            if path.is_file() and path.name!='SHA256SUMS':
                out.write(hashlib.sha256(path.read_bytes()).hexdigest()+'  '+path.name+'\n')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('dest', type=Path)
    generate(parser.parse_args().dest.resolve())
