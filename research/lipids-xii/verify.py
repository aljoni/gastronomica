"""Exact checkpoint check for the published reference runtime. Diagnose rather than silently rebaseline."""
import csv,sys,hashlib
from pathlib import Path
dest=Path(sys.argv[1])
refs=dict(line.split() for line in Path(__file__).with_name('results.sha256').read_text().splitlines())
with (dest/'observations.csv').open() as stream:
    rows=list(csv.DictReader(stream))
digest=hashlib.sha256(b''.join(bytes.fromhex(row['checkpoint_sha256']) for row in rows)).hexdigest()
print('paired states',sys.argv[2],digest)
if refs.get(digest)!=sys.argv[2]:raise ValueError('Different states. Compare the individual inputs, step boundaries and runtime.')
