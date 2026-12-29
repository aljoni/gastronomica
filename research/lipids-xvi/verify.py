"""Independent binary and CSV cross-check. Run via run.sh. No plotting requirements."""
import hashlib
import csv
import math
from pathlib import Path
import struct
import sys

root = Path(sys.argv[1])
def check(ok, why):
    if not ok:
        raise ValueError(why)

def close(a, b, tol, why):
    check(abs(a-b) < tol, (why, a, b))

for record in sorted((root/'Examples').glob('*.gap')):
    folder = root/record.stem
    raw = record.read_bytes()
    check(hashlib.sha256(raw[32:]).digest() == raw[:32], 'digest')
    size, = struct.unpack_from('>H', raw, 32)
    plan = raw[34:34+size].decode('ascii').splitlines()
    tag,n,d,b,mu,beta,z0,sub = plan[0].split()
    check(tag=='SLIT1', 'protocol')
    n=int(n)
    d,b,mu,beta,z0 = map(float,(d,b,mu,beta,z0))
    dx=.02/n
    count, = struct.unpack_from('>i',raw,34+size)
    stream = struct.iter_unpack('>'+str(15+4*n)+'d',raw[38+size:])
    check(len(raw)==38+size+(count+1)*(120+32*n),'extent')
    with (folder/'balance.csv').open() as f, (folder/'slices.csv').open() as g:
        sums=csv.DictReader(f)
        cells=csv.DictReader(g)
        for k,a in enumerate(stream):
            row={i:float(v) for i,v in next(sums).items()}
            t,z,T,mi,mo,adv,Q,port,gravity,belt,normal,loss,s0,s1,s2=a[:15]
            close(t,k*.05,1e-8,'clock')
            check(z>=0 and loss>=0 and row['rail_N']>=0 and z*row['rail_N']==0,'contact')
            load=next((r.split() for r in plan[1:] if int(r.split()[0])>k),plan[-1].split())
            pl,pr,angle,U,applied,bath=map(float,load[1:7])
            acc=math.sin(math.radians(angle))*9.81
            m0=900*.02**2*(d+.5*b+z0)
            inventories=[0.]*4
            temp=[]
            fields=[]
            for i in range(n):
                c=next(cells)
                check(c.pop('origin_status')=='DONOR_GRID_SENSITIVE','uncertainty')
                y={j:float(v) for j,v in c.items()}
                fields.append(y)
                m=a[15+4*i:19+4*i]
                check(min(m)>=0 and y['index']==i and y['tick']==k,'slice')
                for l in range(4):
                    inventories[l]+=m[l]
                mass=sum(m[:3])
                close(mass,900*.02*dx*(d+z+b*(i+.5)/n),1e-17,'filling')
                temp.append(m[3]/(2000*mass))
                close(y['temp_C'],temp[-1],1e-9,'temperature')
                close(y['qL_m2s']-y['qR_m2s'],row['v_ms']*dx,1e-17,'normal displacement')
            p=pl
            force=0.
            for i in range(n+1):
                h=d+z+b*i/n
                theta=.5*(temp[max(i-1,0)]+temp[min(i,n-1)])
                q=fields[i]['qL_m2s'] if i<n else fields[-1]['qR_m2s']
                if i: close(q,fields[i-1]['qR_m2s'],1e-18,'shared flux')
                p+=(900*acc-12*mu*math.exp(-beta*(theta-20))*(q-.5*U*h)/h**3)*dx*(.5 if i in [0,n] else 1.)
                close(p,fields[i]['pressure_Pa'] if i<n else pr,1e-7,'pressure')
                if i<n: force+=p*dx*.02
            close(force+row['rail_N']+row['actuator_N'],applied+.0072*9.81*math.cos(math.radians(angle))+350*z,1e-10,'force')
            for value,want in zip(inventories,[m0+s0,s1,s2]):
                close(value,want,2e-14,'label')
            close(sum(inventories[:3]),m0+mi-mo,2e-14,'mass')
            close(12*(T-20)+inventories[3]-m0*40000,adv+Q+loss,1e-8,'thermal')
            close(175*(z*z-z0*z0)+loss,normal+gravity+belt+port,1e-12,'work')
        check(next(cells,None) is None and next(sums,None) is None,'record length')
    print(record.stem, 'verified',count+1,'states')
with (root/'Sweep.csv').open() as f:
    r=list(csv.DictReader(f))
check(len(r)==17,'refinement count')
for kind in ['dx','dt']:
    a=[float(y['h12minusStop_um']) for y in r if y['trial']==kind]
    check(abs(a[-1]-a[-2])<abs(a[1]-a[0]),'lift trend')
check(float(r[2]['max_um'])==0 and float(r[1]['max_um'])>0,'load contrast')
print('PASS recovered primary arrays, ledger checks and independently reconstructed port fields')
