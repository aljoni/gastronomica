"""Recompute the closed Column in SI flux form, without Java or saved initial data."""
import argparse
import csv
import json
from pathlib import Path
import time

import numpy as np

RHO, CP, VOID, K, PERM = 916.4, 2179., .6, 120., 2e-9
BULK, LAMBDA = 800000., .16
# Absolute tolerances for a double-precision code-to-code check.
FIELDS = np.array([1e-11,1e-11,1e-9])
TOL = dict(s=0.,steps=0.,maxS=1e-11,contact_m2=1e-14,
           x_m=1e-12,y_m=1e-12,z_m=1e-12,hot_C=1e-9,meanOil_C=1e-9,
           A_kg=1e-14,B_kg=1e-14,belowHalf_kg=1e-14,A_right_kg=1e-14,
           sensible_J=1e-9,mechanical_J=1e-13,work_J=1e-13,bath_J=1e-9,
           dissipated_J=1e-13,error_J=1e-9)


def check(condition, reason):
    if not condition:
        raise ValueError(reason)


class Oracle:
    def __init__(self,n):
        self.n = n
        self.d = .032/n
        z,y,x = np.indices((n,n,n))
        self.centres = (np.stack((x,y,z))+.5)*self.d
        def box(i,j,k):
            lower = np.array([i[0],j[0],k[0]])[:,None,None,None]*.004
            upper = np.array([i[1],j[1],k[1]])[:,None,None,None]*.004
            return np.all((lower<=self.centres)&(self.centres<upper),axis=0)
        self.a = .72*box((1,4),(2,6),(2,6))
        self.b = .60*box((5,7),(1,5),(3,7))
        self.energy = 2*self.capacity()
        self.wall = 1/(1/120.+.5*self.d/LAMBDA)
        angle = np.deg2rad(32.)
        s,c = np.sin(angle),np.cos(angle)
        self.g = 9.80665*np.array([s*c,s*s,-c])
        self.steps = 0
        self.clock = self.bath = self.work = self.diss = 0.
        self.initial = self.energy.sum()*self.d**3 + self.potential()

    def capacity(self):
        return BULK + RHO*CP*VOID*(self.a+self.b)

    def temp(self):
        return self.energy/self.capacity()+30

    def head(self):
        return -RHO*np.sum(self.g[:,None,None,None]*self.centres,axis=0)

    def potential(self):
        s = self.a+self.b
        return VOID*self.d**3*np.sum(s*(.5*K*s+self.head()))

    def evolve(self,target):
        d = self.d
        while self.clock<target:
            t = self.temp()
            mu = .041671*(.021416/.041671)**((t-30)/20*323.15/(t+273.15))
            s = self.a+self.b
            psi = K*s+self.head()
            da,db,du,friction = np.zeros((4,*s.shape))
            fastest = 0.
            for axis in range(3):
                left,right = [tuple(sl if j==axis else slice(None) for j in range(3))
                              for sl in (slice(None,-1),slice(1,None))]
                # Oil moves from high to low potential. Face speed is superficial m/s.
                drop = psi[left]-psi[right]
                free = PERM*drop/(.5*(mu[left]+mu[right])*d)
                fastest = max(fastest,float(np.max(np.abs(free))))
                forward = free>0
                speed = free*(1-np.where(forward,s[right],s[left]))
                ja = speed*np.where(forward,self.a[left],self.a[right])
                jb = speed*np.where(forward,self.b[left],self.b[right])
                h = (ja+jb)*RHO*CP*(np.where(forward,t[left],t[right])-30)
                h += LAMBDA*(t[left]-t[right])/d
                for dest,flow in ((da,ja/VOID),(db,jb/VOID),(du,h)):
                    dest[left] -= flow/d
                    dest[right] += flow/d
                heat = .5*(ja+jb)*drop/d
                friction[left] += heat
                friction[right] += heat
            speed_limit = 6*fastest/(VOID*d)+(6*LAMBDA/d**2+self.wall/d)/BULK
            diffusivity = PERM*K/(VOID*mu.min())
            bound = .8/max(speed_limit,6*diffusivity/d**2)
            stop = min(float(target),self.clock+min(bound,1.))
            if stop-self.clock>min(bound,1.):
                stop = float(np.nextafter(stop,-np.inf))
            dt = stop-self.clock
            check(0<dt<=min(bound,1.), 'invalid clock')
            # Pressure storage is convex. The discrete second-order remainder
            # offsets dissipation within each explicit update.
            loss = dt*friction - .5*VOID*K*(dt*(da+db))**2
            check(np.all(loss>=0),'negative heating')
            wall_in = self.wall*s[0]*(48-t[0])*dt
            self.energy += dt*du+loss
            self.energy[0] += wall_in/d
            self.bath += float(wall_in.sum()*d**2)
            self.diss += float(loss.sum()*d**3)
            self.a += dt*da
            self.b += dt*db
            check((self.a>=0).all() and (self.b>=0).all() and (self.a+self.b<=1).all(),'pore bounds')
            check((self.energy>=0).all() and (self.energy<=20*self.capacity()).all(),'thermal bounds')
            self.steps += 1
            self.clock = stop
        if target==16:
            before = self.potential()
            self.g[:2] *= -1
            self.work = self.potential()-before

    def observe(self):
        scale = VOID*RHO*self.d**3
        s = self.a+self.b
        x,y,z = [float(np.average(a,weights=s)) for a in self.centres]
        t = self.temp()
        u = self.energy.sum()*self.d**3
        h = self.potential()
        balance = u+h-self.initial-self.work-self.bath
        return dict(s=self.clock,steps=self.steps,A_kg=scale*self.a.sum(),
                    B_kg=scale*self.b.sum(),sensible_J=u,mechanical_J=h,
                    work_J=self.work,bath_J=self.bath,dissipated_J=self.diss,error_J=balance,
                    contact_m2=s[0].sum()*self.d**2,x_m=x,y_m=y,z_m=z,
                    belowHalf_kg=scale*s[:self.n//2].sum(),
                    A_right_kg=scale*self.a[:,:,self.n//2:].sum(),
                    maxS=s.max(),hot_C=t.max(),meanOil_C=np.average(t,weights=s))


def replay(path,n):
    with Path(str(path)+'.csv').open() as f:
        rows = list(csv.DictReader(f))
    check(len(rows)==33 and set(rows[0])==set(TOL),'source ledger')
    state = Oracle(n)
    maxima = dict.fromkeys(TOL,0.)
    fields = np.zeros(3)
    selected = {}
    for second,row in enumerate(rows):
        state.evolve(second)
        sample = state.observe()
        for key,tol in TOL.items():
            err = abs(float(row[key])-sample[key])
            check(err<=tol,f'{second} s {key} disagreement {err}')
            maxima[key] = max(maxima[key],float(err))
        check(abs(sample['error_J'])<=1e-9,'independent energy imbalance')
        filename = path/f'{second}.f64'
        check(filename.stat().st_size==24*n**3,'record size')
        comparison = np.fromfile(filename,dtype='>f8').reshape(n,n,n,3)
        data = np.stack([state.a,state.b,state.temp()],axis=-1)
        err = np.abs(comparison-data).max(axis=(0,1,2))
        check((err<=FIELDS).all(),f'{second} s field differences {err}')
        fields = np.maximum(fields,err)
        if second in (1,16,17,32):
            selected[second] = err.tolist()
    return dict(n=n,samples=len(rows),cells_compared=n**3*len(rows),
                steps=state.steps,selected_max_abs_a_b_C=selected,
                max_abs_a_b_C=fields.tolist(),max_abs_ledger=maxima)


if __name__=='__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('path',type=Path)
    p.add_argument('--n',type=int,choices=(16,32),default=16)
    args = p.parse_args()
    import sys
    start = time.perf_counter()
    result = replay(args.path,args.n)
    print(json.dumps(result,indent=2,allow_nan=False))
    print('Elapsed seconds',time.perf_counter()-start,file=sys.stderr)
