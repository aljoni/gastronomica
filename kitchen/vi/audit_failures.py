"""Mutate short copies. Require the intended diagnostic before the prefix ends."""
import csv
from itertools import islice
from pathlib import Path
import runpy
import shutil
import sys
from tempfile import TemporaryDirectory

audit = runpy.run_path(str(Path(__file__).with_name('audit.py')))['main']
root = Path(sys.argv[1])
with TemporaryDirectory() as tmp:
    dest = Path(tmp)
    shutil.copyfile(root/'inputs.csv',dest/'inputs.csv')
    data = {}
    for name,limit in [('fields',64*21),('traces',81),('events',None),
                       ('events-fields',None),('events-traces',None)]:
        with (root/(name+'.csv')).open(encoding='utf-8',newline='') as f:
            data[name] = list(islice(csv.DictReader(f),limit))
    gap = next(i for i,x in enumerate(data['fields']) if float(x['group'])>=0)
    link = next(i for i,x in enumerate(data['traces']) if i%4==0 and float(x['edges'])>0)
    for name,i,key,delta,diagnostic in [
            ('fields',0,'pressure_Pa',1.,'ideal_gas_Pa'),
            ('fields',0,'free_m2',1e-7,'exposure_m2'),
            ('fields',63,'contact_m2',1e-7,'wall_m2'),
            ('traces',2,'heat_J',.01,'energy_J'),
            ('traces',4,'mass_kg',1e-6,'stored_kg'),
            ('traces',4,'wall_load_Pa',1.,'wall_load_Pa'),
            ('traces',4,'shape_J',.01,'shape_J'),
            ('traces',4,'support',float('nan'),'Nonfinite'),
            ('fields',gap,'group',1.,'incorrect slit group'),
            ('fields',gap,'reaction_Pa',1.,'contact complementarity'),
            ('fields',gap,'face_stress_Pa',1e9,'face spring lower bound'),
            ('fields',gap,'gravity_J',1e-4,'element_gravity_J'),
            ('traces',link,'max_jump_Pa',1.,'max_jump_Pa'),
            ('traces',link,'links_opened',1.,'net edge count'),
            ('traces',link,'components',1.,'sampled topology'),
            ('traces',link,'face_J',.005,'face_J'),
            ('traces',link,'coupling_J',1e-7,'coupling_J'),
            ('traces',link,'moved_J',100.,'internal enthalpy traffic'),
            ('events',0,'s',.01,'event identity'),
            ('events-fields',0,'group',1.,'incorrect slit group'),
            ('events-traces',0,'components',1.,'sampled topology')]:
        old = data[name][i][key]
        data[name][i][key] = str(float(old)+delta)
        for k,rows in data.items():
            with (dest/(k+'.csv')).open('w',encoding='utf-8',newline='') as f:
                writer = csv.DictWriter(f,fieldnames=list(rows[0]))
                writer.writeheader()
                writer.writerows(rows)
        data[name][i][key] = old
        try:
            audit(dest)
        except ValueError as e:
            if diagnostic not in str(e) or (dest/'audit.txt').read_text()!='INCOMPLETE\n':
                raise
            print('Rejected altered',name,key,'at',diagnostic)
        else:
            raise AssertionError(key)
