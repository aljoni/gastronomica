#!/usr/bin/env python3
"""Replay the real 60 Hz observations through Metal twice. No artwork or synthetic pictures."""
import csv
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile

import numpy as np

root=Path(__file__).resolve().parent
states=Path(os.environ['STATES']).resolve()
cache=Path(os.environ.get('CACHE',root/'cache')).resolve()
width=int(os.environ.get('PROBE_WIDTH','960'))
height=width*9//16
assert width>=640 and width%16==0
columns='frame shot start end src tick send yaw pitch d x y z bias aperture a b mix card alpha shade drift expose full top'
samples=[
    ('still',85,0),('still',85,1),('still',88,0),('still',88,5),
    ('toss',90,0),('stir',93.4,0),('toss',96.4,0),('toss',96.4,3),
    ('toss',96.8,3),('toss',190.25,0),('toss',190.25,3),
    ('toss',270,0),('toss',270,2),('toss',270,4),('toss',270,6),('still|toss',270,2)
]

def check_source():
    with (states/'toss.csv').open() as f:
        rows=list(csv.DictReader(f))
    fields=np.memmap(states/'toss.f32',dtype='<f4',mode='r')
    n=int(float(rows[0]['count']))
    nr,ns=[int(float(rows[0][k])) for k in ['nr','ns']]
    fields=fields.reshape(len(rows),20*n+nr*ns*2)
    for source,seconds,mode in samples:
        if source!='toss':
            continue
        i=round(seconds*60)
        row=rows[i]
        assert abs(float(row['t'])-seconds)<1e-6
        parcels=fields[i,:20*n].reshape(n,20)
        assert np.isfinite(fields[i]).all()
        assert abs(parcels[:,15].sum(dtype='float64')-float(row['massG']))<1e-4
        assert abs(np.mean(parcels[:,7]==1)-float(row['contact']))<1e-6
        assert abs(np.mean(parcels[:,19]==2)-float(row['air']))<1e-6
        assert np.isin(parcels[:,6],[0,1,2,3]).all()
        assert np.isin(parcels[:,19],[0,1,2]).all()
        assert (fields[i,20*n+1::2]>=0).all()

def read_frame(stream):
    data=stream.read(width*height*4)
    assert len(data)==width*height*4
    pix=np.frombuffer(data,dtype='<u2')
    assert not np.any(pix&63)
    y=(pix[:width*height]>>6)
    uv=(pix[width*height:]>>6)
    assert 64<=y.min()<y.max()<=940 and 64<=uv.min()<uv.max()<=960
    assert int(y.max())-int(y.min())>180
    return hashlib.sha256(data).hexdigest()

check_source()
with tempfile.TemporaryDirectory() as tmp:
    edit=Path(tmp)/'edit.csv'
    with edit.open('w') as f:
        out=csv.writer(f)
        out.writerow(columns.split())
        for i,(run,t,mode) in enumerate(samples):
            d=642 if t<90 else 456
            out.writerow([i,'check',0,len(samples),run,t,1,-.08,1.08,d,0,27,1,
                          0,1.2,mode,mode,0,'none',0,0,0,1,0,0])
    ids=','.join(str(i) for i in range(len(samples)) for _ in range(2))
    env=dict(os.environ,STATES=str(states),CACHE=str(cache),EDIT=str(edit),SAMPLES='4')
    seen=set()
    with subprocess.Popen([cache/'film',str(width),ids,'0','1'],cwd=root,env=env,stdout=subprocess.PIPE) as proc:
        try:
            for run,t,mode in samples:
                digest=read_frame(proc.stdout)
                assert read_frame(proc.stdout)==digest, (run,t,mode)
                assert digest not in seen, (run,t,mode)
                seen.add(digest)
                print(f'{run} {t:.3f} mode {mode} {digest}',flush=True)
            assert not proc.stdout.read(1)
            assert proc.wait()==0
        finally:
            if proc.poll() is None: proc.terminate()
print(f'PASS. {len(seen)} distinct 4x MSAA views, exact repeated frames and legal P210 codes.')
