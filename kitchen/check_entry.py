"""Audit transfer of a published curve fit. Do not re-estimate from the second lot."""
import csv
import math
import statistics
import sys
from pathlib import Path

root, trial = map(Path,sys.argv[1:])
def read(path):
    with path.open() as f:
        return list(csv.DictReader(f))

observed = {(int(v['C']),int(v['t_min'])):float(v['graph_estimate'])
            for v in read(root/'challenge.csv') if v['case']=='sphere'}
data = read(trial/'predictions.csv')
grid = read(trial/'training.csv')
assert len(grid)==234 and len(data)==4*3*37 and len(observed)==12
for coat in ('false','true'):
    group=sorted((v for v in grid if v['coated']==coat),key=lambda v:float(v['rmse']))
    for v in group[:3]:
        print(coat,'scale',v['scale'],'ratio',v['ratio'],'RMSE',v['rmse'])
for key in ('uniform_fit','shell_fit','uncalibrated_moving','nominal_shell'):
    selected = {(int(v['temp_C']),int(v['minutes'])):v for v in data if v['trial']==key}
    assert len(selected)==111
    for row in selected.values():
        assert all(math.isfinite(float(x)) for k,x in row.items() if k!='trial')
        assert abs(float(row['error_J']))<1e-4 and abs(float(row['max_species_error_kg']))<1e-10
    for t in (24,55):
        diff = [float(selected[tc]['gain_g_per100dry'])-value for tc,value in observed.items() if tc[0]==t]
        print(key,t,'MAE %.4f bias %.4f'%(statistics.mean(map(abs,diff)),statistics.mean(diff)))
    f = selected[93,80]
    print(key,'93 C at 80 min, centre %.5f edge %.5f mean %.5f and 80-150 min change %.5f' %
          (float(f['centre_X']),float(f['edge_X']),float(f['X']),float(selected[93,150]['X'])-float(f['X'])))
