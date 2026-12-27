"""Run perturbations from the installed CLI. Writes only in a fresh directory."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import os,sys,subprocess,hashlib
TRIALS=dict(half="dt=.25",quarter="dt=.125",grid2="grid=2 dt=.25",grid4="grid=4 dt=.25",
    contact="contact=.001",immobile="mobility=0",fast="mobility=1e-9",slow="mobility=1e-11",
    fixed="collapse=0",wait="wait=900",thin="gapMm=.9",short="bake=1500",
    prepHalf="prepStep=.5",prepQuarter="prepStep=.25",cooler="oven=170",hotter="oven=190",
    slowSimmer="watts=230",milk="doses=1",moreFlour="flourG=60",shortRest="rest=300")
def trial(name):
    with (root/(name+'.log')).open('x') as log:
        rc=subprocess.call(['java','-Xmx384m','-cp',str(install/'lib'/'*'),'org.gastronomica.cli.Main',
            '--layers','run',str(root/name)]+TRIALS[name].split(),stdout=log,stderr=subprocess.STDOUT)
    print(name,rc,flush=True)
    return rc
if __name__=='__main__':
    install,root=map(Path,sys.argv[1:])
    if not (install/'lib').is_dir(): raise SystemExit('Pass installDist directory followed by new results directory')
    root.mkdir()
    with ThreadPoolExecutor(2) as pool:
        failures=list(pool.map(trial, TRIALS))
    sys.exit(int(any(failures)))
