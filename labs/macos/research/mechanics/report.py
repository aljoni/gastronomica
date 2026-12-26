"""Offline strip report. No packages required. Pass the Lab gallery directory and an output path."""
import base64
import csv
import json
from pathlib import Path
import sys

root = Path(__file__).resolve().parent
gallery, destination = map(Path, sys.argv[1:])
def rows(name):
    with (root / 'results' / (name+'.csv')).open() as f:
        yield from csv.DictReader(f)

def key(row):
    return row['trial'],int(float(row['s'])),row['event']

trials = {key(r):r for r in rows('trials')}
modes = {k:[] for k in ['oneway','dry','coupled','finite']}
last = {}
for a in rows('shape'):
    m,t,event = key(a)
    b = trials[m,t,event]
    xs = [float(a['xMm'+str(i)]) for i in range(45)]
    ys = [float(a['liftMm'+str(i)]) for i in range(45)]
    assert abs(max(ys) - float(b['liftMm'])) < 1e-9
    assert abs(xs[-1]-float(b['spanMm'])) < 1e-9
    assert min(ys) >= -1e-9
    def series(name, scale=1):
        return [round(float(a[name+str(i)])*scale,4) for i in range(11)]
    d = {n:round(float(b[n]),5) for n in ['massG','plateC','outFatG','midC','support','liftMm','lengthMm']}
    d.update(t=t, flip=event=='turn', limit=b['limited']=='true',
             points=[[round(x,4),round(y,5)] for x,y in zip(xs,ys)],
             fraction=series('support',100),flux=series('fluxWm2',.001),
             strain=series('strain',100),bend=series('bendPerM'))
    modes[m].append(d)
    last[m] = b
assert all(len(r)==484 for r in modes.values())
assert all((r[121]['flip'] and r[121]['t']==120) for r in modes.values())
page = (root/'report.html.in').read_text().replace('@@TRACE@@',json.dumps(modes,separators=(',',':')))
for name in ['24-strip-before','25-strip-after','27-strip-support','29-strip-heat','33-strip-480','35-steak-curved']:
    src='data:image/png;base64,'+base64.b64encode((gallery/(name+'.png')).read_bytes()).decode()
    page=page.replace('@@'+name+'@@',src)
predictions = {}
for r in rows('transfer'):
    if r['panC'] != r['nominalC']:
        continue
    label = r['nominalC']+' °C  ·  '+r['min']+' min'
    entry = predictions.setdefault(label,[label,None,None])
    entry[{'moving':1, 'coupled':2}[r['model']]] = float(r['restedYield'])
assert len(predictions)==6 and all(None not in r for r in predictions.values())
page=page.replace('@@PREDICTIONS@@',json.dumps(list(predictions.values())))
assert '@@' not in page
destination.write_text(page,encoding='utf-8')
print(destination.name, destination.stat().st_size, 'bytes, 1936 frames verified against archived extrema and spans')
