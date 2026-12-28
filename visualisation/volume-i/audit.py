"""Check selected scientific annotations independently of the renderer."""
import csv
import json
import hashlib
import sys
from pathlib import Path
import numpy as np
from geometry import field

if not __debug__:
    raise RuntimeError("Run with assertions enabled")

here = Path(__file__).resolve().parent
data = Path(sys.argv[1])
root = here.parents[1]
def manifest(src, base, select):
    count = 0
    for row in src.read_text().splitlines():
        h, name = row.split(maxsplit=1)
        if select(name):
            assert hashlib.sha256((base/name).read_bytes()).hexdigest() == h, name
            count += 1
    print(src.name, count, 'matched')
    return count

assert manifest(here/'fields/reference.sha256',data/'fields',lambda x:True)==48
assert manifest(root/'research/lipids-vii/reference.sha256',data,
                lambda x:x in ('columns/base/frames.jsonl','columns/restricted/frames.jsonl'))==2
assert manifest(root/'research/lipids/reference.sha256',data/'butter',lambda x:True)==11

def verify(got, expected, tol):
    np.testing.assert_allclose(got,expected,rtol=0,atol=tol)

for run, comps in zip(('base','restricted'),[(363.346, .863, 34.609),(278.363,3.312,21.212)]):
    d=json.loads((data/'columns'/run/'frames.jsonl').read_text().splitlines()[32])
    assert d['load']==7500 and d['t']==160 and len(d['p'])==32
    assert 0<min(d['p'])<=max(d['p'])<3600
    verify([sum(d['e'])*125,d['pw']/1000,d['bath']*1e9],comps,.00051)

with (data/'butter/profiles.csv').open() as fp:
    s=[r for r in csv.DictReader(fp) if r['id']=='reference']
assert len(s)==1952
verify([100*float(r['sfc']) for r in (s[-32],s[-1])],[2.62,32.69],.005)
verify([float(r['sfc']) for r in s],np.interp([float(r['T_C']) for r in s],
       [10,20,30,35],[.424,.1389,.0271,.0023]),1e-15)

fdir = data/'fields'
t, desc = field(fdir/'step_1800')
verify(desc['centre_C'],58.03,.005)
from scipy.ndimage import map_coordinates
surfaces = np.load(fdir/'thermal.npz')
error = np.zeros(2)
for i in range(11):
    v = surfaces[f'v{i}']
    f = surfaces[f'f{i}']
    for j,xyz in enumerate((v, v[f].mean(axis=1))):
        ix = (xyz*10/desc['pitch_mm'] + [17.5,11.5,11.5])[:,::-1]
        err = abs(map_coordinates(t[...,0],ix.T,order=1)-58-i).max()
        error[j]=max(error[j],err)
print('Maximum vertex and centroid errors in degrees C', error)
assert error[0]<.000009 and error[1]<.006
a,step = field(fdir/'step_hit')
b,ramp = field(fdir/'ramp_hit')
assert ramp['t_s']-step['t_s']==2382
for rec,total in [(step,[3.778,.359]),(ramp,[3.606,.328])]:
    verify([rec['W_cups_g'],rec['L_cups_g']],total,.0005)
    verify(rec['centre_C'],70,.001)
delta = (b-a)[:,12,:,0]
verify([delta.min(),delta.max(),delta.mean()],[-.37173,.07907,-.16067],.000006)
e = np.fromfile(fdir/'step_hit.flux','<f8').reshape(-1,4)
n = 3*24*36
e = e[(e[:,0]<n)&(e[:,1]<n)&(e[:,1]>=0)&(abs(e[:,3])>=.0001)]
assert len(e)==1398 and a[:3,:,:,9].sum()==324
assert 2*.066*a[:3,:,:,7].max()**(1/3)<min(step['pitch_mm'])/10
verify(a[:3,:,:,7].sum()/1000,4.373,.0005)
for name,values in [('step',[.756,6.447,3.354]),('half',[.512,3.648,1.975])]:
    array,d = field(fdir/(name+'_9000'))
    v = array[-1,:,:,10]
    verify([v.min(),v.max(),v.sum()/1000],values,.0005)
    assert d['kp']==(2e-8 if name=='step' else 1e-8)
    if name=='step':
        reference=v.sum()
    else:
        verify(100*(1-v.sum()/reference),41.1,.05)
print('Column, phase, section, network and evaporation labels verified.')
