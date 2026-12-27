"""Mix authorised local inputs at normal playback rate. See Music.md for the recording evidence and limitations."""
import sys, math, json, hashlib, csv, subprocess as sp
from pathlib import Path
import numpy as np
from sound import measure,sha,encode,read
HZ=48000
LEN=HZ*900
tracks=[
('Domenico.Scarlatti.Sonata.f.minor.Kirkpatrick.466.ogg','fc1e309d62c85e181c32a0d7e936fb99c5f8e190938dfb6b2919d288aef1d4e8',1.7,-21.0),
('Krux-Minuet.ogg','cc1008f7d53b9c641362f6dd4375ff3d05e9c445e2d8cde615735323c0f34ff7',404.5,-21.0),
('Domenico.Scarlatti.Sonata.b.minor.Kirkpatrick.87.ogg','cb2939c17e1dc0387a477c3754c20891d4811cee9bf2594f5b2363fcba824671',766.5,-21.6)]
def decode(file):
    return np.frombuffer(sp.check_output(['ffmpeg','-nostdin','-v','error','-xerror','-i',file,'-map','0:a:0',
          '-ar','48000','-ac','2','-f','f32le','-']),'<f4').reshape(-1,2)
def add_details(root):
    # Noise and low-Q damped impulses. No recorded kitchen samples.
    rng=np.random.default_rng(7919)
    env=np.zeros((LEN,2),np.float32)
    def grain(time,f0,duration,level,x,slide=0.,edge=.4):
        i=round(HZ*time)
        u=np.arange(round(HZ*duration*6))/HZ
        burst=np.sin(math.tau*f0*u*(1+.5*slide*u/duration))+.26*np.sin(math.tau*f0*2.19*u)
        brush=rng.normal(0,edge,len(u))*np.exp(-8*u/duration)
        mono=(burst+brush)*np.exp(-u/duration)*(1-np.exp(-5500*u))*level
        env[i:i+len(u)] += mono[:,None]*np.sqrt([.5-.45*x,.5+.45*x])
    events=json.loads((root/'audio/additions.json').read_text())
    for frame,source,tick,mass in events:
        liquid=(source=='white' and tick>=210) or (source=='ragu' and tick>=690)
        length=.67 if liquid else .32
        for dt in sorted(rng.uniform(.005,length,round(75*length))):
            f0=rng.uniform(240,700) if liquid else rng.uniform(105,350)
            grain(frame/60+dt,f0,.011 if liquid else .005,
                  rng.uniform(.005,.052)*min(1,mass*8)*(1-dt/length)**.3,rng.uniform(-.6,.5),
                  .34 if liquid else -.13,.34 if liquid else .85)
    counts=[0,0,0]
    with (root/'audio/controls.csv').open() as f:
        for row in csv.reader(f):
            frame,mode,pan,wet,loss,fat,gain,oven,_,stir,press,*_=map(float,row)
            now=frame/60
            if mode==3 and now<404 and loss>0:
                for j in range(rng.poisson( min(36,loss*160)*gain/60 )):
                    grain(now+rng.uniform(0,1/60),rng.uniform(130,440),rng.uniform(.006,.018),
                          rng.uniform(.025,.138)*gain,rng.uniform(-.6,.6),.18,.16)
                    counts[0]+=1
            if stir>.06 and rng.random() < .048*stir:
                # Occasional implement contact. Whitening the attack distinguishes whisk from wood.
                grain(now,510 if now>218 else 205,.025,.05*stir,.28,-.015,.65)
                grain(now+.001,1630 if now>218 else 432,.038,.03*stir,.28,0,.49)
                counts[1]+=1
            if press>.05 and rng.random()<.16*press:
                grain(now,rng.uniform(88,149),.017,.041*press,rng.uniform(-.5,.5),-.06,.51)
                counts[2]+=1
    # Tray entry and removal are implied boundary actions. The section has no knife sound.
    for shot in read(root/'build/shots.csv'):
        if shot['shot'] in ('oven','resting'):
            base=int(shot['firstFrame'])/60+.5
            for dt,amp in [(0,.65),(.12,.25),(.415,1),(.523,.3)]:
                for freq,strength in ((111,.103),(320,.051),(805,.033),(1619,.017)):
                    grain(base+dt,freq,.052,amp*strength,.24,.0,.68)
            for dt in rng.uniform(.04,.417,41):
                grain(base+dt,rng.uniform(150,440),.011,.007,.4-2*dt,0,.78)
    return env,counts
def main(root,library=None):
    d=root/'musical'
    if library is not None: d.mkdir()
    records=[]
    effects=decode(root/'original/Cooking.wav').copy()
    assert len(effects)==LEN
    detail,counts=add_details(root)
    encode(detail,root/'audio/Detail.wav')
    effects+=detail
    del detail
    attenuate=min(0,-3-20*math.log10(abs(effects).max()))
    effects*=10**(attenuate/20)
    base=root/'original/Kitchen.wav'
    encode(effects,base)
    fx=measure(['-i',base])
    print('Kitchen',fx,'additional grains',counts,flush=True)
    if library is None:
        if fx[2] > -2 or np.max(abs(decode(base)-effects)) > 4/2**23:
            raise ValueError('Kitchen-only output failed peak or stem verification')
        print('PASS kitchen-only',sha(base))
        return
    # Slow equal-channel attenuation on music under louder kitchen actions, no compressor on the piano/harpsichord.
    volume=10*np.log10(np.maximum(1e-12,np.mean(effects.reshape(-1,4800,2)**2,axis=(1,2))))
    active=np.clip((volume+35)/14,0,1)
    kernel=np.hanning(25);kernel/=kernel.sum()
    dip=np.convolve(active,kernel,'same')
    score=np.zeros_like(effects)
    for name,digest,start,nominal in tracks:
        src=library/name
        if sha(src)!=digest:raise ValueError('Track changed '+name)
        original=measure(['-i',src])
        db=min(nominal-original[0],-5-original[2])
        x=decode(src)
        first=round(HZ*start);last=first+len(x)
        assert last<LEN and np.max(abs(score[first:last]))==0
        for j in range(0,len(x),HZ):
            section=x[j:j+HZ]
            weights=np.interp((first+j+np.arange(len(section)))/4800-.5,np.arange(len(dip)),dip)
            score[first+j:first+j+len(section)]=section*10**((db-1.45*weights[:,None])/20)
        records.append(dict(file=name,sha256=digest,firstSample=first,exclusiveEnd=last,
            seconds=len(x)/HZ,measurement=original,gain=dB(db),target=nominal))
    encode(score,d/'Music.wav')
    mixed=effects+score
    if not np.isfinite(mixed).all() or np.max(abs(mixed))>=1:raise ValueError('premix range')
    encode(mixed,d/'Review.wav')
    stats=measure(['-i',d/'Review.wav'])
    trim=min(-20-stats[0],-2.5-stats[2])
    encode(mixed*10**(trim/20),d/'Scored.wav')
    result=measure(['-i',d/'Scored.wav'])
    assert result[2] <= -2.35 and fx[2] <= -2
    # The decoded music stem and final PCM must agree with the calculated mix to quantisation precision.
    errors=[]
    for f,v in [(d/'Music.wav',score),(base,effects),(d/'Scored.wav',mixed*10**(trim/20))]:
        raw=decode(f)
        peak=max(np.max(abs(raw[i:i+HZ]-v[i:i+HZ])) for i in range(0,LEN,HZ))
        if peak>4/2**23:raise ValueError((f,peak))
        errors.append(float(peak))
    metrics=dict(sources=records,trimDB=trim,additionalGrains=counts,effectTrimDB=attenuate,scored=result,
        cooking=fx,stemErrors=errors,clock=HZ,sampleCount=LEN,order=['integrated_LUFS','LRA_LU','dBTP'])
    (d/'mix.json').write_text(json.dumps(metrics,indent=2))
    print('PASS',stats,'trim',trim,result,errors)
def dB(db):return round(db,3)
if __name__=='__main__':main(*map(Path,sys.argv[1:]))
