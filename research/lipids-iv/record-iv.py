"""Reproduction manifest for this study, separated from the project tree and UI."""
from pathlib import Path
from hashlib import sha256
import json,sys
base=Path(__file__).resolve().parent
root=base.parents[1]
target=Path(sys.argv[1])
def digest(p):
    h=sha256()
    with p.open('rb') as f:
        for chunk in iter(lambda:f.read(1048576),b''):h.update(chunk)
    return h.hexdigest()
src=[p for p in (root/'engine/core/src/main').rglob('*') if p.is_file()]
src.extend(base/x for x in ('compile.sh run.sh record-iv.py ../lipids-ii/ReleaseStudy.java ../lipids-iii/Joint.java '
    '../lipids-iii/halloumi.py ForkIV.java HotBed.java TraceIV.java SweepIV.java PanIV.java CatchIV.java ButterIV.java '
    'QueueIV.java butter-iv.py cheese-iv.py film-iv.py independent.py assess.py fork-check.py').split())
doc=dict(schema='gastronomica/lipids-iv/1',parent='5b3edc4ca79daa7e5f648310a05761e13d6ffeff',
         source={p.resolve().relative_to(root).as_posix():digest(p) for p in src},
         sources=['Evidence.md','../lipids-iii/Beef.md','Network.md','Pan.md','Dairy.md'],
         labels=['0 background','1 deposit'],versions=['hot-bed/1','liquid-circuit/1','receiving-film/1','compaction-contact/1'],
         layouts=['marbled','blocked','cap','base'],grid_mm=[10,10,10],size=[12,8,8],
         position='x fastest, z bottom up. SI and Celsius unless column unit explicit.',
         dt_s=4,record_s=60,end_s=10800,cell_transfer='flux through +axis face on final preceding step',
         analysis='Sweeps use their own grid and timestep. Full parameter schedules in hashed drivers. No PRNG.',
         provenance='Origin-weighted contributions to either catch. No path reconstruction within cells. Tray aggregates by well and class.',
         assumptions=['55 C hot start, mobile and retained fractions all liquid, artificial pressure store',
                      'Static lattice, water stays in food. No measured tissue permeability or damage',
                      'One-way, interval-batched handoff to separate wetted receiver with no hydraulic feedback',
                      'Butter is an independent compression test. Cheese quantities are derived. No calibration or food safety use.'],
         measurements=[],artifacts={})
for p in sorted(target.iterdir()):
    if not p.name.endswith(('.csv','.json','.csv.gz')):raise ValueError('Use a new folder')
    doc['artifacts'][p.name]=dict(role='DERIVED' if p.suffix=='.json' else 'PREDICTED',bytes=p.stat().st_size,sha256=digest(p))
with (target/'record.json').open('x') as out:json.dump(doc,out,indent=2,sort_keys=True,allow_nan=False)
