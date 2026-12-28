"""Private sensitivity probes. Does not install a solver or export kitchens."""
from pathlib import Path
import subprocess as sp
import sys, csv, hashlib, os
root=Path(__file__).resolve().parents[1]
out=Path(sys.argv[1]).resolve()
out.mkdir()
classes=out/'common'
classes.mkdir()
src=root/'engine/core/src/main'
study=root/'studio/test/BedCheck.java'
sheet=src/'java/org/gastronomica/PanSheet.java'
def compile_to(path,files):
    sp.run(['javac','--release','21','-encoding','UTF-8','-cp',str(classes),
            '-d',str(path),*map(str,files)],check=True)
compile_to(classes,sorted((src/'java').rglob('*.java'))+[study])
original=sheet.read_text()
def one(s,a,b):
    assert s.count(a)==1, a
    return s.replace(a,b)
failures=[]
with (out/'matched.csv').open('x',newline='') as f,(out/'definitions.csv').open('x',newline='') as meta:
    w=csv.writer(f,lineterminator='\n')
    z=csv.writer(meta,lineterminator='\n')
    z.writerow(['slug','parcels','layers','motion_Hz','heat_Hz','source_sha256','run_sha256','status'])
    for order,layers,motion,heat in [(3,4,100,10),(2,4,100,10),(4,4,100,10),
                    (3,8,100,10),(3,12,100,10),(3,4,200,10),(3,4,400,10),
                    (3,4,100,20),(3,4,100,50),(3,4,200,20),(3,4,400,40)]:
        n=1+3*order*(order+1)
        assert motion%heat==0 and n<=64
        p=out/f'p{n}-z{layers}-m{motion}-h{heat}'
        p.mkdir()
        s=one(original,'PARCELS = 37, LAYERS = 4, HEAT_HZ = 10, TOOL_HZ = 100',
             f'PARCELS = {n}, LAYERS = {layers}, HEAT_HZ = {heat}, TOOL_HZ = {motion}')
        s=one(s,'j=-3; j<=3;',f'j=-{order}; j<={order};')
        s=one(s,'i=-3; i<=3;',f'i=-{order}; i<={order};')
        s=one(s,'i*i+i*j+j*j>9',f'i*i+i*j+j*j>{order*order}')
        if motion!=100:
            last=motion*9//10
            s=one(s,'step/90.',f'step/{last}.')
            s=one(s,'step<=90 ? 0 : .014*(step-90)',f'step<={last} ? 0 : .014*(step-{last})/{motion//100}')
        path=p/'PanSheet.java'
        path.write_text(s)
        compile_to(p,[path,study])
        run=sp.run(['java','-Xmx512m','-cp',os.pathsep.join(map(str,[p,classes,src/'resources'])),
                    'org.gastronomica.studio.BedCheck'],capture_output=True)
        (p/'series.csv').write_bytes(run.stdout)
        if run.returncode:
            failures.append(p.name)
            (p/'failure.txt').write_bytes(run.stderr)
        z.writerow([p.name,n,layers,motion,heat,hashlib.sha256(s.encode()).hexdigest(),
                    hashlib.sha256(run.stdout).hexdigest(),run.returncode])
        data=list(csv.reader(run.stdout.decode().splitlines()))
        if p.name=='p37-z4-m100-h10':w.writerow(['slug']+data[0])
        w.writerows([[p.name]+row for row in data[1:] if row[1] in ('180','210')])
        f.flush();meta.flush()
        print(p.name,run.returncode,flush=True)
print('failed probes',failures)
