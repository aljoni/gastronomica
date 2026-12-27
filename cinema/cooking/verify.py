#!/usr/bin/env python3
"""Independently check packet timestamps, decoded frames, source mix alignment and duration."""
from fractions import Fraction
from pathlib import Path
import json, subprocess as sp, sys, time, os
import numpy as np
def run(*args):
    return sp.check_output(args)
def decoded(p):
    samples=run('ffmpeg','-nostdin','-v','error','-xerror','-i',p,'-map','0:a:0','-f','f32le','-')
    return np.frombuffer(samples,dtype='<f4').reshape((-1,2))
def quality(p,folder):
    prefix='mov' if p.suffix=='.mov' else 'mp4'
    mov=prefix=='mov'
    def log(*args):print(*args,flush=True)
    started=time.monotonic()
    info=json.loads(run('ffprobe','-v','error','-of','json','-show_streams',p))
    v,a=info['streams']
    log(p.name,p.stat().st_size,'bytes')
    desc=['codec_name','profile','width','height','pix_fmt','color_space','color_transfer','color_primaries','r_frame_rate','avg_frame_rate','nb_frames','duration','bit_rate']
    log('Video',*(v.get(k) for k in desc))
    log('Audio',*(a.get(k) for k in ('codec_name','sample_rate','channels','duration','bit_rate')))
    assert v['codec_name']==('prores' if mov else 'h264')
    assert v['profile']==('HQ' if mov else 'High')
    assert v['pix_fmt']==('yuv422p10le' if mov else 'yuv420p')
    assert (v['width'],v['height'])==(3840,2160)
    assert all(v[k]=='bt709' for k in desc[5:8])
    assert v['r_frame_rate']==v['avg_frame_rate']=='60/1'
    assert int(v['nb_frames'])==12288 and float(v['duration'])==204.8
    assert a['codec_name']==('pcm_s24le' if mov else 'aac') and a['channels']==2 and a['sample_rate']=='48000'
    assert float(v['start_time'])==float(a['start_time'])==0. and abs(float(a['duration'])-204.8)<.0001
    tb=Fraction(v['time_base'])
    packet=run('ffprobe','-v','error','-select_streams','v','-show_entries','packet=pts,duration','-of','csv=p=0',p)
    entries=sorted(tuple(map(int,l.split(b',')[:2])) for l in packet.splitlines() if l)
    assert len(entries)==12288
    assert all(ts*tb==Fraction(i,60) and length*tb==Fraction(1,60) for i,(ts,length) in enumerate(entries))
    log('All packet PTS and durations equal n/60 and 1/60 respectively')
    ref=decoded('sound/mix.wav');b=decoded(p)
    log('Decoded stereo samples per channel',len(b))
    assert len(ref)==9830400 and len(b)==len(ref)
    coef=[]
    for t in (0,20,66,100,130,170,199):
        start=t*48000
        stop=start+4*48000
        x=ref[start:stop].mean(axis=1).astype('float64')
        y=b[start:stop].mean(axis=1).astype('float64')
        r=np.fft.irfft(np.fft.rfft(x)*np.conj(np.fft.rfft(y)))
        peak=int(np.argmax(r))
        if peak>len(x)//2:peak-=len(x)
        coef.append(float(r[0]/(np.linalg.norm(x)*np.linalg.norm(y))))
        assert abs(peak)<=1 and coef[-1]>.98,(t,peak,coef[-1])
    log('Audio reference correlation at seven windows including the final decay, minimum',round(min(coef),7))
    if mov:assert np.array_equal(ref,b)
    log('All decoded audio samples identical to master mix',np.array_equal(ref,b),'peak',np.abs(b).max())
    f=folder/(prefix+'.framehash')
    sp.run(['ffmpeg','-loglevel','error','-nostdin','-xerror','-y','-hwaccel','videotoolbox','-i',p,'-map','0:v','-fps_mode','passthrough','-f','framehash','-hash','murmur3',f],check=True)
    raw=[line.split(',') for line in f.read_text().splitlines() if not line.startswith('#')]
    assert len(raw)==12288 and all(int(r[2])==i for i,r in enumerate(raw))
    hashes=[r[-1].strip() for r in raw]
    repeats=[i for i in range(1,len(hashes)) if hashes[i]==hashes[i-1]]
    log('Decoded',len(raw),'full-size pictures,',len(set(hashes)),'distinct. Consecutive repeated-frame indices',len(repeats),repeats[:32])
    log('Verification elapsed',round(time.monotonic()-started,2),'s')
    return repeats
if __name__=='__main__':
    dest=Path('qc');dest.mkdir(exist_ok=True)
    for p in sys.argv[1:]:
        quality(Path(p),dest)
