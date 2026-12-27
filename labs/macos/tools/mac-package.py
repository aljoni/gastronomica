"""Collect the checked Apple Silicon app, runtime recipe and examples for local review."""
from pathlib import Path
import hashlib
import shutil
import subprocess
import sys
import zipfile
import tempfile

mac = Path(__file__).resolve().parent.parent
recipe, source, out = map(Path, sys.argv[1:])
if hashlib.sha256(source.read_bytes()).hexdigest() != '222ab0f4f790dc93fc244eca0bafaa60976154141cc77ccbd83e5012c6ce8b8d':
    raise ValueError("Expected the pinned upstream source companion.")
# Work on a new byte copy. Cloud storage may attach FinderInfo after a signed build.
stage = tempfile.TemporaryDirectory()
app = Path(stage.name) / 'Gastronomica Lab.app'
if subprocess.check_output(['plutil','-extract','CFBundleShortVersionString','raw',mac / 'build/Gastronomica Lab.app/Contents/Info.plist'], text=True).strip() != '0.6.0':
    raise ValueError('Historical Homebrew package only. For Lab 0.7.0 use labs/wok/package-mac.sh with Temurin.')
subprocess.run(['ditto','--norsrc','--noextattr',mac / 'build/Gastronomica Lab.app',app],check=True)
subprocess.run(['codesign','--verify','--strict','--deep',app], check=True)
if '21.0.13.1' not in (app / 'Contents/Resources/runtime/release').read_text():
    raise ValueError('Update runtime source provenance for this JDK before packaging.')
out.mkdir(exist_ok=True,parents=True)
shutil.copyfile(source,out / source.name)
with zipfile.ZipFile(out / 'Gastronomica-Lab-0.6.0-macos-arm64.zip','w',zipfile.ZIP_DEFLATED) as z:
    for p in sorted(app.rglob('*')):
        if p.is_symlink():
            raise ValueError('Review symlinks before packaging')
        if p.is_file() and not p.name.startswith('.'):
            z.write(p,Path('Gastronomica Lab 0.6.0.app')/p.relative_to(app))
    for key in ['LICENSE','NOTICE','THIRD_PARTY.md']:
        z.write(mac.parents[1]/key,key)
    for p in sorted((mac/'examples').glob('*.json')):
        z.write(p,p.relative_to(mac))
    for key in ['LICENSE.txt','openjdk@21.rb']:
        z.write(recipe/key,'Runtime-source/'+key)
    z.writestr('Runtime-source/README.txt',(recipe/'README.txt').read_text().replace('Lab 0.4.0','Lab 0.6.0')
               .replace('from this same release','from this candidate folder or the previous public release')
               .replace('in Gastronomica-source.zip','in the accompanying source tree'))
    z.writestr('INSTALL.txt','''Experiment > Film studies (offline) opens the four numerical studies in your browser.
Apple Silicon, macOS 14 or later. Extract with Finder. Verify the SHA-256
digest first. Open the versioned app from a separate folder to preserve earlier
installations. Ad hoc signed for local evaluation, without Developer ID or
notarisation. Respect Gatekeeper warnings. The Java runtime is included.

Choose Experiment > Replay & verify with a JSON in examples, or use Pan, Oven
or a fresh specimen. Space runs or pauses, period steps, T turns, C sections,
I inspects and R transfers. The app stores recordings where you explicitly save
them. To uninstall, remove this version of the app. Keep your experiments.

Experimental software. Do not use it to assess food safety.
''')
