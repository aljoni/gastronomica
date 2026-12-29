"""Rebuild application code and the exact qualified release containers (macOS arm64, Python 3.9, JDK 21)."""
import argparse, gzip, hashlib, io, json, os, shutil, stat, subprocess, sys, tarfile, zipfile, zlib
from pathlib import Path
R = Path(__file__).resolve().parent
SRC = Path.cwd()
def verify(condition,what):
    if not condition: raise ValueError(what)
def pin(data,expected,name):
    actual=hashlib.sha256(data).hexdigest()
    verify(actual==expected,f"Digest mismatch {name}: {actual} expected {expected}")
    return data
def load(name):
    return json.loads((R/(name+'.json')).read_text())
def run(*argv):
    subprocess.run([str(s) for s in argv],check=True)

# Match the order, manifest, data descriptors and DOS attributes in the
# original Homebrew JDK 21.0.13.1 JARs, including on a different JDK vendor.
class JarEntry(zipfile.ZipInfo):
    def _encodeFilenameFlags(self):
        return self.filename.encode('utf-8'),self.flag_bits|2048

def build_classes(output):
    header=load("jars")
    common=SRC/'studio/src/org/gastronomica/studio'
    core=SRC/'engine/core/src/main'
    for label in ('core','macos','portable'):
        dest=output/label
        dest.mkdir()
        args=['javac','--release','21','-proc:none','-encoding','UTF-8','-d',dest]
        if label=='core':
            run(*args,*sorted((core/'java').rglob('*.java')))
            shutil.copyfile(core/'resources/org/gastronomica/ingredients.tsv',dest/'org/gastronomica/ingredients.tsv')
        else:
            paths=sorted(common.glob('*.java'))
            if label=='portable':
                alt=SRC/'studio/portable/src/org/gastronomica/studio'
                paths=[alt/p.name if (alt/p.name).exists() else p for p in paths]
            run(*args,'-cp',output/'core.jar',*paths)
            for rel in ['metal/Finish.metal','metal/Scene.metal','examples/Cream-timing.dcw','examples/Tin-section.dcw']:
                shutil.copyfile(SRC/'studio'/rel,dest/Path(rel).name)
        expected,manifest,order=header[label]
        members={p.relative_to(dest).as_posix() for p in dest.rglob('*') if p.is_file()}
        verify(members=={p for p in order if not p.endswith('/') and not p.startswith('META-INF/')},label+' file set')
        archive=output/(label+'.jar')
        with zipfile.ZipFile(archive,'x') as jar:
            for key in order:
                e=JarEntry(key,(2026,1,1,0,0,0))
                folder=e.is_dir()
                e.create_system=0
                e.create_version=e.extract_version=10 if folder else 20
                if key=='META-INF/': e.extra=bytes.fromhex('feca0000')
                raw=b'' if folder else (manifest.encode() if key=='META-INF/MANIFEST.MF' else (dest/key).read_bytes())
                jar._seekable=folder
                jar.writestr(e,raw,compress_type=0 if folder else 8,compresslevel=6)
                e.external_attr=0
            jar._seekable=True
        pin(archive.read_bytes(),expected,label)
        print('Verified',label,expected,flush=True)
    command=['java','-Xmx1g','-Djava.awt.headless=true']
    if os.uname().machine in ('x86_64','amd64'):
        command+=['-XX:+UnlockDiagnosticVMOptions','-XX:DisableIntrinsic=_dexp,_dlog,_dpow']
    run(*command,'-cp',os.pathsep.join(str(output/(n+'.jar')) for n in ('core','portable')),
        'org.gastronomica.studio.Studio','--calculate-pan',SRC/'studio/release/alpha/Examples/Direct.hob',output/'tutorial')

def assemble(platform,archive,upstream,output):
    payload=load('payload')
    rows=load(platform)
    mac=platform=='macos-arm64'
    iszip=archive.suffix=='.zip'
    if iszip:
        source=zipfile.ZipFile(upstream)
        prefix='Gastronomica Studio 0.1.7/Gastronomica Studio Incorporation Preview.app/Contents/' if mac else 'jdk-21.0.13.1+2-jre/'
    else:
        source=tarfile.open(upstream)
        prefix='jdk-21.0.13.1+2-jre/'
    def read(name,tag):
        if tag is None:return b''
        if tag=='runtime':
            key=prefix+('runtime/' if mac else '')+name.split('/runtime/',1)[1]
            return source.read(key) if iszip else source.extractfile(key).read()
        kind,rel=payload[tag]
        base={'source':SRC,'output':output,'file':R,'launcher':R}[kind]
        raw=(base/rel).read_bytes()
        if kind=='launcher':
            # Carry the ad hoc seal of the reviewed wrapper. The launcher
            # body is unchanged from the pinned 0.1.7 Apple distribution.
            raw=source.read(prefix+'MacOS/Gastronomica Studio Incorporation Preview')[:158640]+raw
        return pin(raw,tag,name)
    with source:
        if iszip:
            with zipfile.ZipFile(archive,'x') as z:
                for name,tag,date,method,attributes,internal,created,extract in rows:
                    e=zipfile.ZipInfo(name,tuple(date))
                    e.create_system=3
                    e.external_attr=attributes
                    e.internal_attr=internal
                    e.create_version=created
                    e.extract_version=extract
                    z.writestr(e,read(name,tag),compress_type=method,compresslevel=6)
        else:
            with archive.open('xb') as sink, gzip.GzipFile(filename='',mode='wb',fileobj=sink,mtime=0,compresslevel=6) as compressed, tarfile.open(fileobj=compressed,mode='w|',format=tarfile.USTAR_FORMAT) as z:
                for name,tag,mode,typ,link in rows:
                    e=tarfile.TarInfo(name)
                    e.mtime=1767225600
                    e.mode,e.type,e.linkname=mode,typ.encode(),link
                    raw=read(name,tag)
                    e.size=len(raw)
                    z.addfile(e,io.BytesIO(raw) if e.isfile() else None)

def main():
    p=argparse.ArgumentParser()
    p.add_argument("scratch",type=Path)
    p.add_argument("--classes-only",action="store_true")
    p.add_argument("--offline",type=Path,help="Directory of the four files in inputs.json")
    a=p.parse_args()
    work=a.scratch.resolve()
    work.mkdir()
    print(sys.version,'zlib',zlib.ZLIB_RUNTIME_VERSION,flush=True)
    build_classes(work)
    if a.classes_only:return
    dest=work/'packages'
    dest.mkdir()
    vendor={}
    for name,h in load('inputs').items():
        src=(a.offline or work)/name
        if not a.offline:
            url=('aljoni/gastronomica/releases/download/studio-v0.1.7/' if name.startswith('Gastronomica') else
                 'adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/')
            run('curl','-fLsS','--retry','4','--proto','=https','-o',src,'https://github.com/'+url+name)
        pin(src.read_bytes(),h,name)
        key='macos-arm64' if name.startswith('Gastronomica') else 'windows-x86_64' if 'windows' in name else 'linux-arm64' if 'aarch64' in name else 'linux-x86_64'
        vendor[key]=src
    for line in (R/'SHA256SUMS').read_text().splitlines():
        expected,name=line.split('  ')
        if not name.startswith('Gastronomica-'):continue
        label=name.split('-alpha-')[1].split('.')[0]
        assemble(label,dest/name,vendor[label],work)
        pin((dest/name).read_bytes(),expected,name)
        print('Verified',name,expected,flush=True)
    shutil.copyfile(R/'SHA256SUMS',dest/'SHA256SUMS')
if __name__=='__main__':main()
