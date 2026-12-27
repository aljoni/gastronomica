"""Check that damaged prefixes fail for a specific physical or format reason."""
from pathlib import Path
from tempfile import TemporaryDirectory
import csv
import itertools
import runpy
import shutil
import sys

main=runpy.run_path(str(Path(__file__).with_name('audit.py')))['main']
root=Path(sys.argv[1])
spec = [
 ('fields',1,'pressure_Pa',+1,'ideal_gas_Pa'),
 ('fields',1,'free_m2',1e-8,'exposure_m2'),
 ('fields',64,'contact_m2',1e-8,'wall_m2'),
 ('fields',70,'support',.001,'stiffness_Pa'),
 ('fields',75,'dry_kg',1e-7,'dry_kg'),
 ('fields',129,'outer_m',1e-6,'shape_J'),
 ('fields',69,'conductivity_WmK',1e-3,'conductivity_WmK'),
 ('traces',5,'wall_load_Pa',.01,'wall_load_Pa'),
 ('traces',5,'shape_J',1e-3,'shape_J'),
 ('traces',3,'heat_J',1e-2,'energy_J'),
 ('traces',5,'mass_kg',1e-7,'stored_kg'),
 ('traces',5,'free_m2',1e-8,'sum_free_m2'),
 ('traces',2,'support',float('nan'),'Nonfinite'),
 ('traces',2,'s',1,'trace index'),
]
with TemporaryDirectory() as d:
    tmp=Path(d)
    shutil.copyfile(root/'inputs.csv',tmp/'inputs.csv')
    for which,i,k,delta,expected in spec:
        for name in ('fields','traces'):
            with (root/(name+'.csv')).open(encoding='ascii',newline='') as src:
                rows=list(itertools.islice(csv.reader(src),201))
            if name==which:
                j=rows[0].index(k)
                rows[i][j]=str(float(rows[i][j])+delta)
            with (tmp/(name+'.csv')).open('w',encoding='ascii',newline='') as dst:
                csv.writer(dst).writerows(rows)
        try:
            main(tmp)
        except ValueError as error:
            if expected not in str(error) or (tmp/'audit.txt').read_bytes()!=b'INCOMPLETE\n':
                raise
            print('Rejected altered',which,k,'at',expected)
        else:
            raise AssertionError(k)
