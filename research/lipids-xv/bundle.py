"""Build the portable offline Java source kit for the public research branch."""
from pathlib import Path
import hashlib,sys,zipfile
here=Path(__file__).resolve().parent
root=here.parent.parent
out=Path(sys.argv[1])
def sha(data):return hashlib.sha256(data).hexdigest()
files={k:(root/k).read_bytes() for k in ('LICENSE','NOTICE')}
files['Credits.txt']=(here/'Credits.txt').read_bytes()
for path in sorted((here/'lab').iterdir()):
    if path.name in ('BreakingFree.md','Start.txt','Explore.command','Explore.cmd','movie.sh') or path.suffix in ('.gisle','.mshot'):
        files[path.name]=path.read_bytes()
for k in 'IslandRun IslandSurface IslandView IslandLab IslandPlate Checks IslandDeskCheck IslandImageCheck'.split():
    files['source/'+k+'.java']=(here/'lab'/(k+'.java')).read_bytes()
# The immutable XV source kit must retain its pre-XIX sheet-only rig.
# XV's numerical regression still compiles the live Core from the repository.
files['source/IslandRig.java']=(here/'archive/IslandRig.java').read_bytes()
for k in 'IslandBody IslandFilm'.split():
    files['source/'+k+'.java']=(root/'engine/core/src/main/java/org/gastronomica'/(k+'.java')).read_bytes()
files['source/IslandStudies.java']=(here/'IslandStudies.java').read_bytes()
files['SHA256SUMS']=''.join(sha(files[k])+'  '+k+'\n' for k in sorted(files)).encode()
dest=out/'Breaking-Free.zip'
with zipfile.ZipFile(dest,'x') as archive:
    for k in sorted(files):
        z=zipfile.ZipInfo(k,(2000,1,1,0,0,0))
        z.create_system=3
        z.external_attr=0o100644<<16
        archive.writestr(z,files[k],zipfile.ZIP_DEFLATED,compresslevel=9)
with zipfile.ZipFile(dest) as z:
    if z.testzip() or {n:z.read(n) for n in z.namelist()}!=files:raise ValueError("Packaging mismatch")
print(sha(dest.read_bytes())+'  '+dest.name)
