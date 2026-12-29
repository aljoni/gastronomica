"""Small reproducible source kit, no external assets or binaries."""
from pathlib import Path
import hashlib,sys,zipfile
here=Path(__file__).resolve().parent
root=here.parent.parent
out=Path(sys.argv[1])
def sha(data):return hashlib.sha256(data).hexdigest()
files={k:(root/k).read_bytes() for k in ('LICENSE','NOTICE')}
files['Credits.txt']=(here/'Credits.txt').read_bytes()
files['Under-load.html']=(out/'Under-load.html').read_bytes()
for k in ('Start.txt Explore.cmd Explore.command Turning.gcam Release.gcam Return.gvol Valve.gvol '
          'Return-verified.gvol Valve-verified.gvol Viewport.md Experiments.md movie.sh').split():
    files[k]=(here/'volume'/k).read_bytes()
for k in 'Column Press VolumeRun VolumeView VolumePlate VolumeLab VolumeViewCheck VolumeCheck'.split():
    files['source/'+k+'.java']=(here/'volume'/(k+'.java')).read_bytes()
for k in 'Checks Component Ingredient LipidHeating MeltSpectrum TiltingFilm PoreVolume'.split():
    files['source/'+k+'.java']=(root/'engine/core/src/main/java/org/gastronomica'/(k+'.java')).read_bytes()
files['SHA256SUMS']=''.join(sha(files[k])+'  '+k+'\n' for k in sorted(files)).encode()
dest=out/'Lipids-XI.zip'
with zipfile.ZipFile(dest,'x') as archive:
    for k in sorted(files):
        z=zipfile.ZipInfo(k,(2000,1,1,0,0,0))
        z.create_system=3
        z.external_attr=0o100644<<16
        archive.writestr(z,files[k],zipfile.ZIP_DEFLATED,compresslevel=9)
with zipfile.ZipFile(dest) as z:
    if z.testzip() or {n:z.read(n) for n in z.namelist()}!=files:raise ValueError("Packaging mismatch")
print(sha(dest.read_bytes())+'  '+dest.name)
