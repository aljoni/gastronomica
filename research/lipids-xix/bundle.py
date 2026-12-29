"""Build the portable offline Java source kit for the public research branch."""
from pathlib import Path
import hashlib,sys,zipfile
here=Path(__file__).resolve().parent
root=here.parent.parent
out=Path(sys.argv[1])
def sha(data):return hashlib.sha256(data).hexdigest()
files={k:(root/k).read_bytes() for k in ('LICENSE','NOTICE')}
for name in ('Credits.txt','Guide.md','Start.txt','Explore.command','Explore.cmd','Direct.md','Direct.csv','DirectChecks.java','Coupling.md','Coupling.csv','CouplingFilm.csv','CouplingHigh.csv','Coupling.java'):
    files[name]=(here/name).read_bytes()
for folder in ('lab','heat','oil','interface','structure'):
    for path in sorted((here/folder).iterdir()):
        if path.suffix in ('.java','.md','.py','.sh','.json','.csv','.hob','.mshot'):
            files[folder+'/'+path.name]=path.read_bytes()
for unit in 'IslandRig IslandBody IslandFilm Bridge PanHeat PanSample PanOil PanPatch'.split():
    files['source/'+unit+'.java']=(root/'engine/core/src/main/java/org/gastronomica'/(unit+'.java')).read_bytes()
files['SHA256SUMS']=''.join(sha(files[k])+'  '+k+'\n' for k in sorted(files)).encode()
dest=out/'Into-the-Frying-Pan.zip'
with zipfile.ZipFile(dest,'x') as archive:
    for k in sorted(files):
        z=zipfile.ZipInfo(k,(2000,1,1,0,0,0))
        z.create_system=3
        z.external_attr=0o100644<<16
        archive.writestr(z,files[k],zipfile.ZIP_DEFLATED,compresslevel=9)
with zipfile.ZipFile(dest) as z:
    if z.testzip() or {n:z.read(n) for n in z.namelist()}!=files:raise ValueError("Packaging mismatch")
print(sha(dest.read_bytes())+'  '+dest.name)
