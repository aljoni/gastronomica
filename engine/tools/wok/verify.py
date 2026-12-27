#!/usr/bin/env python3
"""Record and replay the three film inputs using the installed CLI, checking each file."""
import argparse
import hashlib
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[3]


def reference(path):
    result = {}
    for line in path.read_text(encoding='utf-8').splitlines():
        digest, name = line.split()
        if name in result:
            raise ValueError('Duplicate name in ' + str(path))
        result[name] = digest
    return result


def record(lib, output, trial, expected, previous=None):
    cmd = ['java', '-Xmx512m', '-cp', str(lib / '*'), 'org.gastronomica.cli.Main',
           '--wok', trial, str(output)]
    if previous is not None:
        cmd.append(str(previous))
    subprocess.run(cmd, check=True)
    if reference(output / 'SHA256SUMS') != expected:
        raise SystemExit('Unexpected CLI manifest for ' + trial)
    if {p.name for p in output.iterdir()} != set(expected) | {'SHA256SUMS'}:
        raise SystemExit('Unexpected generated files in ' + str(output))
    for leaf, digest in expected.items():
        h = hashlib.sha256()
        with (output / leaf).open('rb') as f:
            for data in iter(lambda: f.read(1 << 20), b''):
                h.update(data)
        if h.hexdigest() != digest:
            raise SystemExit('Digest mismatch for ' + str(output / leaf))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path, help='new output directory with at least 1 GiB free')
    parser.add_argument('--lib', type=Path, default=ROOT / 'engine/cli/build/install/gastronomica/lib')
    args = parser.parse_args()
    expected = reference(ROOT / 'wok/expected/inputs.sha256')
    args.output.mkdir(parents=True, exist_ok=False)
    for trial in ('centre', 'still', 'toss'):
        required = {trial + suffix: expected[trial + suffix]
                    for suffix in ('-actions.csv', '-parcels.csv', '.csv', '.f32')}
        initial = args.output / trial
        record(args.lib, initial, trial, required)
        record(args.lib, args.output / (trial + '-again'), trial, required, initial)
        print(trial + ' passed recording, action replay and independent SHA-256 checks', flush=True)


if __name__ == '__main__':
    main()
