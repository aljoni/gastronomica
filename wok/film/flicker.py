"""Temporal audit of native Metal output *before* compression. Python with NumPy."""
from pathlib import Path
import csv,hashlib,os,subprocess as sp,sys
import numpy as np
src, cache, out=map(Path,sys.argv[1:])
out.mkdir(exist_ok=False,parents=True)
header,*edit=list(csv.reader((src/'build/edit.csv').open()))
# Each range is continuous, with no cuts or colour-view dissolves.
runs=[('steel',392),('oil',1050),('load',1410),('macro',1704),('blade',2000),
      ('tilt',2250),('land',2840),('turn',3410),('burst',4230),('match',4930)]
n=48
ids=[i for _,a in runs for i in range(a,a+n)]
ids+=[1744]*6
env=dict(os.environ,STATES=str(src/'states'),EDIT=str(src/'build/edit.csv'),CACHE=str(cache),SCORE="1",SAMPLES="4")
p=sp.Popen([cache/'film','3840',','.join(map(str,ids)),'0','1'],stdout=sp.PIPE,env=env)
q=sp.Popen(['ffmpeg','-xerror','-v','error','-n','-nostdin','-f','rawvideo','-pix_fmt','p210le','-s','3840x2160','-framerate','60',
            '-colorspace','bt709','-color_trc','bt709','-color_primaries','bt709','-i','pipe:0',
            '-c:v','h264_videotoolbox','-pix_fmt','nv12','-profile:v','high','-g','48','-bf','0','-b:v','96M',out/'sequences.mp4'],stdin=sp.PIPE)
refs=[]
with (out/'frames.csv').open('w') as log,(out/'summary.csv').open('w') as table:
    writer=csv.writer(log,lineterminator='\n')
    total=csv.writer(table,lineterminator='\n')
    writer.writerow('shot frame mean bright meanStep meanCurvature pulses moderatePulses'.split())
    total.writerow('shot first endExclusive mean bright meanStep meanCurvature pulsesPPM moderatePPM'.split())
    for r,(name,start) in enumerate(runs):
        stats=[]
        for k in range(n):
            data=p.stdout.read(3840*2160*4)
            if len(data)!=3840*2160*4: raise ValueError("Incomplete frame")
            q.stdin.write(data)
            # Fixed screen sampling lattice, middle 90% of width and 60% of height.
            f=(np.frombuffer(data,dtype='<u2',count=3840*2160).reshape(2160,3840)[432:1728:3,192:3648:3]>>6).astype(np.int16)
            if k>=2:
                # Local extremum above/below BOTH neighbours by more than 10% (or 4%) of luma excursion.
                excess=np.maximum(np.minimum(b-a,b-f),np.minimum(a-b,f-b))
                row=[(b.mean()-64)/876,(b>720).mean(),np.abs(f-b).mean()/876,
                     np.abs(f+a-2*b).mean()/876,(excess>87.6).mean(),(excess>35.04).mean()]
                writer.writerow([name,start+k-1,*row]);stats.append(row)
            if k:a=b
            b=f
        means=np.mean(stats,axis=0)
        means[-2:]*=1e6
        total.writerow([name,start,start+n,*np.round(means,7)])
        print(name, 'pulse ppm', np.round(means[-2:],1),flush=True)
    for i in range(6):
        data=p.stdout.read(3840*2160*4)
        if len(data)!=3840*2160*4:raise ValueError("Missing repeat")
        refs.append(hashlib.sha256(data).hexdigest())
q.stdin.close()
if p.wait() or q.wait() or len(set(refs))!=1:raise ValueError("Repeat or encode failure")
(out/'repeat.txt').write_text("Six exact full frame repetitions at frame 1744\n"+'\n'.join(refs)+'\n')
