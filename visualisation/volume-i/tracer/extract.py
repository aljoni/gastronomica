"""Observe VII's actual tagged state on six grids. JDK 21 and Python 3.9+."""
from pathlib import Path
import argparse, csv, hashlib, json, shutil, subprocess, tempfile

HASH={
  'Crossing.java':'6de81265bf8064bead70f8b011b1ea0301ecff422660e1436ab67d4f48980158',
  'Column.java':'37addf2794ab08a6848af1035f15c828cea38da8480043cc8bb9d8bc7e22a286',
  '../../engine/core/src/main/java/org/gastronomica/ConfinedColumn.java':'b78a0809e97b2f122ba0bb1e1576fee02970372e3360cf148e79ba3bbefda1c7',
  'scale-reference.csv':'cb734b1565a76cb0876a3baf642dcc3766107d525669fa9a6850f0f5dda5ab90'}
# This passive recorder reads only the current accepted state and a pair of tag totals.
HOOK="""
    private static java.io.DataOutputStream frames;
    static void observe(int n, double V, double phi, State s, double[] tag, double[] exported) {
        if (s.seconds()%2!=0) return;
        try {
            frames.writeDouble(s.seconds());
            frames.writeDouble(exported[0]);
            frames.writeDouble(exported[1]);
            for(int i=3*n/4; i<n; i++) {
                frames.writeDouble(tag[i]);
                frames.writeDouble(V*(phi-s.at(i)));
            }
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
"""
RUN="""
    public static void main(String[] args) throws Exception {
        try(var out=new java.io.DataOutputStream(new java.io.BufferedOutputStream(
                java.nio.file.Files.newOutputStream(java.nio.file.Path.of(args[1]),
                        java.nio.file.StandardOpenOption.CREATE_NEW)))) {
            frames=out;
            run("base",Integer.parseInt(args[0]),.015625,true,true);
        }
    }
}
"""

def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def require(condition,msg):
    if not condition: raise ValueError(msg)
def instrument(code):
    start='        while(s.seconds()<160){'
    end='        }\n        if(!(err<'
    call='observe(n,V,phi,s,tag,exported);'
    require(code.count(start)==code.count(end)==1,'Observer insertion sites changed')
    body=code.split('    public static void main(')[0]
    return body.replace(start,'        '+call+'\n'+start).replace(end,'            '+call+'\n'+end)+HOOK+RUN

def main(args):
    src=args.repo.resolve()/'research/lipids-vii'
    fixtures=Path(__file__).with_name('reference.sha256').read_text().splitlines()
    expected={name:sha for sha,name in (line.split() for line in fixtures)}
    dest=args.path.resolve()
    for path,sha in HASH.items():
        require(digest(src/path)==sha,'Unexpected VII source '+path)
    with (src/'scale-reference.csv').open(encoding='ascii') as f:
        reference={int(r['layers']):r for r in csv.DictReader(f) if r['method']=='Fraction'}
    require(sorted(reference)==[640,1280,2560,5120,10240,20480],'Missing resolution')
    dest.mkdir(parents=True,exist_ok=True)
    device=dest.stat().st_dev
    with tempfile.TemporaryDirectory(dir=dest) as tmp:
        work=Path(tmp)
        file=work/'Crossing.java'
        file.write_text(instrument((src/'Crossing.java').read_text(encoding='utf8')),encoding='utf8')
        subprocess.run(['javac','-encoding','UTF-8','--release','21','-d',str(work),
                        str(file),str(src/'Column.java'),str(src/list(HASH)[2])],check=True)
        for n,r in sorted(reference.items()):
            name=f'{n}.bin'
            output=dest/str(n)
            record_bytes=81*(3+n//2)*8
            if output.exists():
                old=json.loads((output/'manifest.json').read_text())
                require(old['sha256']==digest(output/name)==expected[f'{n}/{name}'] and old['reference']==r and
                        old['hook']==digest(file) and (output/name).stat().st_size==record_bytes,'Incomplete trial')
                print(n,'previously captured and verified',flush=True)
                continue
            require(device==dest.stat().st_dev and shutil.disk_usage(dest).free>record_bytes+32*1024**2,
                    'volume changed or insufficient space')
            phase=work/str(n)
            phase.mkdir()
            record=phase/name
            run=subprocess.run(['java','-Xmx128m','-XX:-UsePerfData','-cp',str(work),'Crossing',str(n),str(record)],
                               check=True,stdout=subprocess.PIPE,text=True)
            row=run.stdout.strip().split(',')
            require(row[:3]==['base',str(n),r['dt_s']] and row[4]==row[6]=='0.0' and r['status']=='accepted',
                    'Protocol change or unexpected ordered export')
            observed=[row[i] for i in (3,5,7,8,9)]
            keys='expelled_uL donor_piston_uL donor_bath_uL tag_error_m3 volume_error_m3'.split()
            require(observed==[r[k] for k in keys],'Mismatch with VII '+repr(observed))
            require(record.stat().st_size==record_bytes,'Wrong frame count')
            info=dict(sha256=digest(record),hook=digest(file),reference=r)
            require(expected[f'{n}/{name}']==info['sha256'],'Unexpected VII intermediate fields')
            (phase/'manifest.json').write_text(json.dumps(info,indent=2,sort_keys=True)+'\n')
            phase.rename(output)
            print(n,info['sha256'],r['donor_piston_uL'],flush=True)

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('path',type=Path)
    parser.add_argument('--repo',type=Path,default=Path(__file__).resolve().parent/'../../..')
    main(parser.parse_args())
