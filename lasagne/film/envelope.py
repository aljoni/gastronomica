"""Measure an authorised local recording. Dynamics for editing only, no resampling or note transcription."""
import numpy as np, hashlib, sys, json, subprocess as sp, csv
from pathlib import Path
track,out=map(Path,sys.argv[1:])
meta=json.loads(sp.check_output(['ffprobe','-v','error','-show_streams','-show_format','-of','json',track]))
sr=int(meta['streams'][0]['sample_rate'])
x=np.frombuffer(sp.check_output(['ffmpeg','-nostdin','-v','error','-xerror','-i',track,'-ac','2','-f','f32le','-']),'<f4').reshape(-1,2)
if not np.isfinite(x).all() or sr%10:raise ValueError('invalid PCM or sample rate')
r=sr//10
y=x[:len(x)//r*r].reshape(-1,2*r)
levels=10*np.log10(np.maximum(1e-15,np.mean(y**2,axis=1)))
out.mkdir(exist_ok=True)
with (out/'dynamics.csv').open('w') as f:
    w=csv.writer(f,lineterminator='\n')
    w.writerow(['second','RMSdBFS','peakdBFS'])
    for i,(level,peak) in enumerate(zip(levels,np.max(abs(y),axis=1))):
        w.writerow([i/10,round(float(level),3),round(float(20*np.log10(max(peak,1e-10))),3)])
smoothed=np.convolve(levels,np.ones(6)/6,'valid')
def salient(sign):
    events=[]
    for i in np.argsort(sign*smoothed):
        t=round(i/10+.3,1)
        if t>=4 and t<len(x)/sr-5 and all(abs(ev[0]-t)>10 for ev in events):
            events.append([t,round(float(smoothed[i]),2)])
            if len(events)==9:break
    return sorted(events)
print(json.dumps(dict(name=track.name,sha256=hashlib.sha256(track.read_bytes()).hexdigest(),
    samples=len(x),sr=sr,seconds=len(x)/sr,peakDBFS=float(20*np.log10(np.max(abs(x)))),
    activeRange=np.where(levels>-55)[0][[0,-1]].astype(float).__truediv__(10).tolist(),
    quieter=salient(1),stronger=salient(-1)),indent=2))
