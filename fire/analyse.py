"""Check the independent ledgers and field exports. Use plain Python with NumPy."""
from pathlib import Path
import sys
import csv
import numpy as np

root = Path(__file__).resolve().parent
src = Path(sys.argv[1]) if len(sys.argv) > 1 else root/'film/states'
dest = Path(sys.argv[2]) if len(sys.argv) > 2 else root/'analysis'
dest.mkdir(parents=True, exist_ok=True)
cases = 'control split mild deep insulated fixed coarse fine halfstep xfine zfine'.split()
fields = (src/'fields.txt').read_text().strip().split(',')
maxima = {'g': 0, 'J': 0, 'linkJ': 0, 'f32_mass_g': 0, 'f32_mid_C': 0}
events = []
table = []

def check(k, x, ceiling):
    m = np.max(np.abs(x))
    assert m < ceiling, (k, m)
    maxima[k] = max(float(m), maxima[k])

def write(name, rows):
    with (dest/name).open('w', newline='') as f:
        w = csv.DictWriter(f, list(rows[0]), lineterminator='\n')
        w.writeheader()
        w.writerows(rows)

for case in cases:
    d = np.genfromtxt(src/(case+'.csv'), delimiter=',', names=True)
    assert np.all(np.isfinite(d.view(np.float64)))
    assert np.array_equal(d['t'], np.arange(781))
    assert np.array_equal(d['on'], d['t'] < 480)
    assert np.array_equal(d['turned'], d['t'] >= 240)
    assert np.all(d['panC']==220)
    nx,nz = int(d['xCells'][0]),int(d['zCells'][0])
    check('linkJ',d['L_linkJ']+d['R_linkJ'],1.e-6)
    common = dict(case=case,nx=nx,nz=nz,maxDt_s=d['dtMax'][0],startR_C=d['R_midC'][0])
    row = dict(common, peakL_ice_g=np.max(d['L_iceG']), turnR_C=d['R_midC'][240], turnR_ice_g=d['R_iceG'][240],
               turnL_A=d['L_brownA'][240],turnR_A=d['R_brownA'][240],
               turnL_mg=d['L_maillardMg'][240],turnR_mg=d['R_maillardMg'][240],
               endL_C=d['L_midC'][-1],endR_C=d['R_midC'][-1],
               endR_ice_g=d['R_iceG'][-1],endR_link_J=d['R_linkJ'][-1],
               end_mass_g=d['R_massG'][-1]+d['L_massG'][-1])
    mask = d['L_iceG']+d['R_iceG'] >= 1
    for face in 'AB':
        gap = d['L_brown'+face]-d['R_brown'+face]
        if mask.any():
            idx = np.argmax(np.where(mask,np.abs(gap),-1))
            row['signedAtMaxAbs'+face] = gap[idx]
            row['second'+face] = idx
        else:
            row['signedAtMaxAbs'+face] = row['second'+face] = ''
    table.append(row)
    if case in ('control','split'):
        raw = np.memmap(src/(case+'.f32'), mode='r', dtype='<f4', shape=(781,nx,nz,len(fields)))
        assert raw.nbytes == (src/(case+'.f32')).stat().st_size
        assert np.isfinite(raw).all()
        print(case, 'min final degC', raw[-1,:,:,0].min(), 'peak final ice share',raw[-1,:,:,12].max())
        if case=='split':
            cold = np.where(d['L_iceG']>0)[0]
            i = np.argmax(d['L_iceG'])
            print('Ice in left, first / last second / peak g / peak second', cold[0],cold[-1],d['L_iceG'][i],i)
            assert not np.any(np.abs(raw[:,0,:,19])>0)
    for h in 'LR':
        part = {k[2:]:d[k] for k in d.dtype.names if k.startswith(h+'_')}
        q = part.__getitem__
        check('g', q('massG')[0]+q('condG')-q('evapG')-q('dripG')-q('lipidG')-q('massG'), 1e-7)
        check('J', q('H0J')+q('heatJ')+q('linkJ')+q('conversionJ')-q('vaporJ')-q('dripJ')-q('lipidJ')-q('HJ'),1e-4)
        assert np.allclose(q('latentJ'),(q('iceG')[0]-q('iceG'))*333.6,atol=1e-8,rtol=0)
        assert np.all((q('iceG')>=0)&(q('iceG')<=q('waterG'))&(q('waterG')<=q('massG')))
        if case in ('control','split'):
            start = 0 if h=='L' else nx//2
            b = raw[:,start:start+nx//2]
            for name in ('iceG','waterG','massG'):
                check('f32_mass_g', b[:,:,:,fields.index(name)].sum(axis=(1,2),dtype=float)-q(name),2e-5)
            z = b[:,:,:,8].astype(float)
            lo = (z<.5).sum(axis=2)-1
            at = lambda a,i: np.take_along_axis(a,i[:,:,None],2)[:,:,0].astype(float)
            u = (.5-at(z,lo))/(at(z,lo+1)-at(z,lo))
            temp = b[:,:,:,0]
            check('f32_mid_C', (at(temp,lo)*(1-u)+at(temp,lo+1)*u).mean(axis=1)-q('midC'),1e-4)
            for t in (0,120,239,240,241,360,479,480,481,600,780):
                events.append(dict(case=case,t=t,half=h,**{k:v[t] for k,v in part.items()}))
write('Sensitivity.csv',table)
write('Observations.csv',events)
print(len(cases),'trials checked,',len(cases)*781*2,'half-ledgers,',2*781*32*40,'field cells')
print('Max absolute residuals and float32 read-back differences',maxima)
