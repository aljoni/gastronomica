"""Check the recordings as an independent consumer. Requires NumPy, full unrounded files."""
import csv, sys
from pathlib import Path
import numpy as np

if not __debug__: raise RuntimeError("Run without -O")
root=Path(sys.argv[1])
dest=Path(sys.argv[2]);dest.mkdir(parents=True,exist_ok=True)
def check(a,b,err):
    assert np.isfinite(a).all() and np.max(abs(a-b))<err,(np.max(abs(a-b)),err)
def count(prefix, runs):return [i for i in runs if i.name.startswith(prefix)]
def audit(p):
    data=np.genfromtxt(p,delimiter=',',names=True)
    assert all(np.isfinite(data[k]).all() for k in data.dtype.names)
    n=int(data['count'][0]);levels=int(data['levels'][0]);l=len(data)
    egg=p.name.startswith('egg')
    check(data['t'],np.arange(l)/10,1e-11)
    assert l==(2401 if egg else 3181)
    mass=data['massG']+data['externalDripG']+data['evapG']-data['condG']+data['poolFatG']+data['poolWaterG']+data['poolEvapG']
    energy=data['foodJ']+data['poolJ']-data['plateJ']-data['airJ']-data['conversionJ']+data['vaporJ']+data['externalDripJ']
    dm=abs(mass-(100 if egg else 150));de=abs(energy-energy[0])
    assert dm.max()<.001 and de.max()<.1
    check(data['proteinG'],data['proteinG'][0],1e-9)
    check(data['waterG']+data['dripG']+data['evapG']-data['condG'],data['waterG'][0],1e-6)
    check(data['fatG']+data['poolFatG'],10 if egg else 22.5,1e-7)
    check(data['linkNetJ'],0,1e-8)
    for k in ['denatured','coagulated','gel','brown','moisture']:
        assert data[k].min()>=0 and data[k].max()<=1
    assert (data['coagulated']<=data['denatured']+1e-12).all()
    assert data['maxCourant'].max()<.45
    assert data['minC'].min()>=0 and data['maxC'].max()<data['panC'][0]
    mode=p.stem.split('-')[1]
    if mode=='still':assert data['turns'][-1]==0
    else: assert data['turns'][-1]>0 and data['contactMm2'].min()<data['contactMm2'][0]*.95
    def file(s):return p.with_name(p.stem+s)
    if file('.f32').exists():
        arr=np.memmap(file('.f32'),dtype='<f4',mode='r').reshape(l,n,24)
        assert np.isfinite(arr).all()
        for i in [7,8,9,10,11,12,13,15,21,22]:assert 0<=arr[:,:,i].min()<=arr[:,:,i].max()<=1
        assert (arr[:,:,23]>0).all() and (arr[:,:,3]>0).all() and (arr[:,:,4]>=0).all()
        assert np.hypot(arr[:,:,0],arr[:,:,1]).max()<106
        assert (np.diff(arr[:,:,19],axis=0)>=0).all()
        check(arr[:,:,23].sum(1,dtype=float),data['massG'],1e-4)
        contact=(np.pi*arr[:,:,2].astype(float)**2*arr[:,:,22]).sum(1)
        # Area is sampled for the thermal step before accepted shrinkage, poses after.
        for a,d in zip(arr,data):
            groups,c=np.unique(a[:,16],return_counts=True)
            assert len(c)==d['groups'] and (c==a[groups.astype(int),17]).all()
            assert np.all(a[:,17]==a[a[:,16].astype(int),17])
        cols=np.memmap(file('-depth.f32'),dtype='<f4',mode='r').reshape(-1,n,levels,12)
        assert np.isfinite(cols).all() and len(cols)==len(data[::10])
        # Mass, H, layer permutation, moments and conversion independently rebuilt.
        check(np.sort(cols[:,:,:,0],axis=2),np.arange(levels),1e-7)
        for k,j,tol in [('massG',2,.0001),('waterG',3,.0001),('fatG',4,.0001),('proteinG',5,.0001),('foodJ',10,.005),('maillardMg',11,1e-6)]:
            check(cols[:,:,:,j].sum((1,2),dtype=float),data[k][::10],tol)
        for k,j,w in [('meanC',6,2),('denatured',7,5),('coagulated',8,5),('brown',9,2)]:
            wt=cols[:,:,:,w].astype(float)
            check((wt*cols[:,:,:,j]).sum((1,2))/wt.sum((1,2)),data[k][::10],1e-5)
        check(arr[::10,:,6],cols[:,:,-1,6],1e-5)
        check(arr[::10,:,20],cols[:,:,0,6],1e-5)
        check(arr[::10,:,3],cols[:,:,:,1].sum(2),1e-5)
        # Reconstruct pre-step contact at default dt.
        projected=(np.pi*arr[:,:,2].astype(float)**2)
        check((np.vstack((projected[:1],projected[:-1]))*arr[:,:,22]).sum(1),data['contactMm2'],.01)
        print(p.stem, 'max |dm| g, |dH| J',f'{dm.max():.3g}',f'{de.max():.3g}', 'contact before vs after shrink mm2',round(abs(contact-data['contactMm2']).max(),4))
    return data,dm.max(),de.max()

runs=sorted(p for a in (root,root/'check') for p in a.glob('*.csv') if not p.stem.endswith(('-tool','-groups')))
assert len(runs)==24, len(runs)
first={}; keys='t count levels dt toolStep breakStrain massG waterG fatG meanC sdC minC maxC topC contactC coagulated denatured gel groups largestG singleG turns broken pathMm displacementMm contactMeanMm2 exposedMeanMm2 brown maillardMg poolFatG poolWaterG evapG dripG plateJ exchangedJ maxCourant'.split()
with (dest/'Comparisons.csv').open('w') as f:
    w=csv.writer(f,lineterminator='\n');w.writerow(['trial']+keys+['maxResidualG','maxResidualJ'])
    for p in runs:
        data,m,h=audit(p)
        food=p.stem.split('-')[0]
        if p.parent==root:
            with p.with_suffix('.f32').open('rb') as inp:
                initial=inp.read(int(data[0]['count'])*24*4)
            assert initial==first.setdefault(food,initial)
        for row in [data[0],data[600],data[1200],data[1800],data[-1]]:
            w.writerow([p.stem]+[row[k] for k in keys]+[m,h])
print('24 trials balanced. Six matched histories passed independent profile reconstruction.')
