"""Embed only audited records. Plotting never advances or resamples a physical model."""
import csv
import json
from pathlib import Path
import sys

def render(world, dest):
    records={}
    fields='air_C centre_C wall_C rack_C pan_C strip_kg seed_C bath_C sauce_C sauce_kg seeds_kg bath_kg pan_fat_kg film_kg pore_kg heated_C insulated_C blend_C ice_kg water_C residual_J residual_kg stored_kg stored_J pending door'.split()
    for folder, name in [('reference','closed'),('held','held'),('open','open'),('fine','fine')]:
        with (world/folder/(name+'.csv')).open() as f:
            rows=list(csv.DictReader(f))
        records[name]={k:[float(r[k]) if r[k] else None for r in rows] for k in fields}
    html=Path(__file__).with_name('panel.html').read_text(encoding='utf8')
    with dest.open('x',encoding='utf8',newline='\n') as out:
        out.write(html.replace('__DATA__',json.dumps(records,allow_nan=False,separators=(',',':'))))

if __name__=='__main__':
    render(*map(Path,sys.argv[1:]))
