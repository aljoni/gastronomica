"""Six unscaled axial sections from a single thermal history and five release laws."""
import argparse
import csv
import runpy
import subprocess
import tempfile
from pathlib import Path
from math import ceil, fsum

HERE = Path(__file__).resolve().parent
atlas = runpy.run_path(str(HERE/'render.py'))
verify, save, require, digest = (atlas[k] for k in ('verify','save','require','digest'))
CASES = [('nominal',0),('nominal',10),('exposed',10),('vent',10),('stiff',10),('zero',10)]


def derive(six, seven, out):
    alt = seven/'alternatives'
    source = atlas['vi']['samples'](six,'VI')[0]['closed',1200]
    tables = [atlas['read'](alt,k) for k in atlas['table']]
    original = [atlas['read'](seven,k) for k in atlas['table']]
    every_key = {(variant,1200,ms) for variant,ms in CASES}
    require(all(set(dataset)==every_key for dataset in tables), 'Need exactly six complete frames')
    ceiling = ceil(max([30]+[r['high_m']*1000 for rows in original[0].values() for r in rows]))
    geometry, summary, inputs = [], [], []
    for name in atlas['table']:
        inputs.extend([(seven/(name+'.csv'),name+'.csv'),(alt/(name+'.csv'),'alternatives/'+name+'.csv')])
    with (alt/'runs.csv').open(newline='',encoding='utf-8') as f:
        runs = {(r['arm'],float(r['ms'])): r for r in csv.DictReader(f)}
    for variant, ms in CASES:
        k = variant,1200,ms
        pieces, gas, bonds = [table[k] for table in tables]
        if variant == 'nominal':
            for table,a in zip(original, [pieces,gas,bonds]):
                require(table['closed',1200,ms] == a, 'Nominal sections must match the primary study')
        cells, bodies, _ = verify(k,pieces,gas,bonds,source)
        geometry.extend(cells)
        low, high = {}, {}
        for b in bodies:
            slabs = [c for c in cells if c['body']==b]
            low[b], high[b] = min(c['low_mm'] for c in slabs), max(c['high_mm'] for c in slabs)
        tops = [c for c in cells if c['cell']==15 and c['half']==1]
        mean = fsum(c['high_mm']*(c['outer_mm']**2-c['inner_mm']**2)/32**2 for c in tops)
        run = runs[variant,ms]
        require(float(run['s'])==1200 and abs(float(run['depth_m'])*1000-mean)<1e-8, 'Mean top mismatch')
        require(max(high.values())<=ceiling, 'New crop required. Recompute ALL matched frames first')
        failed = sum(q['broken'] for q in bonds)
        require(int(run['broken'])==failed, 'Inconsistent failed bond count')
        # A modelled bond is an edge, even if its instantaneous force vanishes.
        # Gas, contact and graphical overlap do not provide permanent edges.
        floor = {b for b in bodies if low[b] <= 1e-8}
        reachable = set(floor)
        for _ in bodies:
            for edge in bonds:
                pair = {edge['left'],edge['right']}
                if not edge['broken'] and pair & reachable:
                    reachable.update(pair)
        peak = max(high,key=high.get)
        centre = max((i for i in bodies if bodies[i][0]==0), key=lambda i:bodies[i][-1])
        underside = min((i for i in bodies if bodies[i][0]==0), key=lambda i:low[i])
        require((centre,underside)==(1,0), 'Different centre identification')
        path = {centre}
        for _ in bodies:
            for edge in bonds:
                pair = {edge['left'],edge['right']}
                if not edge['broken'] and pair & path:
                    path.update(pair)
        summary.append(dict(arm=variant,s=1200,ms=ms,mean_mm=mean,peak_mm=high[peak],
            body=peak,low_mm=low[peak],above_rim=int(high[peak]>30),
            bonded_to_floor_set=int(peak in reachable),floor_set=len(floor),clear_rings=4-len({bodies[i][0] for i in floor}),
            underside_mm=low[underside],core_path=int(underside in path),
            entirely_above=sum(z>30 for z in low.values()),failed=failed,total=len(bonds),
            ceiling_mm=ceiling,thrust_N=run['lowest_thrust_N']))
    save(out/'geometry.csv',geometry[0].keys(),geometry)
    save(out/'summary.csv',summary[0].keys(),summary)
    inputs.append((alt/'runs.csv','alternatives/runs.csv'))
    (out/'sources.txt').write_text(''.join(digest(p)+'  VII/'+rel+'\n' for p,rel in inputs)+
        ''.join(digest(six/f)+'  VI/'+f+'\n' for f in atlas['vi']['BASE']+atlas['vi']['EVENTS']),encoding='utf-8')

    return ceiling


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for k in ['VI','VII','output']:
        parser.add_argument(k,type=Path)
    args = parser.parse_args()
    out = args.output
    out.mkdir(parents=True,exist_ok=False)
    ceiling = derive(args.VI,args.VII,out)
    with tempfile.TemporaryDirectory() as temp:
        subprocess.run(['javac','--release','21','-encoding','UTF-8','-Xlint:all','-Werror','-d',temp,
                        str(atlas['PREV']/'Cup.java'),str(HERE/'ReleaseAtlas.java'),str(HERE/'Alternatives.java')],check=True)
        subprocess.run(['java','-Xmx410m','-Djava.awt.headless=true','-cp',temp,'Alternatives',str(out),str(ceiling)],check=True)
    files = sorted(f for f in out.rglob('*') if f.is_file())
    (out/'SHA256SUMS').write_text(''.join(digest(f)+'  '+f.relative_to(out).as_posix()+'\n' for f in files),
                                  encoding='utf-8')


if __name__ == '__main__':
    main()
