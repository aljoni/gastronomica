"""Read decoded frame hashes after verify.sh. Check the shared cut and every credit packet's boundary."""
import json,sys
from pathlib import Path
root=Path(sys.argv[1])
def frames(kind,ext):
    folder=root/'verification'/kind
    path,=folder.glob('*.'+ext+'.framehash')
    report=json.loads((folder/path.name.replace('.framehash','.json')).read_text())
    assert report['frames']['decoded']==6600
    assert report['sound']['maxLagSamples']==0
    rows=[row.split(',')[-1].strip() for row in path.read_text().splitlines() if not row.startswith('#')]
    assert len(rows)==6600
    return rows
for ext in ('mp4','mov'):
    a,b=[frames(kind,ext) for kind in ('Original','Musical')]
    diff=[n for n,(x,y) in enumerate(zip(a,b)) if x!=y]
    assert diff and min(diff)>=6060 and a[6330]!=b[6330] and a[-1]==b[-1]
    print(ext,'matches up to credit card at 6060. First difference',min(diff),'last',max(diff),'total',len(diff))
