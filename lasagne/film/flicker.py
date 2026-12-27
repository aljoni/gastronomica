"""Measure uncompressed temporal changes with the Breath of the Wok pulse test."""
from pathlib import Path
import csv, hashlib, os, subprocess as sp, sys
import numpy as np

cache=Path(os.environ['CACHE'])
edit=Path(os.environ['EDIT'])
out=Path(sys.argv[1])
out.mkdir(parents=True,exist_ok=False)
with edit.open() as fp:
    frames=list(csv.DictReader(fp))
n=48
# These ranges avoid shot cuts. Includes dynamic apparatus, static states
# during a camera move, quantitative fields and the in-vessel reveal.
runs=[
 ('table',1040),('oil',3760),('vegetables',4110),('press',6060),
 ('mince',5450),('tomato',8360),('simmer',9670),('melt',14970),('roux',16150),('doses',18520),('gel',21030),
 ('kneading',26790),('rollFirst',29830),('rollFirst',30130),('passes',31448),('join',34890),('profile',35880),
 ('cheese',42130),('hotBalance',44520),('reveal',47960),
 ('inner',48570),('last',49920)]
repeat=[6061,42133,49930]
ids=[]
for name,i in runs:
    for j in range(i,i+n):
        if frames[j]['shot']!=name:raise ValueError((j,name,frames[j]['shot']))
        ids.append(j)
ids+=repeat*6
env=dict(os.environ)
p=sp.Popen([cache/'film','3840',','.join(map(str,ids)),'0','1'],stdout=sp.PIPE,env=env)
q=sp.Popen(['ffmpeg','-xerror','-v','error','-n','-nostdin','-f','rawvideo','-pix_fmt','p210le','-s','3840x2160','-framerate','60',
            '-colorspace','bt709','-color_trc','bt709','-color_primaries','bt709','-i','pipe:0',
            '-c:v','h264_videotoolbox','-pix_fmt','nv12','-profile:v','high','-g',str(n),'-bf','0','-b:v','96M',
            '-video_track_timescale','60000','-movflags','+faststart',out/'sequences.mp4'],stdin=sp.PIPE)
refs={i:[] for i in repeat}
def read(i,copy=True):
    raw=p.stdout.read(3840*2160*4)
    if len(raw)!=3840*2160*4:raise ValueError(('Incomplete frame',i))
    if i in repeat:refs[i].append(hashlib.sha256(raw).hexdigest())
    if copy:q.stdin.write(raw)
    arr=np.frombuffer(raw,dtype='<u2').reshape(2,2160,3840)
    if arr.min() < (64<<6) or arr[0].max()>(940<<6) or arr[1].max()>(960<<6) or np.bitwise_or.reduce(arr.ravel())&63:
        raise ValueError(('Out-of-range P210',i))
    return (arr[0,432:1728:3,192:3648:3]>>6).astype(np.int16)
with (out/'frames.csv').open('w') as log,(out/'summary.csv').open('w') as table:
    writer=csv.writer(log,lineterminator='\n')
    total=csv.writer(table,lineterminator='\n')
    writer.writerow('shot frame mean bright meanStep meanCurvature pulses moderatePulses'.split())
    total.writerow('shot first endExclusive mean bright meanStep meanCurvature pulsesPPM moderatePPM'.split())
    for name,start in runs:
        stats=[]
        for k in range(n):
            f=read(start+k)
            if k>=2:
                # Local extremum above/below both neighbours by >10% or >4% of luma excursion.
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
    for i in repeat*6:read(i,False)
q.stdin.close()
if p.wait() or q.wait():raise ValueError("Render or encode failure")
with (out/'repeat.csv').open('w') as fp:
    w=csv.writer(fp,lineterminator='\n')
    w.writerow(['frame','count','sha256'])
    for i,values in refs.items():
        if len(set(values))!=1 or len(values)!=7:raise ValueError(("Repeat failed",i,values))
        w.writerow([i,len(values),values[0]])
sp.run(['ffmpeg','-v','error','-xerror','-nostdin','-i',out/'sequences.mp4','-f','null','-'],check=True)
timing=sp.check_output(['ffprobe','-v','error','-select_streams','v','-show_entries','packet=pts','-of','csv=p=0',out/'sequences.mp4'])
if list(map(int,timing.split()))!=list(range(0,len(runs)*n*1000,1000)):raise ValueError('Incorrect PTS')
print('Verified',len(ids),'4K P210 frames, 3 independent repeats, complete preview decode and 60 Hz PTS')
