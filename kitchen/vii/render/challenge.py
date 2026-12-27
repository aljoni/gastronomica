"""Attempt to falsify the reconstruction from a launch geometry and release tables."""
from copy import deepcopy
from pathlib import Path
import runpy
import sys

atlas = runpy.run_path(str(Path(__file__).with_name('render.py')))
key = ('closed', 1200, 10)
data = [atlas['read'](Path(sys.argv[2]), name)[key] for name in atlas['table']]
cells = atlas['vi']['samples'](Path(sys.argv[1]), 'VI')[0][key[:2]]
atlas['verify'](key, *data, cells)
faults = [(0,'ring',1),(0,'temp_C',0.1),(0,'inner_m',1e-5),(0,'high_m',-1e-4),
          (0,'displacement_m',1e-4),(0,'pressure_N',1),(1,'upper',1),
          (1,'pressure_Pa',500),(1,'area_m2',.1),(1,'low_m',1e-3),
          (1,'air_kg',-1),(2,'radius_m',1e-5),(2,'area_m2',1e-5),
          (2,'force_N',1),(2,'shear_Pa',100)]
for n, col, delta in faults:
    changed = deepcopy(data)
    changed[n][0][col] += delta
    try:
        atlas['verify'](key, *changed, cells)
    except ValueError:
        continue
    raise RuntimeError('Uncaught geometry error '+col)
print('Reconstruction rejected',len(faults),'corruptions in memory')
