"""Write the offline inspector from a verified run. No network or Python packages needed."""
import argparse
import csv
import json
from pathlib import Path
import runpy

HERE = Path(__file__).resolve().parent
FIELDS = ('ms gauge_Pa gas_C film_C drop_C film_mg drop_mg vapor_mg air_mg radius_um '
          'geometric_mm2 active_mm2 drop_heat_J drop_latent_J film_latent_J '
          'air_in_mg vapor_out_mg gap_gain_mm upper_mm base_mm floor_Ns work_J '
          'damage_mask port_mm2 force_gauge_Pa thrust_N kinetic_J energy_error_J').split()


def read(dest,name):
    with (dest/name).open(encoding='utf8') as f:
        yield from csv.DictReader(f)


def write(dest,path):
    runpy.run_path(str(HERE/'compare.py'))['check'](dest)
    data={}
    for row in read(dest,'trace.csv'):
        if row['case'] not in data:
            data[row['case']]={k:[] for k in FIELDS}
        for key in FIELDS:
            data[row['case']][key].append(float('%.10g'%float(row[key])))
    design=[row for row in read(dest,'design.csv') if row['dt_us']=='0.15625' and row['epsilon']=='0.0009765625']
    inverse=[row for row in read(dest,'alias.csv') if row['steps']=='16000']
    payload=json.dumps([data,design,inverse],allow_nan=False,separators=(',',':'))
    template=(HERE/'instrument.html').read_text(encoding='utf8')
    with path.open('x',encoding='utf8',newline='\n') as f:
        f.write(template.replace('/*RECORDS*/',payload))
    print('Wrote offline inspector for',len(data),'detailed cases.')


if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('directory',type=Path)
    p.add_argument('inspector',type=Path)
    args=p.parse_args()
    write(args.directory,args.inspector)
