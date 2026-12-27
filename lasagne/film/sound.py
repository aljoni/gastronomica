"""Control Lab synthesis from immutable states. No video reads and no music."""
from pathlib import Path
import csv, math, sys, subprocess as sp, json, hashlib
import numpy as np
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parents[1]/'stir/film/sound'))
from finish import measure,sha
def read(p):
    with p.open() as f:yield from csv.DictReader(f)
def cues(src,edit,out):
    trials={n:list(read(src/(n+'.csv'))) for n in ('pasta','ragu','white','balance','cool-balance')}
    additions=[]
    prev=None
    with (out/'controls.csv').open('x') as f:
        w=csv.writer(f,lineterminator='\n')
        for i,s in enumerate(read(edit)):
            scene=int(s['scene']); tick=float(s['tick']);n=s['src'];send=float(s['send'])
            if int(s['frame'])!=i:raise ValueError('Non-contiguous edit')
            event=0;chop=0;stir=press=flow=loss=oven=mode=gain=0
            t=i/60
            pan=float(s['panC']);temp=float(s['tempC']);water=float(s['water'])
            fat=1000*float(s['kg'])*float(s['fat'])*float(s['melt'])
            if scene in (1,2):
                data=trials[n];k=min(int(tick),len(data)-2)
                loss=max(0,float(data[k+1]['evapG'])-float(data[k]['evapG']))
                heat=max(0,min(1,(pan-36)/95))
                mode=1 if scene==1 and tick<690 else 3
                gain=send*(.50 if mode==1 else .61)*heat
                speed=float(s['stirring'])
                stir=speed*send*(.54+.46*math.cos(3*float(s['phase']))**2)
                if scene==2:stir*=1.12/math.sqrt(max(1,float(s['viscosity'])))
                entering=prev is not None and prev[0]==n and tick>prev[1] and tick-prev[1]<20
                if entering:
                    dkg=float(data[int(tick)]['inputKg'])-float(data[int(prev[1])]['inputKg'])
                    if dkg>.00001:
                        event=min(.7,.17+.75*dkg)
                        additions.append((i,n,tick,round(dkg,4)))
                        if n=='white' and tick<110:event*=.36
            if scene in (6,7):
                data=trials['cool-balance' if n=='cool' else 'balance'];k=min(int(tick/10),len(data)-2)
                loss=max(0,100*(float(data[k+1]['netEvapKg'])-float(data[k]['netEvapKg'])))
                mode=2 if scene==6 else 3
                gain=send*(.83 if scene==6 else .38)
                oven=(160 if n=='cool' else 180) if scene==6 else 22
            if scene in (3,4):
                x=trials['pasta'][int(tick)]
                if s['card']=='text':
                    action=x['stage']
                    if action=='mix':flow=.54*float(x['work'])*(.45+.55*math.sin(t*4.83)**2)
                    if action=='knead':press=float(x['work'])*(.14+.79*max(0,math.cos(5*t+.5*math.sin(t)))**4)
                    if action=='roll':press=.6*(.51+.49*math.sin(t*2.1)**2)
                    if action=='cut' and prev and int((tick-2451)*.5)>int((prev[1]-2451)*.5):chop=.8
            room=(.83+.14*math.cos(.45*t)+.06*math.sin(1.05*t))*(1+.4*send)
            w.writerow([i,mode,pan,water,loss,fat,gain,oven,room,stir,press,flow,event,chop])
            prev=n,tick
    if len(additions)!=9:raise ValueError(additions)
    print('Addition cues',additions,flush=True)
    (out/'additions.json').write_text(json.dumps(additions,indent=2))
def encode(samples,dest):
    # Only triangular one-LSB dither at the final quantisation.
    sp.run(['ffmpeg','-v','error','-nostdin','-n','-f','f32le','-ar','48000','-ac','2','-i','-',
        '-af','aresample=osf=s32:output_sample_bits=24:dither_method=triangular','-c:a','pcm_s24le',dest],
        input=samples.astype('<f4').tobytes(),check=True)
def gain(path,loudness,headroom):
    info=measure(['-i',path])
    return min(loudness-info[0],headroom-info[2])
def render(src,root):
    out=root/'audio'
    out.mkdir()
    dest=root/'original';dest.mkdir(exist_ok=True)
    edit=root/'build/edit.csv'
    cues(src,edit,out)
    sp.run(['xcrun','swiftc','-swift-version','5','-target','arm64-apple-macos14.0','-O',
        '-module-cache-path',out/'modules',D.parents[1]/'labs/macos/Sources/FryingAudio.swift',
        D/'Sound.swift','-o',out/'synth'],check=True)
    stems=[out/(n+'.f32') for n in ('Heat','Handling')]
    for s in stems:s.touch()
    sp.run([out/'synth',out/'controls.csv',*stems],check=True)
    samples=54000*800
    mix=np.zeros((samples,2),np.float32)
    fade=np.sin(np.linspace(0,math.pi/2,96000,dtype='f'))**2
    metrics={'editSHA256':sha(edit),'frames':54000}
    for f in stems:
        x=np.fromfile(f,dtype='<f4').reshape(samples,2)
        if not np.isfinite(x).all() or abs(x).max()>=1:raise ValueError(f)
        x[:len(fade)]*=fade[:,None];x[-len(fade):]*=fade[::-1,None]
        before=measure(['-f','f32le','-ar','48000','-ac','2','-i',f])
        db=min((-26 if f.stem=='Heat' else -29)-before[0],-7-before[-1])
        x*=10**(db/20)
        encode(x,f.with_suffix('.wav'))
        metrics[f.stem]=[before,db]
        mix+=x
    temp=out/'premix.wav'
    encode(mix,temp)
    trim=gain(temp,-23,-3)
    mix*=10**(trim/20)
    master=dest/'Cooking.wav'
    encode(mix,master)
    metrics.update(trim=trim,levels=measure(['-i',master]),sha256=sha(master))
    print(metrics)
    (out/'report.json').write_text(json.dumps(metrics,indent=2))
if __name__=='__main__':render(*map(Path,sys.argv[1:]))
