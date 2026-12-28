"""Independently decode the offline display and reconstruct budgets against ThermalVII."""
from pathlib import Path
from hashlib import sha256
from math import fsum, isfinite
import base64
import csv
import json
import struct
import sys


def verify(ok, message):
    if not ok:
        raise ValueError(message)


def inspect(main, output):
    receipt = json.loads((output/'receipt.json').read_text(encoding='utf8'))
    page = (output/'index.html').read_bytes()
    data = base64.b64decode(page.split(b"atob('")[1].split(b"'")[0],validate=True)
    verify(receipt['format']=='VII.spatial.1' and len(data)==40*(15+9*768)*8,'record geometry')
    for k,file in [('html',page),('data',data),('history',(main/'history.csv').read_bytes())]:
        verify(sha256(file).hexdigest()==receipt[k+'SHA256'],'digest '+k)
    with (main/'history.csv').open(encoding='ascii',newline='') as f:
        history = {(r['case'],float(r['t_s'])):r for r in csv.DictReader(f)}
    error_kg = error_c = 0.
    pos = 0
    for name in ('moving_1_4.0_open','ramp_1_4.0_open'):
        hits = [t for (design,t),r in history.items() if design==name and r['hit70']=='1']
        verify(len(hits)==1,'criterion')
        for t in sorted([*range(0,10801,600),*hits]):
            meta = struct.unpack_from('>15d',data,pos)
            pos+=15*8
            cells = list(struct.iter_unpack('>9d',data[pos:pos+768*72]))
            pos+=768*72
            ref=history[name,t]
            verify(all(map(isfinite,meta)) and meta[0]==t and meta[2]==float(ref['plate_C'])
                   and meta[3]==float(ref['central_C']) and meta[4]==float(ref['J']), 'clock or geometry')
            air=55 if t>=9000 else (90 if name.startswith('moving') else 55+35*min(1,t/4500))
            verify(meta[1]==air and meta[5]==float(ref['vapour_kg'])*1000 and
                   meta[6]==float(ref['marked_kg'])*1000,'boundary')
            centre=[]
            for i,row in enumerate(cells):
                x,y,z=i%12,i//12%8,i//96
                if x in (5,6) and y in (3,4) and z in (3,4):
                    centre.append(row[0])
                verify(all(map(isfinite,row)) and 55<=row[0]<=90 and row[1]>=0 and
                       0<=row[2]<=1 and min(row[3:])>=0,'cell')
                for j in (3,6):
                    verify(0<=row[j+2]<=row[j]+row[j+1]+1e-10,'origin bounds')
                    if not t:
                        verify(row[j+2]==(row[j] if (x+3*y+5*z)%8==0 else 0),'origin mask')
            error_c=max(error_c,abs(fsum(centre)/8-meta[3]))
            for part,j,m in [('W',3,7),('L',6,11)]:
                held,mobile,origin=[fsum(row[j+d] for row in cells)*1e-6 for d in range(3)]
                cups,tagged_cups,wells,tagged_wells=[v*.001 for v in meta[m:m+4]]
                for field,v in [('retained',held),('mobile',mobile),('cups',cups),('wells',wells),
                                ('mark_now',origin+tagged_cups+tagged_wells)]:
                    error_kg=max(error_kg,abs(v-float(ref[part+'_'+field])))
    verify(pos==len(data) and error_kg<1e-11 and error_c<1e-10,'reconstruction')
    print('40 frames, 30720 cells. Peak reconstruction error',error_kg,'kg,',error_c,'C')


if __name__=='__main__':
    inspect(Path(sys.argv[1]),Path(sys.argv[2]))
