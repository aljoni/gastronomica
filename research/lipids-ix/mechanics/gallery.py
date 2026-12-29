"""Produce the offline comparison from the checked-in numerical summaries only."""
from pathlib import Path
import sys
import json

HERE=Path(__file__).resolve().parent


def load(name):
    return json.loads((HERE/(name+'.json')).read_text(encoding='utf-8'))


def gallery(output):
    bundles=[load(k) for k in ('primary','native','slip','coupled')]
    if len(set(b['SHA256'] for b in bundles))!=1:
        raise ValueError('Different source archives')
    payload={}
    for cadence,base in zip(('primary','native'),bundles):
        out={}
        for group,original in base['groups'].items():
            follow=bundles[2][cadence][group]
            combo=bundles[3][cadence][group]
            unit={}
            scores={**original['scores'],'slip':follow['scores'],**combo['scores']}
            keys=('slider','slider-peak','maxwell','maxwell-peak','slip','dual','combined')
            for spec,old in original['per_unit'].items():
                d=combo['dwells'][spec]
                if old['observed']!=follow['per_unit'][spec]['observed'] or old['observed']!=combo['per_unit'][spec]['observed']:
                    raise ValueError('Different observation series')
                record={**old,**follow['per_unit'][spec],**combo['per_unit'][spec]}
                by_law={}
                for key in ('observed',*keys):
                    cols={x:record[key][x] for x in ('area','compression','tension')}
                    for side in ('compression','tension'):
                        rows=d[side+'2']
                        cols[side+'_hold']=[None if row is None else row['observed_Pa']
                            if key=='observed' else row['predicted_Pa'][key] for row in rows]
                    by_law[key]=cols
                unit[spec]=by_law
            out[group]=dict(rows=unit,held=original['held'],stress={k:scores[k]['held_RMSE_Pa'] for k in keys})
        payload[cadence]=out
    raw=json.dumps(payload,separators=(',',':'),allow_nan=False).replace('<',r'\u003c')
    template=(HERE/'viewer.in').read_text(encoding='utf-8')
    with output.open('x',encoding='utf-8') as f:
        f.write(template.replace('@@DATA@@',raw))


if __name__=='__main__':
    gallery(Path(sys.argv[1]) if len(sys.argv)==2 else HERE/'conditioning.html')
