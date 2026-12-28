"""Independent conservative replay of the 10 mm, 4 s, 3 h marbled only.

Integrate absolute nodal energies in J, masses in g and two forward dyes.
Test one voxel's west and east contributions directly against the adjoint.
Use signed transfers times midpoint potential drops for mechanical loss.
"""
from collections import defaultdict
import csv
import gzip
import json
from math import expm1, fsum, isfinite
from pathlib import Path
import sys

N, W, E = 768, 768, 769
OUT = 770
BODY = range(N)
ALL = range(E+1)
DT, CF, DENSITY = 4, 2.010, 900.
SEED = 5+12*3+96*2


def require(ok, diagnostic):
    if not ok:
        raise ArithmeticError(diagnostic)


def location(i):
    return i%12, (i//12)%8, i//96


class Replay:
    def __init__(self):
        region = []
        self.food = []
        self.cb = []
        self.hp = []
        self.ha = []
        self.stencil = []
        self.routes = []
        conductivity = []
        heights = []
        for i in BODY:
            x,y,z=location(i)
            rich=(x+3*y+5*z)%8==0
            region.append(int(rich))
            lipid,water,k=(.724,.199,.23) if rich else (.0784,.7023,.45)
            self.food.append(lipid)
            self.cb.append(water*4.18+(1-lipid-water)*2.03)
            conductivity.append(k)
            heights.append(.01*(1+z))
            self.hp.append(1e-4/(1/60+.005/k) if z==0 else 0.)
            sides=int(x in (0,11))+int(y in (0,7))+int(z==7)
            self.ha.append(sides*1e-4/(1/14+.005/k))
        # Build along axes rather than in Java's per-node order. Faces are
        # positive-direction values at the lower index in the observations.
        flow=DT*1000*DENSITY*2e-12*.01/.020
        for axis,stride in enumerate((1,12,96)):
            for i in BODY:
                if location(i)[axis]==(11,7,7)[axis]:
                    continue
                j=i+stride
                g=.02/(1/conductivity[i]+1/conductivity[j])
                self.stencil.append((i,j,DT*g))
                self.routes.append((i,j,flow,3*i+axis))
        for i in range(96):
            self.routes.append((i,W if i%12<6 else E,flow,None))
        self.routes.extend([(W,E,DT*2e-5,None),(W,OUT,DT*6e-5,None),(E,OUT,DT*6e-5,None)])
        self.region=region
        self.faces=[0.]*(3*N)
        self.ghead=[9.80665*DENSITY*h for h in heights]+[0.,0.,0.]
        self.kgauge=[1200/.24]*N+[1200/8]*2+[0.]
        self.capacity=[.24]*N+[8.]*2
        self.dye=[0.]*(N+2)
        self.point=[0.]*(N+2)
        self.mass=[0.]*(N+2)
        self.charge=self.food.copy()
        self.cb.extend([0.,0.])
        self.food.extend([0.,0.])
        self.energy=[(self.cb[i]+CF*self.food[i])*55 for i in ALL]
        self.T=[55.]*N+[90.,90.]
        self.plate=1200*90
        self.supplied=0.
        self.initial=fsum(self.energy)+self.plate
        self.heat_out=0.
        self.potential0=self.potential()
        self.access_loss=0.
        self.transport_loss=0.
        self.wells=[0.,0.]
        self.colour_out=[0.,0.]
        self.seed_out=[0.,0.]
        self.emit=[[0.,0.] for _ in range(4)]

    def potential(self):
        return fsum((self.food[i]*(1200+self.ghead[i])
                     +self.mass[i]*(self.ghead[i]+.5*self.kgauge[i]*self.mass[i]))
                    for i in ALL)/(DENSITY*1000)

    def step(self):
        # Absolute energy remains attached to a voxel through mobilisation.
        # Advect only the liquid's sensible part at the end of the heat step.
        plate=self.plate/1200
        qenv=DT*3*(90-plate)
        self.plate+=qenv
        self.supplied+=qenv
        for i in BODY:
            qa=self.ha[i]*(90-self.T[i])*DT
            qp=self.hp[i]*(plate-self.T[i])*DT
            self.energy[i]+=qa+qp
            self.plate-=qp
            self.supplied+=qa
        for i in (W,E):
            qp=.008*DT*self.mass[i]*(plate-self.T[i])
            self.energy[i]+=qp
            self.plate-=qp
        for i,j,g in self.stencil:
            q=g*(self.T[i]-self.T[j])
            self.energy[j]+=q
            self.energy[i]-=q
        pool=self.mass
        food=self.food
        pot=self.ghead
        capacity=self.capacity
        frequency=-expm1(-DT/5000)
        for i in BODY:
            add=frequency*food[i]*(.24-pool[i])/.24
            self.access_loss+=add*(1200-self.kgauge[i]*(pool[i]+.5*add))/(DENSITY*1000)
            pool[i]+=add
            food[i]-=add
            self.dye[i]+=self.region[i]*add
            if i==SEED:
                self.point[i]+=add
        head=[pool[i]*self.kgauge[i]+pot[i] for i in ALL]+[0.]
        frac=[pool[i]/capacity[i] for i in ALL]+[0.]
        colour=[self.dye[i]/pool[i] if pool[i] else 0. for i in ALL]
        seed=[self.point[i]/pool[i] if pool[i] else 0. for i in ALL]
        cp=[self.cb[i]+CF*(food[i]+pool[i]) for i in ALL]
        jg=[CF*self.energy[i]/cp[i] if cp[i] else 0. for i in ALL]
        available=pool.copy()
        transfers=[]
        for i,j,g,face in self.routes:
            donor,receiver=(i,j) if head[i]>=head[j] else (j,i)
            require(donor!=OUT,'entry at outlet')
            dm=g*frac[donor]*(1-frac[receiver])*(head[donor]-head[receiver])
            if face is not None:
                self.faces[face]=dm*(1000/DT if donor==i else -1000/DT)
            if dm==0:
                continue
            transfers.append((donor,receiver,dm))
            available[donor]-=dm
            dg,ds,dh=dm*colour[donor],dm*seed[donor],dm*jg[donor]
            pool[donor]-=dm
            self.energy[donor]-=dh
            self.dye[donor]-=dg
            self.point[donor]-=ds
            if receiver==OUT:
                side=donor-W
                self.wells[side]+=dm
                self.colour_out[side]+=dg
                self.seed_out[side]+=ds
                self.heat_out+=dh
                for k,sent in enumerate((dm-dg,dg)):
                    self.emit[2*side+k][0]+=sent/1000
                    self.emit[2*side+k][1]+=sent*jg[donor]
            else:
                pool[receiver]+=dm
                self.energy[receiver]+=dh
                self.dye[receiver]+=dg
                self.point[receiver]+=ds
        midpoint=[.5*(head[i]+pot[i]+pool[i]*self.kgauge[i]) for i in ALL]+[0.]
        drop=fsum((midpoint[i]-midpoint[j])*dm for i,j,dm in transfers)
        require(drop>=0 and min(available)>=0,'invalid transfer or work')
        self.transport_loss+=drop/(DENSITY*1000)
        for i in ALL:
            require(0<=self.point[i]<=self.dye[i]+1e-14 and 0<=self.dye[i]<=pool[i]+1e-14
                    and pool[i]<=capacity[i],'source or capacity violation')
            c=self.cb[i]+CF*(food[i]+pool[i])
            if c:
                self.T[i]=self.energy[i]/c
                require(55-1e-10<=self.T[i]<=90+1e-10,'thermal bounds')


def audit(directory):
    sim=Replay()
    peak=defaultdict(float)
    def test(key,x,y,threshold):
        error=abs(x-float(y))
        require(isfinite(error) and error<=threshold,(key,x,y,error))
        peak[key]=max(peak[key],error)
    require(sim.region[SEED]==1,'seed must be enriched')
    with gzip.open(directory/'network.csv.gz','rt') as grid, (directory/'network-totals.csv').open() as totals, (
            directory/'receipts.csv').open() as catch:
        cells=(r for r in csv.reader(grid) if r[0]=='marbled')
        history=(r for r in csv.DictReader(totals) if r['id']=='marbled')
        receipts=csv.DictReader(catch)
        for t in range(0,10801,60):
            if t:
                for _ in range(60//DT):
                    sim.step()
                for j,(mass,energy) in enumerate(sim.emit):
                    receipt=next(receipts)
                    require([int(receipt[n]) for n in ('time_s','well','source')]==[t,j//2,j%2],'batch index')
                    test('receipt_kg',mass,receipt['kg'],1e-13)
                    test('receipt_J',energy,receipt['J'],1e-8)
                sim.emit=[[0.,0.] for _ in range(4)]
            row=next(history)
            require(int(row['time_s'])==t,'account index')
            test('heat_J',fsum(sim.energy)+sim.plate+sim.heat_out-sim.initial,sim.supplied,1e-6)
            test('reported_heat_J',0,row['residual_J'],1e-6)
            test('pressure_gravity_J',sim.potential()+sim.transport_loss+sim.access_loss,sim.potential0,1e-10)
            test('mass_g',fsum(sim.food)+fsum(sim.mass)+fsum(sim.wells),fsum(sim.charge),1e-9)
            test('seed_closure_g',sim.food[SEED]+fsum(sim.point)+fsum(sim.seed_out),sim.charge[SEED],1e-12)
            test('plate_K',sim.plate/1200,row['plate_C'],1e-8)
            current=[1-sim.charge[i]+sim.food[i]+sim.mass[i] for i in BODY]
            test('mean_K',fsum(current[i]*sim.T[i] for i in BODY)/fsum(current),row['mean_C'],1e-8)
            test('retained_g',fsum(sim.food),row['retained_g'],1e-9)
            test('mobile_g',fsum(sim.mass[:N]),row['mobile_g'],1e-9)
            attributed=[0.,0.]
            deposits=[0.,0.]
            for i in BODY:
                rec=next(cells)
                require(len(rec)==15 and list(map(int,rec[1:6]))==[t,*location(i),sim.region[i]],'cell index')
                test('local_K',sim.T[i],rec[6],1e-8)
                test('retained_mg',sim.food[i]*1000,rec[7],1e-8)
                test('mobile_mg',sim.mass[i]*1000,rec[8],1e-8)
                test('local_Pa',sim.kgauge[i]*sim.mass[i],rec[9],1e-7)
                for j in range(3):
                    test('face_mg_s',sim.faces[3*i+j],rec[10+j],1e-9)
                for j in range(2):
                    value=float(rec[13+j])
                    require(isfinite(value) and value>=0,'invalid attribution')
                    attributed[j]+=value
                    deposits[j]+=sim.region[i]*value
                    if i==SEED:
                        test('seed_to_well_mg',sim.seed_out[j]*1000,value,1e-9)
            for j,well in enumerate(('west','east')):
                i=W+j
                side=well[0].upper()
                test('well_Pa',sim.kgauge[i]*sim.mass[i],row['pressure'+side+'_Pa'],1e-7)
                test('stored_g',sim.mass[i],row['stored'+side+'_g'],1e-9)
                test('collected_g',sim.wells[j],row[well+'_g'],1e-9)
                test('sum_adjoint_g',sim.wells[j],attributed[j]/1000,1e-9)
                test('enriched_adjoint_g',sim.colour_out[j],deposits[j]/1000,1e-9)
        require(all(next(rows,None) is None for rows in (cells,history,receipts)),'extra records')
    return dict(schema='independent-iv/1',role='DERIVED',case='marbled',steps=2700,sampled_accounts=181,
                cells=181*N,receipts=720,seed_xyz=location(SEED),seed_id_zero_based=SEED,
                seed_caught_mg_W_E=[m*1000 for m in sim.seed_out],
                seed_in_network_mg=fsum(sim.point)*1000,seed_retained_mg=sim.food[SEED]*1000,
                total_caught_g_W_E=sim.wells,enriched_caught_g_W_E=sim.colour_out,
                loss_access_J=sim.access_loss,loss_flow_J=sim.transport_loss,
                exit_sensible_J=sim.heat_out,external_thermal_J=sim.supplied,max_absolute_error=peak,
                scope='Nominal marbled only. Forward label for one voxel and all deposits. No physical validation.')


if __name__=='__main__':
    root=Path(sys.argv[1])
    result=audit(root)
    with (root/'independent.json').open('x') as file:
        print(json.dumps(result,indent=2,sort_keys=True,allow_nan=False),file=file)
    print('Marbled replay, 181 snapshots, 139008 voxel rows and 720 receipts. Worst errors:',dict(result['max_absolute_error']))
