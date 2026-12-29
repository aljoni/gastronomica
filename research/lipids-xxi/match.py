"""Bitwise replication check for this checkpoint. Use verify.py for tolerance screens."""
from pathlib import Path
from hashlib import sha256
import sys
out=Path(sys.argv[1])
names=['checks.csv','slab.csv','samples.csv','refused.csv','filter.csv','timing.csv','filter.txt','stops.txt']
if (out/'fine').exists():
    names+=['fine/checks.csv','fine/samples.csv','assessment.txt']
for name in names:
    if (Path('reference')/name).read_bytes()!=(out/name).read_bytes():
        raise SystemExit('Byte mismatch '+name+' (inspect assessment.txt, retain the discrepancy)')
for line in Path('reference/records.sha256').read_text().splitlines():
    code,name=line.split()
    if name.startswith('fine/') and not (out/'fine').exists():continue
    if sha256((out/name).read_bytes()).hexdigest()!=code:
        raise SystemExit('Byte mismatch '+name+' (inspect unrounded records)')
print('PASS reference files and restart digests')
for name in ['Inventory.svg','Timing.svg']+(['Front.svg'] if (out/'fine').exists() else []):
    if (out/name).read_bytes()!=(Path('figures')/name).read_bytes():
        raise SystemExit('Diagram mismatch '+name)
print('PASS exact diagnostic diagrams')
