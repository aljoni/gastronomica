"""Offline reader. No file discovery or machine paths in the package."""
from pathlib import Path
import hashlib,sys,zipfile
here=Path(__file__).resolve().parent
out,target=map(Path,sys.argv[1:])
files={'Start.html':here/'Start.html','Phase.html':out/'phase/Phase.html',
       'Cycles.html':out/'cycles.html' if (out/'cycles.html').exists() else here/'porous/cycles.html',
       'Receiver.html':out/'receiver/series/Receiver.html','Pulse.html':out/'adaptive/pulse.html',
       'Credits.txt':here/'Credits.txt','LICENSE':here/'../../LICENSE','NOTICE':here/'../../NOTICE'}
manifest=[]
with zipfile.ZipFile(target,'x') as z:
    def store(name,data):
        obj=zipfile.ZipInfo(name,date_time=(2026,1,1,0,0,0))
        obj.create_system=3
        obj.external_attr=0o100644<<16
        z.writestr(obj,data,compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
    for name,p in files.items():
        data=p.read_bytes()
        manifest.append(hashlib.sha256(data).hexdigest()+'  '+name+'\n')
        store(name,data)
    store('SHA256SUMS',''.join(manifest).encode())
with zipfile.ZipFile(target) as z:
    assert not z.testzip() and len(z.infolist())==9
    for name,p in files.items():assert z.read(name)==p.read_bytes()
