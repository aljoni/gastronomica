import subprocess,os,sys
from pathlib import Path
dest=Path(sys.argv[2])
guard=os.getenv('GASTRONOMICA_GUARD')
if guard:
    sys.path.insert(0,str(Path(guard).resolve().parent))
    import queue_guard
    monitor=queue_guard.Monitor('WD','external',queue_guard.estimate(1,600,600))
    monitor.check()
    if monitor.dev!=dest.parent.stat().st_dev:raise ValueError('mount')
with dest.open('x') as f:
    proc=subprocess.Popen(['java','-Xmx256m','-XX:-UsePerfData','-cp',sys.argv[1],'CompareV'],stdout=f)
    if guard:queue_guard.oversee(proc,monitor)
    if proc.wait():raise SystemExit(1)
