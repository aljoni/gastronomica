"""Independent digest check. Never substitutes local hashes for the research record."""
from pathlib import Path
import hashlib, sys
root=Path(sys.argv[1])
known=(Path(__file__).resolve().parent/'reference.sha256').read_text().splitlines()
checks=set()
for line in known:
    sha,name=line.split('  ',1)
    if name in checks or len(sha)!=64 or not (root/name).resolve().is_relative_to(root.resolve()):
        raise ValueError(name)
    if hashlib.sha256((root/name).read_bytes()).hexdigest()!=sha:
        raise ValueError(f'Digest differs for {name}. Check versions and numerical diagnostics before using this run.')
    checks.add(name)
if not checks: raise ValueError('Empty reference')
print('Verified',len(checks),'research references.')
