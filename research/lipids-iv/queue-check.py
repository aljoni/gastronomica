"""Start fresh JVMs on either side of a checkpoint. No overwrites or sleep."""
import sys,subprocess,pathlib,hashlib,json
folder=pathlib.Path(sys.argv[1])
folder.mkdir()
cp=sys.argv[2]
jobs=['marbled','blocked','marbled-visc-slow','base']
def launch(name,mode,stop,resume='-',ids=jobs,reject=None):
    root=folder/name
    result=subprocess.run(['java','-Djava.awt.headless=true','-Xmx192m','-cp',cp,'QueueIV',str(root),
                           mode,str(stop),str(resume),*ids],text=True,capture_output=True)
    if reject:
        if result.returncode==0 or reject not in result.stderr:raise AssertionError(result)
        print('Expected refusal',reject)
    else:
        result.check_returncode()
        print(result.stdout,end='')
    return root
def read(path,id,ext):return (path/(id+'.'+ext)).read_bytes()
terminal=launch('terminal','terminal',10800)
full=launch('minute','minute',10800)
before=launch('partial','minute',5392)
restored=launch('continued','minute',10800,before)
result={}
for name in jobs:
    end=read(terminal,name,'bin')
    assert end==read(full,name,'bin')==read(restored,name,'bin')
    expected=read(full,name,'csv').splitlines()
    assert len(expected)==182 and expected[-1]==read(terminal,name,'csv').splitlines()[-1]
    assert expected==read(before,name,'csv').splitlines()[:-1]+read(restored,name,'csv').splitlines()[2:]
    result[name]=dict(checkpoint_bytes=len(end),sha256=hashlib.sha256(end).hexdigest())
bad=folder/'refusal_inputs';bad.mkdir()
b=bytearray(read(before,'marbled','bin'));b[-50]^=1
(bad/'marbled.bin').write_bytes(b)
(bad/'blocked.bin').write_bytes(b[:128])
launch('bad','minute',10800,bad,['marbled'],'Checkpoint checksum')
launch('short','terminal',10800,bad,['blocked'],'Checkpoint size')
launch('rewind','terminal',3600,before,['marbled'],'Cannot rewind')
launch('clock','terminal',5391,before,['marbled'],'off grid')
for t in (3600,7200):
    snap=launch('gate'+str(t),'terminal',t,ids=['blocked'])
    after=launch('recover'+str(t),'terminal',10800,snap,['blocked'])
    assert read(terminal,'blocked','bin')==read(after,'blocked','bin')
with (folder/'verification.json').open('x') as f:
    json.dump(result,f,indent=2)
print('PASS all terminal images and minute-sampled histories, non-sample restart and both gate boundaries')
