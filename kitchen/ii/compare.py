"""Compare an existing run to the published reference, independently of its local manifest."""
import argparse
import csv
import hashlib
from pathlib import Path

REF = Path(__file__).resolve().parent/'reference'


def check(directory):
    expected = {}
    for line in (REF/'SHA256SUMS').read_text(encoding='utf-8').splitlines():
        digest, path = line.split('  ', 1)
        if path in expected:
            raise SystemExit('Duplicate reference '+path)
        expected[path] = digest
    found = {f.relative_to(directory).as_posix() for f in directory.rglob('*')
             if f.is_file() and f != directory/'SHA256SUMS'}
    if found != set(expected):
        raise SystemExit('Different output inventory '+str(sorted(found ^ set(expected))))
    different = [name for name, digest in expected.items()
                 if hashlib.sha256((directory/name).read_bytes()).hexdigest() != digest]
    if different:
        raise SystemExit('Changed files '+str(different))
    for path in REF.rglob('*'):
        if path.is_file() and path.name not in ('README.md', 'samples.csv'):
            key = path.relative_to(REF)
            if (directory/key).read_bytes() != path.read_bytes():
                raise SystemExit('Different compact evidence '+str(key))

    with (REF/'samples.csv').open(encoding='utf-8') as f:
        samples = list(csv.DictReader(f))
    seen = set()
    for folder, arm in [('reference','closed'), ('open','open'), ('held','held'), ('fine','fine')]:
        with (directory/'world'/folder/(arm+'.csv')).open(encoding='utf-8') as f:
            rows = {r['t_s']:r for r in csv.DictReader(f)}
        for sample in samples:
            if sample['arm'] != arm:
                continue
            tick = sample['t_s']
            if tick not in rows or any(rows[tick][k] != v for k, v in sample.items()):
                raise SystemExit('Different sample '+arm+' '+tick)
            seen.add((arm,tick))
    if len(seen) != len(samples) or len(seen) != 84:
        raise SystemExit('Incomplete sample coverage')
    print('Matched',len(expected),'output hashes, compact tables and',len(seen),'sample rows.')


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('run', type=Path)
    check(parser.parse_args().run.resolve())
