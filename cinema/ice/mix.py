"""Use the locally provided piano performance and unmodified film effects. No score generation."""
from pathlib import Path
import hashlib, subprocess as sp, re, sys, json, csv
import numpy as np
sr=48000
n=sr*120
delay=264000
piano=Path(sys.argv[1])
cook=Path(sys.argv[2])
def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(cook)=='2d75c23b8dbcf81a2f4620437e02aa73deb885f5435c57449a8b38d356a12d48'
assert sha(piano)=='f7f22eec1620baa8df841b25e6d11aa36154f05c7a659f92cfb2724da58870e7'
def decode(p,*args,fmt='f64le'):
    return sp.check_output(['ffmpeg','-v','error','-nostdin','-xerror','-i',p,'-map','0:a:0',*args,'-f',fmt,'-'])
def data(p,*args):
    return np.frombuffer(decode(p,*args),'<f8').reshape((-1,2))
head=piano.read_bytes()[:42]
assert head[:4]==b'fLaC' and head[4]&127==0 and head[5:8]==bytes([0,0,34])
pcm=decode(piano,fmt='s16le')
assert len(pcm)==5030572*4 and hashlib.md5(pcm).digest()==head[26:42]
print('FLAC decoded PCM MD5',head[26:42].hex(),'matches embedded STREAMINFO')
a=data(piano,'-af','aresample=48000:resampler=swr:osf=dbl:tsf=dblp:filter_size=128:phase_shift=12:exact_rational=1:cutoff=0.97:filter_type=kaiser:kaiser_beta=12')
b=data(cook)
assert len(b)==n and abs(len(a)-5030572*sr/44100)<1 and delay+len(a)<=n
print('Complete performance', len(a),'stereo samples, interval',delay/sr,(delay+len(a))/sr)
print('Largest absolute source sample at film time',(delay+np.argmax(np.max(abs(a),axis=1)))/sr)
def level(points):
    # Smooth cosine ramps in dB. Identical gains in both channels.
    g=np.zeros(n)
    assert points[0][0]==0 and points[-1][0]==120
    for (lo,x),(hi,y) in zip(points,points[1:]):
        i,j=round(lo*sr),round(hi*sr)
        g[i:j]=x+(y-x)*.5*(1-np.cos(np.pi*np.arange(j-i)/(j-i)))
    return 10**(g[:,None]/20)
def rms(x): return 20*np.log10(max(1e-12,np.mean(x*x)**.5))
def peak(x): return 20*np.log10(max(1e-12,np.max(abs(x))))
def meter(x):
    m=sp.run(['ffmpeg','-nostdin','-hide_banner','-nostats','-f','f64le','-ar',str(sr),'-ac','2','-i','pipe:0',
              '-af','ebur128=peak=true:framelog=verbose','-f','null','-'],input=x.astype('<f8').tobytes(),capture_output=True,check=True)
    s=m.stderr.decode().split('Summary:')[-1]
    return tuple(float(re.search(r'^\s*'+k+r':\s*([-\d.]+)',s,re.M)[1]) for k in ['I','LRA','Peak'])
# Cue times on the unchanged picture clock.
p=[(0,0),(16,0),(24,2.5),(32,3.5),(38,1),(45,0),(50,0),(54,2.5),(57,2.5),
   (61,0),(66,-.5),(71,-2.4),(76,-2.4),(84,0),(94,1),(101,1),(120,1)]
k=[(0,0),(22,0),(23.3,-5),(23.8,-6),(25.8,-16),(29,-15.5),(32,-7.8),(35,-1),
   (39,2),(44,2),(45.97,-3.6),(46.22,-3.6),(47,0),(50,0),(52.7,-12.5),(55.5,-15.8),(56.68,-15.8),(57.9,-8),(61,0),
   (65,3),(68,4.5),(72,4.5),(74.9,2),(75.45,1),(77,0),(106,0),(117,0),(120,-12)]
music=np.zeros_like(b)
music[delay:delay+len(a)]=a
music*=level(p)
foley=b*level(k)
# Ease only the noise floor at the recording edges, with no audible note clipped.
for x,length in [(music[delay:delay+len(a)],int(.065*sr)),(foley,int(.25*sr))]:
    curve=.5-.5*np.cos(np.linspace(0,np.pi,length))
    x[:length]*=curve[:,None]
    x[-length:]*=curve[::-1,None]
raw=music+foley
l,lra,tp=meter(raw)
trim=round(min(-18.5-l,-2.2-tp),2)
print('Mix before static trim',l,lra,tp,'trim dB',trim)
factor=10**(trim/20)
raw*=factor
assert abs(raw).max()<1
sp.run(['ffmpeg','-nostdin','-v','error','-y','-f','f64le','-ar',str(sr),'-ac','2','-i','pipe:0',
    '-af','aresample=osf=s32:output_sample_bits=24:dither_method=triangular','-c:a','pcm_s24le','-map_metadata','-1','mix.wav'],input=raw.astype('<f8').tobytes(),check=True)
y=data(Path('mix.wav'))
assert y.shape==raw.shape and np.max(np.abs(y-raw))<3e-7
with open('cue-levels.csv','w') as out:
    w=csv.writer(out,lineterminator='\n')
    w.writerow(['second','piano_rms_dBFS','kitchen_rms_dBFS','mix_rms_dBFS','mix_peak_dBFS'])
    for i in range(120):
        t=slice(sr*i,sr*(i+1))
        w.writerow([i,*[round(x,3) for x in [rms(music[t]*factor),rms(foley[t]*factor),rms(y[t]),peak(y[t])]]])
for key,x in [('Piano',music*factor),('Kitchen',foley*factor),('Master',y)]:
    m=meter(x)
    print(key,'LUFS, LRA, dBTP',m,'sample peak dBFS',round(peak(x),3))
    assert m[-1] <= -1.9
print('Audio master SHA-256',sha(Path('mix.wav')))
Path('levels.json').write_text(json.dumps(dict(sample_rate=sr,offset_samples=delay,piano_samples=len(a),piano_db=p,kitchen_db=k,static_trim_db=trim),indent=2)+'\n')
