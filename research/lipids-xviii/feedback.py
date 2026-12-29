"""Compare total bath power with the film-only flux, independent of presentation."""
import csv
from pathlib import Path
import sys
from math import pi


def trial(name, root):
    with (root/'Tables'/(name+'.csv')).open() as f:
        return [{k:float(v) for k,v in d.items()} for d in csv.DictReader(f)]


def power(x):
    return x['base_Wm2']*pi*.01**2+(.15*(60-x['lid_C']) if x['gap_m']==80e-6 else 0)


def main(root):
    a,b = trial('Through',root),trial('Clamp',root)
    print('tick,t_s,free_W,clamp_W,net_free_less_clamp_J,free_static_U,clamp_static_U')
    for x,y in zip(a,b):
        def static(z):
            return .15/z['gap_m']+(.15/(pi*.01**2) if z['gap_m']==8e-5 else 0)
        print(int(x['tick']),x['time_s'],power(x),power(y),x['base_J']-y['base_J'],static(x),static(y),sep=',')
    if not (power(a[20])<power(b[20]) and power(a[80])>power(b[80]) and a[80]['base_J']<b[80]['base_J']):
        raise ValueError('changed feedback ordering')
    with (root/'Response.csv').open() as f:
        data={(s['case'],int(s['layers'])):s for s in csv.DictReader(f)}
    for n in (24,48,96):
        def value(label,key):
            return float(data[label,n][key])
        if not 4.1<value('Heat','rise_um')<4.2 or not 7.5<value('Cool','stop_s')<7.6:
            raise ValueError('qualified excursion changed')
        if value('Heat','lid3_C')>=value('Clamp','lid3_C') or value('Cool','out_uL')>=value('Heat','out_uL'):
            raise ValueError('branch effect')
        if value('NoBypass','rise_um')!=0:
            raise ValueError('unresolved corner control changed')
    for s in data.values():
        if any(abs(float(s[k]))>=tol for k,tol in [('heat_error_J',1e-8),('work_error_J',5e-17),('volume_error_m3',3e-17)]):
            raise ValueError('balance check failed')


if __name__=='__main__':
    main(Path(sys.argv[1]))
