"""A portable record for a numerical run only. Presentation has no entry in this hash."""
from pathlib import Path
from hashlib import sha256
import json
import sys

base = Path(__file__).resolve().parent
src = base.parents[1]
out = Path(sys.argv[1])
mode = sys.argv[2]
files = [p for p in (src/'engine/core/src/main').rglob('*') if p.is_file()]
files.extend(base/name for name in (
    '../lipids-ii/ReleaseStudy.java','ButterStudy.java','Joint.java','JointStudy.java','Controls.java',
    'FilterStudy.java','Decant.java','beef-assay.py','halloumi.py','butter-check.py','check-controls.py',
    'decant-check.py','origin-audit.py','record.py','run.sh'))


def digest(p):
    return sha256(p.read_bytes()).hexdigest()


outputs = {}
for p in out.iterdir():
    if p.suffix not in ('.csv','.json'):
        raise ValueError('Run the presentation stage separately')
    role='INPUT' if p.name=='cases.csv' else 'DERIVED' if p.suffix=='.json' else 'PREDICTED'
    entry={'sha256':digest(p),'role':role,'bytes':p.stat().st_size}
    if p.suffix=='.csv':
        with p.open('rb') as f:
            entry['records']=sum(1 for _ in f)-1
    outputs[p.name]=entry
data=dict(schema='gastronomica/lipids-iii/1',parent='c9301d5b9b7151b220a41a5df349f10927ebe66d',
          mode=mode,models=['supported-joint/2','drainage-grid/2','confined-drainage/1',
                        'mixed-oil-receipt/1','gravity-current/1','lipid-heating/1','confined-heating/1'],
          source_sha256={p.resolve().relative_to(src).as_posix():digest(p) for p in files},
          conditioning='All additional sweeps and history-dependent controls are fixed in the hashed studies. No PRNG.',
          geometry=dict(order='x then y then z from bottom',shape_xyz=[12,8,8],seconds_per_step=2,
                        recorded_seconds=60,field_seconds=600,stop_s=10800,initial_C=10,
                        cell_origin_key=['id','x','y','z'],temperature='one value per volume',
                        full_precision_history=False),
          scope=['Closed supports, directed per-origin residence laws and separate cups. No anatomical pore packing.',
                 'Cumulative oil and water per source and sensible energy at entry. Cup heat shared after mixing.',
                 'Independent applied-load butter test. Separate contact heating controls. No physical co-registration.',
                 'No study measures actual cooking performance. No free pat, evaporation, strand law or food safety claim.'],
          evidence=['Beef.md','Spatial.md','Origin.md','Butter.md','Cheese.md','Decant.md'],
          measurements=[],files=outputs)
if mode=='final':
    data['geometry'].update(recorded_seconds=None,field_seconds=None)
    data['scope'].append('Final-only mode includes ten joint totals and settings only. Run the full studies to inspect fields.')
with (out/'record.json').open('x',encoding='utf-8') as f:
    print(json.dumps(data,indent=2,sort_keys=True,allow_nan=False),file=f)
