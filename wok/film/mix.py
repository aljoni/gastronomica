"""Mix only the locally supplied demo master, retaining its entire decoded timeline."""
from pathlib import Path
import sys
import subprocess as sp
import numpy as np
from sound.finish import measure, sha

dry, music, target = map(Path,sys.argv[1:])
if target.exists(): raise FileExistsError(target)
if sha(music) != "2b3580b87345f7c094e6707a8ee8849a7b7ecbd653b35beb02e8edf326b8e01e":
    raise ValueError("Different recording. Check provenance and re-conform before mixing.")
def read(path,frames):
    raw=sp.check_output(["ffmpeg","-v","error","-xerror","-nostdin","-i",path,"-map","0:a:0","-f","f32le","-"])
    data=np.frombuffer(raw,dtype="<f4").reshape(-1,2)
    if data.shape!=(frames,2) or not np.all(np.isfinite(data)):
        raise ValueError("Unexpected audio format or duration")
    return data
rate=48000
fx=read(dry,5280000)
score=read(music,4746240)
start=8*rate
end=start+len(score)
print("Music SHA256",sha(music),"FX SHA256",sha(dry))
print("Music begins at",start,"ends before",end,"48 kHz stereo frames")
print("Music (LUFS, LRA, peak)",measure(["-i",music]))
# Smooth amplitude automation in film seconds, common to left and right.
t=np.arange(len(fx),dtype=np.float64)/rate
def fade(begin,finish):
    return 0.5-0.5*np.cos(np.pi*np.clip((t-begin)/(finish-begin),0,1))
under=fade(7.3,8.4)-fade(98,102)
active=fade(21,22.3)-fade(81,85)
fx_db=-3*under+2.25*active
music_db=-3.7-1.4*active
mix=fx*np.power(10.,fx_db[:,None]/20.)
mix[start:end]+=score*np.power(10.,music_db[start:end,None]/20.)
# Measure float sum before final static trim. No peak clipping or dynamic compressor.
fmt=["-f","f32le","-ar","48000","-ac","2"]
ff=["ffmpeg","-v","error","-nostdin","-xerror","-n"]
import tempfile
target.parent.mkdir(parents=True,exist_ok=True)
with tempfile.TemporaryDirectory(dir=target.parent) as scratch:
    raw=Path(scratch)/"mix.raw"
    mix.astype("<f4").tofile(raw)
    initial=measure([*fmt,"-i",raw])
    trim=min(-16.8-initial[0],-2.25-initial[2])
    print("Pre-trim",initial,"static dB",round(trim,3))
    sp.run([*ff,*fmt,"-i",raw,"-af",f"volume={trim:.4f}dB:precision=double,"
            "aresample=osf=s32:output_sample_bits=24:dither_method=triangular",
            "-c:a","pcm_s24le",target],check=True)
out=read(target,len(fx))
final=measure(["-i",target])
error=np.abs(mix*10**(trim/20.)-out).max()
print("Maximum residual from linear sum",error)
if final[2]>-2.0 or error>1.e-6: raise ValueError("Mix check failed")
print("Final (LUFS, LRA, dBTP)",final,"SHA256",sha(target))
