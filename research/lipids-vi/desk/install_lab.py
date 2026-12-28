"""Build a local calculator from the trusted checkout, never from a study's binaries."""
import argparse
import gzip
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
VI = HERE.parent
REPO = VI.parents[1]
sys.path.insert(0, str(HERE))
from build import build
from lab import MIB, calculate, inventory, java, java_tool, regular, require_local


def compile_solver(dest):
    core = REPO / 'engine/core/src/main/java/org/gastronomica'
    v = VI.parent / 'lipids-v'
    sources = [core/'SharedPores.java', core/'AffineSupport.java', v/'Coupled.java',
               v/'RunV.java', VI/'AffineBed.java', VI/'SeriesVI.java', VI/'ForkVI.java']
    if os.pathsep in str(dest):
        raise ValueError('Choose a location without a Java classpath separator')
    (dest / 'Classes').mkdir()
    subprocess.run([java_tool('javac'), '-encoding', 'UTF-8', '-Xlint:all', '-Werror',
                    '--release', '21', '-proc:none', '-classpath', 'Classes', '-d', 'Classes',
                    *map(str, sources)], check=True, cwd=dest, timeout=120)


def compare(source, parent, record):
    # Read only the 75 regular data files by fixed names. Never load supplied executable code.
    for folder in [source, source/'Main', source/'Parent']:
        require_local(folder, directory=True)
    if regular(source/'Main/view.json', 48*MIB) != regular(record, 48*MIB):
        raise ValueError('Study record differs from this local calculation')
    for s in range(0, 10801, 300):
        folder = source/'Parent'/str(s)
        require_local(folder, directory=True)
        for name, limit in [('carrier.bin', 100_000), ('affine.vi', 512)]:
            if regular(folder/name, limit) != regular(parent/str(s)/name, limit):
                raise ValueError(f'Different build or generation at {s} s. Inspect the discrepancy.')


def install(study, dest):
    dest.mkdir(mode=0o700)
    compile_solver(dest)
    java(dest, ['ForkVI', 'prepare', 'Parent'], subprocess.DEVNULL)
    with TemporaryDirectory(dir=dest) as temp:
        main = Path(temp) / 'Main'
        java(dest, ['SeriesVI', 'series', str(main)], subprocess.DEVNULL)
        record = main / 'view.json'
        if study:
            compare(study, dest/'Parent', record)
            print('Matched the supplied view and all 37 checkpoint pairs.')
        origin = build(record, dest/'Inspector.html')
    calculate(dest, origin, 0, 100)
    with (dest/'moving.json.gz').open('xb') as stream:
        stream.write(gzip.compress(json.dumps(origin, separators=(',', ':')).encode(), mtime=0))
    for name in ('LICENSE', 'NOTICE', 'THIRD_PARTY.md'):
        shutil.copyfile(REPO/name, dest/name)
    with (dest/'inventory.json').open('x', encoding='utf-8') as stream:
        json.dump(inventory(dest), stream, indent=2, sort_keys=True)
    # Only a kit whose control succeeded receives a launcher.
    shutil.copyfile(HERE/'lab.py', dest/'lab.py')
    print('Moving control matched all 37 frames. Open Inspector.html or run lab.py with --open.')


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--generate', action='store_true', help='Generate directly from source without an existing study')
    cli.add_argument('study', nargs='?', type=Path, help='Output folder of the full numerical recipe')
    cli.add_argument('destination', type=Path, help='New directory under an existing trusted parent')
    args = cli.parse_args()
    if args.generate == (args.study is not None):
        cli.error('Provide either a study directory or --generate')
    install(args.study.absolute() if args.study else None, args.destination.absolute())
