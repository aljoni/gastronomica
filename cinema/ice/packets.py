"""Compare every ProRes packet between the unscored version, credit reel and new master."""
from pathlib import Path
import hashlib,subprocess,sys
def sha(path):
    m=hashlib.sha256()
    with open(path,'rb') as f:
        for part in iter(lambda:f.read(8<<20),b''):m.update(part)
    return m.hexdigest()
def packets(file,tag):
    data=subprocess.check_output(['ffmpeg','-hide_banner','-nostdin','-loglevel','error','-xerror','-i',file,
        '-map','0:v:0','-c:v','copy','-f','framehash','-hash','sha256','-'])
    Path('qc/'+tag+'.sha256-frames').write_bytes(data)
    return [x.split(b',')[-1].strip() for x in data.splitlines() if not x.startswith(b'#')]
a,b,c = [packets(f,tag) for f,tag in zip(sys.argv[1:],['original','credits','musical'])]
assert len(a)==7200 and len(c)==7200 and len(b)==480
assert a[:6720]==c[:6720] and b==c[6720:]
delta=[i for i,(x,y) in enumerate(zip(a,c)) if x!=y]
assert min(delta)>=6720 and max(delta)<7200
print('SHA-256 per packet. 6720 original video packets intact. All 480 credit packets matched the replacement reel.')
print(len(delta),'packets differ from the unscored original. First and last changed indices',min(delta),max(delta))
print('Preamble SHA-256 of binary per-packet digests',hashlib.sha256(b''.join(bytes.fromhex(x.decode()) for x in c[:6720])).hexdigest())
print('Master file SHA-256',sha(sys.argv[3]),flush=True)
