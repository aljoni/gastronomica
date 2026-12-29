"""Offline octree restriction of a Column recording. Never a restart state."""
import argparse
import csv
import json
import math
from pathlib import Path
import platform
try:
    import resource
except ImportError:
    resource = None
import sys
import time

import numpy as np


L, POR, RHO, CP, STORAGE = .032, .6, 916.4, 2179., 120.
BATH, CONTACT, CONDUCTIVITY = 48., 120., .16
MATRIX = 8e5
# A, B, sensible (above 30 C), quadratic pressure energy, three first mass
# moments, weighted basal area, area x temperature surplus, min(A,B) mass.
RECORD = np.dtype([('node','>u4'),('moments','>f8',(10,))])
RULES = ('uniform','heat','joint')
GOAL = np.array([.015,.015,.03,.015])  # RMS occupancy, occupancy, K, basal occupancy


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def gravity(t):
    pitch = math.radians(32)
    r = (1 if t < 16 else -1)*9.80665*math.sin(pitch)
    return np.array([r*math.cos(pitch),r*math.sin(pitch),-9.80665*math.cos(pitch)])


class Mesh:
    """Morton order for cells. Breadth-first indices for tree nodes, root zero."""
    def __init__(self,n):
        require(type(n) is int and n>=2 and not (n&(n-1)), 'need dyadic grid')
        require((8*n**3-1)//7 <= 2**32,'index too large for this recording format')
        self.n, self.count = n,n**3
        self.levels = range(n.bit_length())
        self.interior = (self.count-1)//7
        self.depth = np.repeat(np.arange(len(self.levels)),[8**i for i in self.levels])
        self.sizes = self.count//8**self.depth
        self.starts = (np.arange(len(self.depth))-(8**self.depth-1)//7)*self.sizes
        self.h = L/n
        self.kg = RHO*POR*self.h**3
        self.cm = MATRIX*self.h**3
        self.wall = 1/(1/CONTACT+self.h/(2*CONDUCTIVITY))
        index = np.arange(n**3)
        x,y,z = [sum(((index>>(3*i+k))&1)<<i for i in range(n.bit_length()-1))
                 for k in range(3)]
        self.index = x+n*(y+n*z)
        self.xyz = np.stack([x,y,z],axis=1)*self.h+self.h/2
        self.bottom = (z==0).astype(float)

    def read(self,path):
        require(path.stat().st_size==24*self.count,'record length')
        a = np.fromfile(path,dtype='>f8').astype(float).reshape((self.count,3))[self.index]
        self.validate(a)
        return a

    def validate(self,values):
        require(values.shape==(self.count,3) and np.all(np.isfinite(values)), 'invalid data')
        a,b,t = values.T
        require((a>=0).all() and (b>=0).all() and (a+b<=1).all(), 'pore bounds')
        require((t>=30).all() and (t<=50).all(), 'temperature bounds')

    def moments(self,values):
        a,b,t = values.T
        s = a+b
        mass = self.kg*s
        area = self.bottom*s*self.h**2
        return np.column_stack([self.kg*a,self.kg*b,(self.cm+CP*mass)*(t-30),
                                .5*POR*self.h**3*STORAGE*s*s,self.xyz*mass[:,None],
                                area,area*(t-30),self.kg*np.minimum(a,b)])

    def observable(self,m,t):
        return dict(A_kg=m[0],B_kg=m[1],sensible_J=m[2],pressure_J=m[3],
                    mechanical_J=m[3]-gravity(t)@m[4:7],contact_m2=m[7],
                    basal_W=self.wall*((BATH-30)*m[7]-m[8]),overlap_kg=m[9])

    def flux(self,values,t):
        """Positive-axis interior face velocities in the Volume solver's convention."""
        cube = np.empty_like(values)
        cube[self.index] = values
        a,b,temp = cube.T.reshape((3,self.n,self.n,self.n))
        s = a+b
        mu = .041671*np.exp(math.log(.021416/.041671)*(temp-30)/20*323.15/(temp+273.15))
        out = []
        for k,g in enumerate(gravity(t)):
            u,v = np.moveaxis(s,2-k,0), np.moveaxis(mu,2-k,0)
            dp = STORAGE*(u[:-1]-u[1:])+g*RHO*self.h
            donor = np.where(dp>0,u[:-1]*(1-u[1:]),u[1:]*(1-u[:-1]))
            out.append((4e-9*donor*dp/(self.h*(v[:-1]+v[1:]))).ravel())
        return np.concatenate(out)


class Tree:
    def __init__(self,mesh,values,goals=GOAL):
        mesh.validate(values)
        self.mesh = mesh
        a,b,t = values.T
        s = a+b
        cap = 1+mesh.kg*CP/mesh.cm*s
        self.scale = np.array([mesh.count,mesh.count,cap.sum(),mesh.n**2])
        require(goals.shape==(4,) and np.all(np.isfinite(goals)) and np.all(goals>0),'RMS targets')
        self.budget = self.scale*goals**2
        self.cost = np.zeros((len(mesh.depth),4))
        self.m = np.zeros((len(mesh.depth),10))
        self.m[mesh.interior:] = mesh.moments(values)
        # Stable parallel variance reduction. Wall residual compares bottom
        # occupancies to the basal occupancy reconstructed in a leaf.
        # For a monotone score use bottom-plane variance about the PLANE mean.
        # The archive retains this plane mean in its separate contact moment.
        count = np.ones_like(a)
        weight = np.column_stack((count,count,cap,mesh.bottom))
        avg = np.column_stack((a,b,t-32,s))
        for k in reversed(range(len(mesh.levels)-1)):
            j = (8**k-1)//7
            dst = slice(j, j+8**k)
            src = slice(8*j+1,8*(j+8**k)+1)
            self.m[dst] = self.m[src].reshape(-1,8,10).sum(axis=1)
            w,u = weight.reshape(-1,8,4), avg.reshape(-1,8,4)
            weight = w.sum(axis=1)
            avg = np.divide((u*w).sum(axis=1),weight,out=np.zeros_like(weight),where=weight>0)
            self.cost[dst] = (self.cost[src].reshape(-1,8,4)+w*(u-avg[:,None,:])**2).sum(axis=1)

    def leaves(self,mode,budget=0):
        """Rank unresolved nodes, parents before children. Dynamic stops on RMS."""
        N = self.mesh.interior
        if mode=='uniform':
            order = np.arange(N)
        else:
            require(mode in ('heat','joint','target'),'unknown criterion')
            score = self.cost[:N]/self.budget
            order = np.argsort(-(score[:,2] if mode=='heat' else score.sum(axis=1)),kind='stable')
        if mode=='target':
            reductions = self.cost[:N]-self.cost[1:].reshape(N,8,4).sum(axis=1)
            left = self.cost[0]-np.cumsum(reductions[order],axis=0)
            hits = np.nonzero(np.all(left<=self.budget,axis=1))[0]
            need = 0 if (self.cost[0]<=self.budget).all() else (hits[0]+1 if hits.size else N)
        else:
            require(type(budget) is int and 1<=budget<=self.mesh.count and (budget-1)%7==0,
                    'a full octree needs 1 + 7k leaves')
            need = (budget-1)//7
        chosen = order[:need]
        active = np.zeros(len(self.cost),dtype=bool)
        active[0] = True
        active[(chosen[:,None]*8+np.arange(1,9)).ravel()] = True
        active[chosen] = False
        nodes = np.flatnonzero(active)
        require(len(nodes)==1+7*need,'parent missing in partition')
        nodes = nodes[np.argsort(self.mesh.starts[nodes])]
        if mode=='target':
            require((self.cost[nodes].sum(axis=0)<=self.budget*(1+1e-12)).all(),'missed RMS budget')
        return nodes

    def pack(self,nodes):
        result = np.empty(len(nodes),RECORD)
        result['node'] = nodes
        result['moments'] = self.m[nodes]
        return result.tobytes()


def decode(mesh,data):
    require(0<len(data)<=mesh.count*RECORD.itemsize and len(data)%RECORD.itemsize==0,'bad payload length')
    rows = np.frombuffer(data,RECORD)
    nodes = rows['node'].astype(np.int64)
    require((nodes<len(mesh.sizes)).all(),'unknown node')
    n = mesh.sizes[nodes]
    require(n.sum()==mesh.count and np.array_equal(mesh.starts[nodes],np.cumsum(n)-n),
            'gapped or overlapping tree')
    m = rows['moments'].astype(float)
    require(np.isfinite(m).all() and (m>=0).all(),'invalid moments')
    a,b = (m[:,:2]/(mesh.kg*n[:,None])).T
    t = 30+m[:,2]/(mesh.cm*n+CP*(m[:,0]+m[:,1]))
    s = a+b
    hidden = m[:,3]-.5*POR*mesh.h**3*STORAGE*n*s*s
    tol = 1e-13*POR*mesh.h**3*STORAGE*n
    require((hidden>=-tol).all(),'negative subgrid pressure variance')
    require((m[:,3] <= .5*POR*mesh.h**3*STORAGE*n*s+tol).all(),'impossible pressure energy')
    length = 2**(len(mesh.levels)-1-mesh.depth[nodes])
    floor = mesh.starts[nodes]
    lo = mesh.xyz[floor]
    hi = lo+(length-1)[:,None]*mesh.h
    mass = m[:,0]+m[:,1]
    eps = 1e-13*mesh.kg*n
    require((m[:,4:7]>=lo*mass[:,None]-eps[:,None]*L).all() and
            (m[:,4:7]<=hi*mass[:,None]+eps[:,None]*L).all(),'mass centroid outside leaf')
    require((m[:,9]<=np.minimum(m[:,0],m[:,1])+eps).all(),'impossible overlap')
    contact = m[:,7]/mesh.h**2
    limit = mesh.bottom[floor]*length**2
    require((contact<=limit+1e-13*n).all() and (contact<=n*s+1e-13*n).all() and
            (m[:,8]<=20*m[:,7]+1e-13*n*mesh.h**2).all(),'impossible basal moments')
    cells = np.repeat(np.column_stack((a,b,t)),n,axis=0)
    mesh.validate(cells)
    base = np.repeat(contact/length**2,n)
    return cells, base, m, hidden.sum()


def audit(mesh,values,tree,t,nodes,source,flux):
    payload = tree.pack(nodes)
    recon,base,m,hidden = decode(mesh,payload)
    exact = tree.m[0]
    delta = np.abs(m.sum(axis=0)-exact)
    require((delta<=2e-12*np.abs(exact)+1e-26).all(),'lost moment')
    naive = mesh.moments(recon).sum(axis=0)
    rejected = mesh.observable(naive,t)
    require(abs(exact[3]-naive[3]-hidden)<1e-14,'pressure variance')
    diff = recon-values
    mass_errors = mesh.kg*np.abs(diff[:,:2]).sum(axis=0)/exact[:2]/2
    cap = 1+mesh.kg*CP/mesh.cm*values[:,:2].sum(axis=1)
    square = np.r_[np.mean(diff[:,:2]**2,axis=0),
                   np.average(diff[:,2]**2,weights=cap),
                   np.average((base-values[:,:2].sum(axis=1))**2,weights=mesh.bottom)]
    want = tree.cost[nodes].sum(axis=0)/tree.scale
    require(np.allclose(square,want,rtol=1e-10,atol=1e-20),'reconstruction error mismatch')
    face_error = np.abs(mesh.flux(recon,t)-flux).sum()/np.abs(flux).sum()
    return dict(leaves=len(nodes),bytes=len(payload),TV_A=mass_errors[0],TV_B=mass_errors[1],
                RMS_C=math.sqrt(square[2]),RMS_base=math.sqrt(square[3]),
                RMS_A=math.sqrt(square[0]),RMS_B=math.sqrt(square[1]),
                restart_pressure_loss_J=hidden,restart_pressure_fraction=hidden/exact[3],
                restart_gravity_error_J=abs(gravity(t)@(naive[4:7]-exact[4:7])),
                restart_contact_m2=abs(rejected['contact_m2']-source['contact_m2']),
                restart_basal_W=abs(rejected['basal_W']-source['basal_W']),
                restart_overlap_kg=rejected['overlap_kg']-source['overlap_kg'],
                restart_face_rel_L1=face_error),delta


def experiment(path,n,goals=GOAL):
    start = time.perf_counter()
    mesh = Mesh(n)
    with Path(str(path)+'.csv').open() as f:
        evidence = list(csv.DictReader(f))
    require(len(evidence)==33,'need complete Column history')
    choices = {rule+str(k): (rule,k) for k in (512,4096) if k<=mesh.count for rule in RULES}
    choices['target'] = ('target',0)
    histories = {name:[] for name in choices}
    previous = {}
    worst = np.zeros(10)
    seconds = 0.
    for t,row in enumerate(evidence):
        values = mesh.read(path/f'{t}.f64')
        require(float(row['s'])==t, 'timestamp mismatch')
        tree = Tree(mesh,values,goals)
        source = mesh.observable(tree.m[0],t)
        for key in ('A_kg','B_kg','sensible_J','mechanical_J','contact_m2'):
            require(abs(source[key]-float(row[key]))<=1e-11*abs(source[key])+1e-17,'ledger '+key)
        face = mesh.flux(values,t)
        for name,(rule,k) in choices.items():
            a = time.perf_counter()
            nodes = tree.leaves(rule,k)
            data,err = audit(mesh,values,tree,t,nodes,source,face)
            seconds += time.perf_counter()-a
            worst = np.maximum(worst,err)
            if t:
                data['new_fraction'] = 1.-np.intersect1d(nodes,previous[name],assume_unique=True).size/len(nodes)
            previous[name] = nodes
            histories[name].append(data)
    result = dict(n=n,frames=len(evidence),raw_bytes=len(evidence)*24*mesh.count,
                  RMS_goals=goals.tolist(),max_moment_errors=worst.tolist(),policies={})
    for key,series in histories.items():
        result['policies'][key] = dict(total_bytes=sum(r['bytes'] for r in series),
                                       min_leaves=min(r['leaves'] for r in series),
                                       max_leaves=max(r['leaves'] for r in series),
                                       mean={k:float(np.mean([s[k] for s in series if k in s]))
                                             for k in series[-1] if k!='bytes'},
                                       peak={k:max(abs(float(s[k])) for s in series if k in s)
                                             for k in series[-1] if k not in ('leaves','bytes')})
    profile = dict(wall_s=time.perf_counter()-start,policy_audit_s=seconds,
                   rss_bytes=None if resource is None else resource.getrusage(resource.RUSAGE_SELF).ru_maxrss*(1 if sys.platform=='darwin' else 1024),
                   python=platform.python_version(),numpy=np.__version__)
    return result,profile


if __name__=='__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('path',type=Path,help='Volume records directory, sibling CSV of same stem')
    cli.add_argument('--n',type=int,default=32)
    cli.add_argument('--goals',nargs=4,type=float,default=GOAL,metavar=('A','B','K','BASE'))
    args = cli.parse_args()
    report,timing = experiment(args.path,args.n,np.array(args.goals))
    print(json.dumps(timing),file=sys.stderr)
    print(json.dumps(report,indent=2,allow_nan=False))
