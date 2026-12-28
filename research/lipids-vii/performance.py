"""Optional timings, kept outside the numerical references. Run after columns.sh."""
import sys, json, time, subprocess, statistics, tempfile, resource, platform
from pathlib import Path
root=Path(sys.argv[1]).resolve()
cmd=['java','-XX:-UsePerfData','-Xmx128m','-cp',str(root/'Classes'),'Column']
out=[]
for n in (8,32,128):
    p=subprocess.run(cmd+['base',str(n),'.25','bench'],check=True,capture_output=True,text=True)
    times=[]
    for row in p.stdout.splitlines():
        _,_,ns,end,err=row.split(',')
        times.append(int(ns)*1e-9)
        assert abs(float(err))<1e-15
    m=statistics.median(times)
    out.append(dict(n=n,sim_s=360,dt_s=.25,wall_s=times,median_s=m,speed=360/m))
def size(path,glob):
    return sum(f.stat().st_size for f in path.glob(glob))
with tempfile.TemporaryDirectory(dir=root) as d:
    wall=[]
    for i in range(3):
        target=Path(d)/str(i)
        start=time.perf_counter()
        subprocess.run(cmd+['base','32','.25',str(target)],check=True)
        wall.append(time.perf_counter()-start)
        for f in target.iterdir():
            assert f.read_bytes()==(root/'base'/f.name).read_bytes()
    checkpoint=size(target,'*.col')
    record=size(target,'*.jsonl')
print(json.dumps(dict(system=platform.system(),arch=platform.machine(),timings=out,
    fresh_process_record_s=wall,checkpoints_B=checkpoint,frames_B=record,
    max_child_rss=resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss,
    rss_units='B' if platform.system()=='Darwin' else 'check platform (Linux KiB)'),indent=2))
