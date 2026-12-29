"""Compare independent reconstructions, archived outputs and mass and energy checks."""
import csv
import json
from math import isfinite
from pathlib import Path
import sys

dest = Path(sys.argv[1])
def check(condition, msg):
    if not condition:
        raise ValueError(msg)

def read(p):
    with p.open() as f:
        return list(csv.DictReader(f))

reports = [json.loads((dest / (s+'.json')).read_text()) for s in ('direct','continued','closed')]
pairs = read(dest/'replay/Balance.csv')
contrast = read(dest/'replay/Difference.csv')
check(len(pairs)==722 and len(contrast)==361, "Incomplete run")
for i, row in enumerate(pairs):
    t, label = divmod(i,2)
    check(row['trial']==('Direct','Continue')[label] and t==int(row['s']), "Order")
    a = {k:float(v) for k,v in row.items() if k!='trial'}
    check(all(map(isfinite,a.values())), "Nonfinite observation")
    check(abs(a['body_g'] + a['out_g'] - 7.2)<1e-10, "Total g")
    check(abs(a['mobile_inside_g'] + a['unconverted_g'] + a['out_g'] - 1.44)<1e-10, "Active g")
    check(abs((a['Q1_mL']-a['slack_mL'])+a['film_mL']-4)<1e-10, "Capacity accounting")
    check(abs(a['balance_J'])<1e-8 and a['slack_mL']>=0, "Balance")
    if t in (0,180,360):
        b=reports[label]['snapshots'][str(t)]
        for k,v in [('film_mL','film_mL'),('body_g','body_g'),('Q1_mL','body_mL'),
                    ('mesh_film_mL','drawn_film_mL'),('mobile_inside_g','retained_liquid_g'),
                    ('margin_g','margin_liquid_g'),('bulk_kg_m3','bulk_kg_m3')]:
            check(abs(a[k]-b[v])<1e-8, k)
    if label:
        d=contrast[t]
        check(t==int(d['s']), "Difference clock")
        check(abs((a['film_mL']-float(pairs[i-1]['film_mL']))*1000-
                  float(d['more_heat_minus_direct_uL']))<1e-8, "Release contrast")
check(reports[2]['first_positive_film_s'] is None, "Closed specimen")
check(reports[0]['first_drawn_s']==44 and reports[0]['first_positive_film_s']==11, "Drawing threshold")
print('PASS binary reader, paired clocks, mesh, energy, body and liquid ledgers')
for name in ('Balance.csv','Difference.csv'):
    check(Path(name).read_bytes()==(dest/'replay'/name).read_bytes(),
          name+' differs from recorded runtime. Inspect fields before interpretation.')
print('PASS exact reference CSVs')
