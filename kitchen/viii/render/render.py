"""Produce four fixed-scale diagnostic plates from a checked Phase VIII output."""
import argparse
import hashlib
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
KITCHEN = HERE.parents[1]


def digest(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


def render(source, out):
    subprocess.run([sys.executable,'-IB',HERE.parent/'compare.py',source],check=True)
    out.mkdir(parents=True, exist_ok=False)
    sources = [KITCHEN/'vi/render/Cup.java', KITCHEN/'vii/render/ReleaseAtlas.java', HERE/'SealAtlas.java']
    with tempfile.TemporaryDirectory() as temp:
        subprocess.run(['javac','--release','21','-encoding','UTF-8','-Xlint:all','-Werror','-d',temp,*sources],
                       check=True)
        subprocess.run(['java','-Xmx460m','-Djava.awt.headless=true','-Djava.io.tmpdir='+temp,
                        '-cp',temp,'SealAtlas',source,out],check=True)
    with (out/'sources.txt').open('x',encoding='utf8',newline='\n') as stream:
        for path in sources:
            print(digest(path),path.relative_to(KITCHEN).as_posix(),sep='  ',file=stream)
        for name in ('vii.csv','runs.csv','trace.csv','geometry.csv','pockets.csv','SHA256SUMS'):
            print(digest(source/name),name,sep='  ',file=stream)
    paths = sorted(path for path in out.rglob('*') if path.is_file())
    with (out/'SHA256SUMS').open('x',encoding='utf8',newline='\n') as stream:
        for path in paths:
            print(digest(path),path.relative_to(out).as_posix(),sep='  ',file=stream)


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source',type=Path)
    parser.add_argument('dest',type=Path)
    args = parser.parse_args()
    render(args.source.resolve(),args.dest.resolve())
