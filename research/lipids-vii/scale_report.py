"""Check both rejections and successful results. Execution costs stay outside the reference."""
from pathlib import Path
import json,sys,hashlib,math
r=Path(sys.argv[1])
lines=['method,layers,dt_s,status,expelled_uL,donor_piston_uL,donor_bath_uL,tag_error_m3,volume_error_m3']
def fail(message):raise ValueError(message)
for name in ['Scale','Mixed','Extension','Fraction']:
    directory=r/name
    ticket=(directory/'plan.json').read_bytes()
    for n,dt in json.loads(ticket)[1]:
        trial=json.loads((directory/f'{n}-{dt}.json').read_bytes())
        record=trial['result']
        if trial['case']!=[n,dt] or hashlib.sha256(ticket+record.encode()).hexdigest()!=trial['digest']:
            fail('job checksum')
        result=[name,str(n),str(dt)]
        if record.startswith('refused: '):
            result+=[record.split(': ',1)[1]]+['']*5
        else:
            fields=record.split(',')
            key,nx,d,vol,o,piston,b,bath,tagerr,verr=fields
            if not (key=='base' and int(nx)==n and float(d)==dt and float(o)==float(b)==0
                    and 0<float(vol)<37.64 and 0<=float(bath)<=float(piston)<=18.82
                    and 0<=float(tagerr)<1e-18 and 0<=float(verr)<1e-15):
                fail('refinement balance')
            result+=['accepted',vol,piston,bath,tagerr,verr]
        lines.append(','.join(result))
if len(lines)!=32:fail('missing cases')
content='\n'.join(lines)+'\n'
if len(sys.argv)==3 and sys.argv[2]=='--print':print(content,end='')
elif content!=Path(__file__).with_name('scale-reference.csv').read_text():
    fail('Unexpected change in outcomes or refusals. Inspect the job records.')
else:print('Verified 31 resolution trials including explicit refusals.')
