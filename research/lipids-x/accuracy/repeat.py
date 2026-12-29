"""Alternating paired trials. Path to the output directory from run.sh."""
import subprocess,statistics,time,sys,csv
from pathlib import Path
d=Path(sys.argv[1])
for p in ('tags','uniform'):
    assert (d/(p+'_linear_16384_320_32_0_384_nested.csv')).exists()
results={p:[] for p in ['tags','uniform']}
for i in range(6):
    for p in list(results)[::1 if i%2 else -1]:
        start=time.perf_counter()
        buf=subprocess.check_output([str((d/'Conveyor').resolve()),p,'linear','16384','320','32','0','384','nested'])
        dt=time.perf_counter()-start
        if buf!=(d/(p+'_linear_16384_320_32_0_384_nested.csv')).read_bytes(): raise ValueError('repeat drift')
        results[p].append(dt)
for p,values in results.items(): print(p,statistics.median(values),*values)
