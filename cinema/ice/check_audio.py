"""Independent stereo check after muxing, including Foley and musical cue synchronisation."""
from pathlib import Path
import re, subprocess as sp, numpy as np, sys, json, hashlib
def decode(file):
    buf=sp.check_output(['ffmpeg','-v','error','-xerror','-nostdin','-i',file,'-map','0:a:0','-f','f32le','-'])
    a=np.frombuffer(buf,dtype='<f4').reshape((-1,2))
    assert a.shape==(5760000,2) and np.isfinite(a).all()
    assert np.max(abs(a))<1
    return a
def loudness(file):
    raw=sp.run(['ffmpeg','-nostdin','-hide_banner','-nostats','-xerror','-i',file,'-map','0:a:0',
                '-af','ebur128=peak=true:framelog=verbose','-f','null','-'],check=True,capture_output=True)
    s=raw.stderr.decode().split('Summary:')[-1]
    l,r,p=tuple(float(re.search(r'^\s*'+k+r':\s*([-\d.]+)',s,re.M)[1]) for k in ['I','LRA','Peak'])
    assert p<=-1.0
    return {'LUFS':l,'range_LU':r,'dBTP':p}
def match(a,b):
    x,y=a.astype('float64'),b.astype('float64')
    r=np.fft.irfft(np.fft.rfft(x)*np.conj(np.fft.rfft(y)))
    delay=int(np.argmax(r))
    if delay>len(a)//2:delay-=len(a)
    coeff=float(r[0]/(np.linalg.norm(x)*np.linalg.norm(y)))
    return {'lag_samples':delay,'correlation_0':round(coeff,7)}
ref=decode('mix.wav')
for file in map(Path,sys.argv[1:]):
    q=decode(file)
    m=loudness(file)
    m['title']=file.name
    m['equal_to_pcm']=np.array_equal(ref,q)
    if file.suffix=='.mov': assert m['equal_to_pcm']
    m['channels']=[]
    for i in range(2):
        c=q[:,i]
        rms=lambda s:round(20*np.log10(float(np.sqrt(np.mean(s*s)))+1.e-12),2)
        per=dict(peak=round(float(np.max(abs(c))),6),at_rail=int(np.sum(abs(c)>=1)),
                 first_100ms_RMS=rms(c[:4800]),last_100ms_RMS=rms(c[-4800:]),checks={})
        for t in (5.5,23.5,46,53,75.5,91,112,116):
            j=int(t*48000); s=slice(j-48000,j+48000)
            val=match(ref[s,i],c[s])
            assert abs(val['lag_samples'])<=1 and val['correlation_0']>.98,(file,t,i,val)
            per['checks'][str(t)]=val
        m['channels'].append(per)
    print(file.name,m['LUFS'],'LUFS,',m['dBTP'],'dBTP', flush=True)
    print('Min correlation',min(b['correlation_0'] for c in m['channels'] for b in c['checks'].values()),
          'max abs lag',max(abs(b['lag_samples']) for c in m['channels'] for b in c['checks'].values()),flush=True)
    Path('qc/'+file.suffix[1:]+'-audio.json').write_text(json.dumps(m,indent=2)+'\n')
