"""Make offline, source-reproducible reading copies. Build only from trusted research outputs."""
from pathlib import Path
import argparse
import hashlib
import zipfile

REPO = Path(__file__).resolve().parents[1]
SCOPE = ('LICENSE', 'NOTICE', 'THIRD_PARTY.md')
STUDIES = {
    'I': ['I-Butter'],
    'II': ['II-Inspector', 'II-Film'],
    'III': ['III-Inspector', 'III-Outlet'],
    'IV': ['IV-Inspector', 'IV-Receiver'],
    'V': ['V-Inspector'],
    'VI': ['VI-Inspector'],
}
DRYING = ('drying', 'contraction', 'contact')
LAB = [
    'engine/core/src/main/java/org/gastronomica/SharedPores.java',
    'engine/core/src/main/java/org/gastronomica/AffineSupport.java',
    'research/lipids-v/Coupled.java', 'research/lipids-v/RunV.java',
    'research/lipids-vi/AffineBed.java', 'research/lipids-vi/SeriesVI.java',
    'research/lipids-vi/ForkVI.java', 'research/lipids-vi/reference.sha256',
    'research/lipids-vi/validate_view.py',
] + ['research/lipids-vi/desk/' + name for name in (
    'branches.js', 'build.py', 'desk.js', 'install_lab.py', 'lab.py', 'page.html', 'Workspace.md'
)]
HEADER = """Gastronomica · Computational research

Conceived and directed by Alex Nicholson. Developed with AI assistance from
OpenAI Codex and ChatGPT. Keep LICENSE, NOTICE and THIRD_PARTY.md together.
The original source code is licensed under Apache 2.0. No additional rights
in cited works or third-party material are implied.

These are model predictions and conditional benchmarks. They do not establish
independent physical validation or food safety. Read the model assumptions,
input limits and negative findings before interpreting a visual pattern.

"""
LIPIDS = 'https://github.com/aljoni/gastronomica/tree/research/lipids-vi/research'
CONTACT = 'https://github.com/aljoni/gastronomica/tree/research/dehydration-contact'
OPEN = """Extract the archive. Open the HTML file(s) directly in a recent browser with
JavaScript enabled. The calculations are recorded. Scrubbing, field changes
and exports do not run the solver. Use a browser with DecompressionStream
and Web Crypto for compressed records and saved-branch inspection.

"""
GENERATE = """This archive supplies the source of the Lipids VI Branch Lab subset.
No precompiled binaries or runtimes are included. Unpack it, install Python
3.9+ and a JDK 21 with java and javac on PATH. From the extracted root run

python3 -IB research/lipids-vi/desk/install_lab.py --generate MyLab
python3 -IB MyLab/lab.py --open

Choose a new folder for MyLab. On Windows use py -3 in place of python3.
The calculator serves only on this computer. Stop it with Control-C.
Read research/lipids-vi/desk/Workspace.md for the scope and controls.
The complete source and the full study are available at
"""


def sha(data):
    return hashlib.sha256(data).hexdigest()


def manifest(entries):
    return ''.join(f'{sha(data)}  {name}\n' for name, data in sorted(entries.items())).encode()


def read(folder, name):
    path = folder / name
    if path.is_symlink() or not path.resolve(strict=True).is_relative_to(folder.resolve()):
        raise ValueError(name)
    return path.read_bytes()


def archive(path, entries, text, notices=REPO):
    entries.update({name: read(notices, name) for name in SCOPE})
    entries['OPEN.txt'] = (HEADER + text + '\n').encode()
    entries['SHA256SUMS'] = manifest(entries)
    with zipfile.ZipFile(path, 'x') as package:
        for name, data in sorted(entries.items()):
            item = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
            item.create_system = 3
            item.external_attr = 0o100644 << 16
            package.writestr(item, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
    with zipfile.ZipFile(path) as package:
        if sorted(package.namelist()) != sorted(entries) or any(
                package.read(name) != data for name, data in entries.items()):
            raise ValueError('Archive mismatch')
    print(sha(path.read_bytes()), path.name, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path)
    parser.add_argument('--pages', type=Path, help='Complete output of build-inspectors.py')
    parser.add_argument('--drying', type=Path, help='Three HTML files from dehydration-contact')
    parser.add_argument('--drying-source', type=Path, help='Matching checkout for its notices')
    args = parser.parse_args()
    out = args.output
    if bool(args.drying) != bool(args.drying_source):
        parser.error('Give both the drying pages and their matching source')
    out.mkdir()
    if args.pages:
        files = {n+'.html': read(args.pages, n+'.html') for names in STUDIES.values() for n in names}
        if sorted(read(args.pages, 'SHA256SUMS').splitlines()) != sorted(manifest(files).splitlines()):
            raise ValueError('Expected the complete verified set of pages')
        for stage, names in STUDIES.items():
            label = 'The V display heading was updated. The embedded history is unchanged.\n' if stage == 'V' else ''
            if stage == 'VI':
                label = 'For a new calculation use the separate Branch Lab source kit.\n'
            folder = 'lipids' if stage == 'I' else 'lipids-' + stage.lower()
            archive(out / f'Lipids-{stage}.zip', {n+'.html': files[n+'.html'] for n in names},
                    OPEN + label + LIPIDS + '/' + folder)
    archive(out / 'Branch-Lab-Source.zip', {n: read(REPO, n) for n in LAB}, GENERATE + LIPIDS + '/lipids-vi')
    if args.drying:
        archive(out / 'Drying-and-contact.zip', {n+'.html': read(args.drying, n+'.html') for n in DRYING},
                OPEN + CONTACT, args.drying_source)
    with (out / 'SHA256SUMS').open('xb') as stream:
        for f in sorted(out.glob('*.zip')):
            stream.write(manifest({f.name: f.read_bytes()}))


if __name__ == '__main__':
    main()
