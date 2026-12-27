"""Check generated files against the published research reference, including the manifest."""
import argparse
import hashlib
from pathlib import Path


def check(directory):
    ref = Path(__file__).resolve().parent/'reference'
    records = (ref/'SHA256SUMS').read_text(encoding='utf-8').splitlines()
    expected = {}
    for line in records:
        digest,name = line.split('  ',1)
        if name in expected:
            raise SystemExit('Duplicate digest for '+name)
        expected[name]=digest
    actual = {p.relative_to(directory).as_posix() for p in directory.rglob('*') if p.is_file()}
    if actual!=set(expected)|{'SHA256SUMS'}:
        raise SystemExit('Output inventory mismatch '+str(sorted(actual^(set(expected)|{'SHA256SUMS'}))))
    for name,digest in expected.items():
        if hashlib.sha256((directory/name).read_bytes()).hexdigest()!=digest:
            raise SystemExit('Unexpected output '+name)
    for file in ref.rglob('*'):
        if file.is_file() and file.read_bytes()!=(directory/file.relative_to(ref)).read_bytes():
            raise SystemExit('Different compact reference '+file.name)
    print('Matched',len(records),'output digests, manifest and compact evidence.')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory',type=Path)
    check(parser.parse_args().directory.resolve())
