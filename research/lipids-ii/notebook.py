"""Identify exact source, assumptions and predicted histories without local paths or timing."""
from hashlib import sha256
import json
from pathlib import Path
import sys

run = Path(sys.argv[1])
base = Path(__file__).resolve().parent
repo = base.parents[1]
core = repo/'engine/core/src/main'
files = [p for p in core.rglob('*') if p.is_file()] + [
    p for p in base.iterdir() if p.suffix in {'.java','.py','.csv','.sh'}]
source = {p.relative_to(repo).as_posix(): sha256(p.read_bytes()).hexdigest() for p in files}
roles = {
    'INPUT': 'thermal-inputs.csv extraction-inputs.csv',
    'PREDICTED': 'thermal.csv cells.csv extraction.csv ledger.csv creep.csv trough.csv film-profile.csv heat-series.csv transfer-series.csv',
    'DERIVED': 'stop.csv benchmarks.json verification.json similarity.csv cheese.json tissue.json',
    'ILLUSTRATIVE': 'Inspector.html Film.html',
    'MEASURED': ''
}
outputs = {}
for role, names in roles.items():
    for name in names.split():
        content = (run/name).read_bytes()
        outputs[name] = {'role': role, 'sha256': sha256(content).hexdigest(), 'bytes': len(content)}
        if name.endswith('.csv'):
            outputs[name]['records'] = len(content.splitlines())-1
if set(outputs) != {p.name for p in run.iterdir()}:
    raise ValueError('Unknown or missing study file')
record = dict(schema='gastronomica/lipids-II/notebook/1',
              parent='296280d01a826e346b6c2df814393e0bedd0c5f3',
              components=['lipid-heating/1','confined-heating/1','extraction-cell/2',
                          'series-creep/1','gravity-current/1','Lipids-II/cheese-shear/1','R2-endpoint/1'],
              source_sha256=source, files=outputs, physical_observations=[],
              registers=['Thermal-evidence.md','Design.md','Structure.md','Transport.md','Cheese.md','Validation.md'],
              reproduction='sh research/lipids-ii/run.sh NEW_DIRECTORY',
              clock='Separate fixture clocks in seconds. Interventions in input CSVs or hashed study source. No random draws.',
              scope=['Closed layer. No motion or water transfer. Only the original path through 35 C retains the old evidence bounds.',
                     'Oil extraction under prescribed access and pressure in a supported fixture. All nonlipids retained.',
                     'The open receiver at 300 s is placed into a second fixture. External geometry reset. No trajectory.',
                     'Fixed-temperature shear assays with no coupling to the fluid or thermal states.',
                     'Predictions are conditional. No physical validation. Displays interpolate no new histories.'])
with (run/'record.json').open('x',encoding='utf-8') as f:
    print(json.dumps(record,allow_nan=False,sort_keys=True,indent=2),file=f)
