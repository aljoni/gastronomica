"""Pack recorded display data and a 120 s binary64 start state. No network calls."""
import csv,json,sys,struct,base64,math
from pathlib import Path
from array import array

here=Path(__file__).absolute().parent
device=Path(sys.argv[1])
mass=917*.002**3
ranges=[(10.,25.),(10.,25.),(0.,mass),(0.,mass),(0.,mass*100000)]
def encode(name):
    p=device/name
    assert (p/'OK').is_file()
    data=array('H')
    with (p/'field.f64').open('rb') as f:
        for i,(x,) in enumerate(struct.iter_unpack('>d', f.read())):
            a,b=ranges[i%5]
            assert 0<=(x-a)/b<=1
            data.append(round(65535*(x-a)/b))
    assert len(data)==3072*5*61
    if sys.byteorder=='big':data.byteswap()
    return base64.b64encode(data.tobytes()).decode()

with (device/'parent'/'field.f64').open('rb') as f:
    f.seek(12*3072*40)
    seed=[v for row in struct.iter_unpack('>5d',f.read(3072*40)) for v in row[:2]]
knots=[]
for row in list(csv.reader((here/'material.csv').open()))[1:5]:
    if not knots:d0=float(row[4])
    knots.append([int(row[1]),float(row[2])/100,(d0-float(row[4]))*.01*1000*float(row[6])])
(device/'start.json').write_text(json.dumps([seed,knots]))
if len(sys.argv)>2:
    template=(here/'inspect.in').read_text()
    payload=json.dumps([encode('parent'),encode('draw'),ranges,seed,knots],separators=(',',':'))
    Path(sys.argv[2]).write_text(template.replace('@FORK@',(here/'fork.js').read_text()).replace('@DATA@',payload))
