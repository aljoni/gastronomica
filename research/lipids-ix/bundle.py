"""Package only the named offline readers, legal notices and per-file checksums."""
from pathlib import Path
import hashlib,sys,zipfile
here=Path(__file__).resolve().parent
run=Path(sys.argv[1])
root=here.parent.parent
def digest(b):return hashlib.sha256(b).hexdigest()
files={k:(root/k).read_bytes() for k in ('LICENSE','NOTICE')}
for k,p in [('Credits.txt',here/'Credits.txt'),('Start.html',here/'index.in'),
            ('Cycles.html',run/'phase/Cycles.html'),('Conveyor.html',run/'adaptive/Conveyor.html'),
            ('conditioning.html',run/'conditioning.html')]:
    files[k]=p.read_bytes()
files['SHA256SUMS']=''.join(digest(files[k])+'  '+k+'\n' for k in sorted(files)).encode()
out=run/'Lipids-IX.zip'
with zipfile.ZipFile(out,'x',zipfile.ZIP_DEFLATED,compresslevel=9) as z:
    for k in sorted(files):
        meta=zipfile.ZipInfo(k,(2000,1,1,0,0,0))
        meta.create_system=3
        meta.external_attr=0o100644<<16
        z.writestr(meta,files[k],zipfile.ZIP_DEFLATED,compresslevel=9)
with zipfile.ZipFile(out) as z:
    if z.testzip() or {k:z.read(k) for k in z.namelist()}!=files:raise ValueError("Archive mismatch")
print(digest(out.read_bytes())+'  '+out.name)
