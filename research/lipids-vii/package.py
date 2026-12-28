"""Produce offline readers and a compute-on-demand source kit from trusted, checked inputs."""
from pathlib import Path
from hashlib import sha256
import subprocess, sys, zipfile
here=Path(__file__).resolve().parent
repo=here.parents[1]
data=Path(sys.argv[1]).resolve()
dest=Path(sys.argv[2]).resolve()
subprocess.run([sys.executable,'-IB',str(here/'verify.py'),str(data)],check=True)
dest.mkdir()
def sums(entries):
    return ''.join(sha256(b).hexdigest()+'  '+name+'\n' for name,b in sorted(entries.items())).encode()
def pack(key,entries):
    entries['LICENSE']=(repo/'LICENSE').read_bytes()
    entries['NOTICE']=(repo/'NOTICE').read_bytes()
    entries['SHA256SUMS']=sums(entries)
    path=dest/(key+'.zip')
    with zipfile.ZipFile(path,'x') as z:
        for name,b in sorted(entries.items()):
            file=zipfile.ZipInfo(name)
            file.create_system=3
            file.external_attr=0o100644<<16
            z.writestr(file,b,compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
    with zipfile.ZipFile(path,'r') as z:
        if z.testzip() or sorted(z.namelist())!=sorted(entries) or any(z.read(k)!=v for k,v in entries.items()):
            raise ValueError('ZIP comparison failed')
    print(path.name,path.stat().st_size)
offline={'Start.html':(here/'Start.html').read_bytes()}
for name,src in [('Column','columns/index.html'),('Spatial','spatial/index.html'),
                 ('Tracer','tracer/index.html'),('Thermal','Thermal.html')]:
    offline[name+'.html']=(data/src).read_bytes()
for name in ['cross-method.json','phase.json','columns/checks.json','columns/recovery.json',
             'columns/crossings.csv','spatial/receipt.json','refine/errors.csv','tracer/convergence.csv']:
    offline['tables/'+name]=(data/name).read_bytes()
pack('Lipids-VII',offline)
sources=['engine/core/src/main/java/org/gastronomica/ConfinedColumn.java']
sources+=['research/lipids-vii/'+name for name in ('Column.java','viewer.py','lab.py')]
kit={p:(repo/p).read_bytes() for p in sources}
kit['README.txt']="""Gastronomica Research / Lipids VII / Confined Column Branch Lab
Standalone source. Use a JDK 21 and Python 3.9+ in the extracted directory.

python3 -IB research/lipids-vii/lab.py

Open the printed loopback address. Stop with Ctrl+C. Requires no network
connection. Use on a trusted local machine. The Java solve and checkpoints
are private to this session. Server-side results are temporary.
Pause at 60 s, set 10%, click Recompute B and seek to 160 s.
This replaces the comparison, never the base. Export before closing.
The protocol is synthetic, one-dimensional, isothermal, reversible and
saturated. The effluent can return from a flooded bath. No physical
validation. Scientific register and complete study are on GitHub at
https://github.com/aljoni/gastronomica/tree/research/lipids-vii/research/lipids-vii
No Studio installation or modification. Code developed with AI assistance.
""".encode()
pack('Column-Lab-Source',kit)
(dest/'SHA256SUMS').write_bytes(sums({p.name:p.read_bytes() for p in dest.glob('*.zip')}))
