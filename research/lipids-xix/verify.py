"""External checks from exported observations. No model implementation is imported."""
import csv,sys,hashlib
from pathlib import Path
out=Path(sys.argv[1])
def require(pass_,reason):
    if not pass_:raise ValueError(reason)
def close(a,b,tol):
    require(abs(a-b)<tol,(a,b,tol))
def table(name):
    with (out/'Tables'/(name+'.csv')).open() as f:
        return [{k:float(v) for k,v in r.items()} for r in csv.DictReader(f)]
def common():
    for p in sorted(Path('lab').glob('*.hob')):
        t=table(p.stem)
        header,*stages=p.read_text().splitlines()
        steps=[s.split() for s in stages]
        require(len(t)==int(steps[-1][0])+1,p)
        active=header.split()[1]=='OIL'
        joules=0.
        for i,r in enumerate(t):
            close(r['s'],i,1e-12)
            if i:joules+=float(next(s for s in steps if i<=int(s[0]))[1])
            close(joules,r['source_J'],1e-6)
            close(r['source_J']-r['air_J']-r['to_load_J'],r['metal_J'],1e-6)
            close(r['balance_J'],0,1e-6)
            close(r['gravity_error_J'],0,1e-12)
            require(r['film_mL']>=0,p)
            if active:close(r['film_mL'],float(header.split()[7]),1e-8)
            if p.stem in ('Closed','Retain'):close(r['film_mL'],0,1e-15)
            if p.stem=='Level':close(r['oil_x_mm'],0,1e-10)
common()
a,b=table('Column')[-1],table('Matched')[-1]
close(a['axis_C'],b['axis_C'],1e-8)
close(a['source_J'],b['source_J'],1e-8)
require(b['index']-a['index']>.001,'matched controls')
d=table('Direct')
require(d[180]['film_mL']*3<d[-1]['film_mL'] and d[180]['axis_C']>d[-1]['axis_C'],'stored heat')
with Path('Direct.csv').open() as f:
    for row in csv.DictReader(f):
        if row['trial']!='Direct':continue
        r=d[int(row['s'])]
        close(7.2-float(row['body_g']),.9*r['film_mL'],1e-9)
        close(r['to_load_J'],float(row['toFilm_J'])+float(row['toBody_J']),1e-8)
        close(r['film_mL'],float(row['film_mL']),1e-9)
        close(r['height_mm'],float(row['maxZ_mm']),1e-9)
if Path('results.sha256').exists():
    for line in Path('results.sha256').read_text().splitlines():
        expected,name=line.split()
        require(hashlib.sha256((out/name).read_bytes()).hexdigest()==expected,name)
print('PASS independent observation and inventory checks')
