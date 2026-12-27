#!/usr/bin/env python3
"""Run the installed study fixtures, check independent references and repeat every run."""
import argparse
import hashlib
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def record(lib, path, name, small, first=None):
    cmd = ['java', '-Xmx512m', '-cp', str(lib / '*'), 'org.gastronomica.cli.Main',
           '--study', name, str(path)]
    if small:
        cmd.append('--summary')
    if first:
        cmd.extend(['--replay', str(first)])
    subprocess.run(cmd, check=True)
    actual = {}
    for file in sorted(path.iterdir()):
        if file.name != 'SHA256SUMS':
            with file.open('rb') as f:
                digest = hashlib.sha256()
                for block in iter(lambda: f.read(1024 * 1024), b''):
                    digest.update(block)
            actual[file.name] = digest.hexdigest()
    manifest = {line.split()[1]: line.split()[0] for line in (path / 'SHA256SUMS').read_text().splitlines()}
    if actual != manifest:
        raise SystemExit(f'Output manifest mismatch in {path}')
    return actual


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path, help='a new directory, allow 1.2 GiB for full fields')
    parser.add_argument('--summary', action='store_true')
    parser.add_argument('--lib', type=Path, default=ROOT / 'engine/cli/build/install/gastronomica/lib')
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=False)
    differences = []
    for name in ['fire', 'mince', 'egg']:
        expected = {}
        for line in (ROOT / 'docs/expected' / (name + '.sha256')).read_text().splitlines():
            digest, leaf = line.split()
            if not args.summary or not leaf.endswith('.f32'):
                expected[leaf] = digest
        first = args.output / name
        actual = record(args.lib, first, name, args.summary)
        again = record(args.lib, args.output / (name + '-again'), name, args.summary, first)
        if actual != again:
            raise SystemExit(f'Non-deterministic {name} output')
        differences.extend(k for k in actual.keys() | expected.keys() if actual.get(k) != expected.get(k))
        print(f'{name} record and replay matched, {len(actual)} streams', flush=True)
    if differences:
        raise SystemExit('Film archive digest mismatch: ' + ', '.join(sorted(differences)))
    print('All reference digests match.')


if __name__ == '__main__':
    main()
