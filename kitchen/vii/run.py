"""Fresh, offline Phase VII structural experiment. Requires Python 3.9 and JDK 21."""
from pathlib import Path
import argparse, tempfile, hashlib, subprocess, sys, os
HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]


def run(*args):
    subprocess.run(args, check=True, cwd=ROOT)


def generate(path):
    path.mkdir(parents=True,exist_ok=False)
    with tempfile.TemporaryDirectory() as tmp:
        main=ROOT/'engine/core/src/main'
        cpp=[*sorted((main/'java').rglob('*.java')),*sorted(HERE.glob('*.java'))]
        for i,name in zip(('iii','iv','v','vi'),('Expansion','Separation','Spatial','Connected')):
            cpp.append(HERE.parent/i/(name+'Study.java'))
        arg=Path(tmp)/'sources'
        arg.write_text(''.join('"'+p.relative_to(ROOT).as_posix()+'"\n' for p in cpp),encoding='utf8')
        run('javac','--release','21','-encoding','UTF-8','-Xlint:all','-Werror','-d',tmp,'@'+str(arg))
        java=['java','-Xmx450m','-cp',os.pathsep.join([tmp,str(main/'resources')])]
        for program in ('MechanicsBench','ReleaseStudy','LoadPath'):
            run(*java,program,path)
        for mode in ('prepare','resume'):
            run(*java,'ReleaseRestart',mode,path/'kitchen')
        run(sys.executable,'-IB',HERE/'restart_check.py',path/'kitchen')
        run(sys.executable,'-IB',HERE/'audit.py',path)
    with (path/'SHA256SUMS').open('x',encoding='utf8',newline='\n') as w:
        for p in sorted(path.rglob('*'),key=lambda x:x.relative_to(path).as_posix()):
            if p.is_file() and p!=path/'SHA256SUMS':
                w.write(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.relative_to(path).as_posix()+'\n')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('dest',type=Path)
    generate(parser.parse_args().dest.resolve())
