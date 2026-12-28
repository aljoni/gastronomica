"""Build a relative, versioned output record. No electronic measurements inferred."""
import hashlib
import json
import sys
from pathlib import Path

out = Path(sys.argv[1])
root = Path('../..')
core = root/'engine/core/src/main'
package = core/'java/org/gastronomica'


def sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


files = sorted(p for p in out.iterdir() if p.is_file())
inputs = [package/(stem+'.java') for stem in
          ('Component','Ingredients','Ingredient','Checks','HeatingLayer','LipidHeating')]
inputs.append(core/'resources/org/gastronomica/ingredients.tsv')
inputs += [root/'research/lipids'/name for name in
           ('LayerStudy.java','paths.csv','cases.csv','run.sh','transport.py','inspect_layer.py',
            'notebook.py','verify.py','Butter-evidence.md','Rendering-and-cheese.md',
            'Measurement.md','Design.md','observation-template.csv')]
info = dict(
    schema='gastronomica/lipids-notebook/1',
    parent='studio-v0.2.0-alpha ec0b7f3e5cd21e1d8cf892547ebad82f621f2bb4',
    models=['lipid-heating/1','confined-heating/1','AMF-2024/{dsc,alt,nmr,zero}/1'],
    material='catalogue butter, fraction by mass',
    composition=dict(water=.179,fat=.811,protein=.009,lactose=.001,salt=0),
    density_kg_m3=920, sensible_J_kg_K=2398.19, scale_J_kg_fat=dict(dsc=61960,alt=77440,nmr=61960,zero=0),
    path_sources='Butter-evidence.md, Gerlei 2024 Tables 3 and 4. See register for protocols and uncertainties.',
    initial='Spatially uniform. See cases.csv for geometry, constant reservoirs, dt, sampling and duration.',
    interventions=['prescribe boundaries at admission and hold until end or rejection'],
    scheme='closed plane finite volumes, constant mass, explicit Euler, no stochastic inputs',
    limits=['10–35 C', 'heating only','retained phases','rate-independent transfer hypothesis',
            'fixed area','no tissue or rheology coupling','no validation or safety inference'],
    roles=dict(PREDICTED=['history.csv','profiles.csv','ramp.csv','refine.csv','limits.csv'],
               DERIVED=['verification.json','transport.json','ledger residuals','surface reconstructions'],
               ILLUSTRATIVE=['colour mapping and schematic width in Butter-in-section.html'],
               MEASURED=[]),
    physical_measurements='None. See separate blank template. The curve inputs are transcribed literature summaries.',
    parameters_sha256={str(p.relative_to(root)):sha(p) for p in inputs},
    outputs_sha256={p.name:sha(p) for p in files})
with (out/'record.json').open('x',encoding='utf-8') as f:
    print(json.dumps(info,allow_nan=False,sort_keys=True,indent=2),file=f)
