"""Independent continuous-radius free-motion reference and exported ring checks."""
import csv
import math
import sys
from pathlib import Path

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parent/'lipids-xvii'/'source'))
from source import Cell, analytic

def require(pass_test, note):
    if not pass_test:
        raise ValueError(note)

def rk4(dt):
    # Full open wall, constant mu. The exact radial solution in XVII is
    # multiplied by P-v/C. No radial mesh, depth or force iteration.
    c = Cell()
    def rhs(h, p):
        a = analytic(Cell(gap=h))
        speed = c.conductance * (p-(c.load+300*(h-c.gap))/a.effective_area)
        rate = -(a.discharge*p+a.effective_area*speed)/c.compliance
        return speed, rate
    h, p = c.gap, c.pressure
    def stage(k, d):
        return rhs(h+k[0]*d,p+k[1]*d)
    for j in range(round(9/dt)):
        k = rhs(h,p)
        u = stage(k,dt/2)
        v = stage(u,dt/2)
        w = stage(v,dt)
        def step(i):
            return (k[i]+2*u[i]+2*v[i]+w[i])*dt/6
        if h+step(0) < c.gap:
            return (*at3,dt*(j+(c.gap-h)/step(0)))
        h,p = h+step(0),p+step(1)
        if j+1 == round(3/dt):
            at3=h,p
    raise ValueError('No return')

def motion(path):
    exact=analytic(Cell())
    target=rk4(.002)
    for a,b in zip(target,rk4(.004)):
        require(abs(a/b-1)<1e-6, 'time reference')
    print('RK4   h(3), P(3), t_stop', *target)
    last=None
    seen=set()
    for row in csv.reader(path.open()):
        name=row[0]
        if name.startswith('fixed'):
            f,q,v,z=map(float,row[2:])
            errors=[abs(x/y-1) for x,y in zip([f,q,v],[100*exact.effective_area,100*exact.discharge,z])]
            require(last is None or min(a/b for a,b in zip(last,errors))>3.5,'radial convergence')
            last=errors
            if name=='fixed512':
                require(max(errors)<.0001,'radial accuracy')
                print(name,errors)
        elif name.startswith('moving'):
            errors=[abs(a-b) for a,b in zip(map(float,row[2:]),target)]
            print(name, errors)
            if name=='moving256':
                require(all(e<b for e,b in zip(errors,[2e-9,.003,.0004])),'coupled mechanics')
        seen.add(name)
    require({'Base','moving256','fixed512','R512','Z128','T160','equalCORE','Corner15'}<=seen,'sweep coverage')

def rows(path):
    with path.open() as fp:
        for row in csv.DictReader(fp):
            yield {k:float(v) if k!='axis' and v else v for k,v in row.items()}

def journal(out,name):
    b=list(rows(out/name/'balance.csv'))
    cells=rows(out/name/'slices.csv')
    require(len(b)==481,'time count')
    area=math.pi*.01**2
    for i,s in enumerate(b):
        require(s['tick']==i and abs(s['time_s']-.05*i)<1e-8,'clock')
        require(abs(s['heat_error_J'])<1e-8 and abs(s['work_error_J'])<5e-17,'balance')
        require(abs(sum(s[k+'_kg']-b[0][k+'_kg'] for k in ('gap','source','out')))<3e-17*900,'volume')
        z=[next(cells) for _ in range(24)]
        require(abs(sum(x['temp_C'] for x in z)/24-s['mean_C'])<1e-10,'layer heat')
        force=back=flow=0.
        for j in range(48):
            row=next(cells)
            a=area*(2*j+1)/48**2
            force+=a*row['pressure_Pa']
            back+=max(0,-row['feed_m3s'])
            flow+=row['feed_m3s']-a*s['speed_ms']
            require(row['tick']==i and row['i']==j and row['pressure_Pa']>=0,'pressure')
            require(abs(flow-row['edge_m3s'])<1e-17,'cumulative ring closure')
        require(abs(back-s['return_m3s'])<1e-18 and abs(flow-s['outlet_m3s'])<1e-17,'interface')
        require(abs(force-s['force_N'])<1e-10 and abs(force+s['rail_N']+s['actuator_N']-.005-300*(s['gap_m']-80e-6))<1e-9,'force')
    require(next(cells,None) is None,'excess records')
    print(name, b[-1]['lift_s'], b[-1]['stop_s'], b[-1]['peak_m'])
    return b

if __name__=='__main__':
    root=Path(sys.argv[1])
    motion(root/'raw.csv')
    records={p.stem:journal(root,p.stem) for p in sorted((here/'lab').glob('*.rig'))}
    hot=records['Through']
    require(hot[-1]['lift_s']>0 and hot[-1]['stop_s']>6 and max(x['return_m3s'] for x in hot)>0,'open and return')
    require(records['Small'][-1]['lift_s']==-1 and records['Small'][-1]['out_kg']>0,'collection without opening')
    require(records['Sealed'][-1]['out_kg']==0 and records['Clamp'][-1]['lift_s']==-1,'fixed controls')
    require(records['Clamp'][60]['lid_C']-hot[60]['lid_C']>1,'feedback')
    print('PASS independent radial solution, load balance, heat, inventory and all journal fields tested above')
