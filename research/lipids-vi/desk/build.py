"""Make a self-contained, read-only Lipids VI HTML inspector from a recorded history."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import sys
import zlib

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent)]
from lab import regular
from validate_view import validate


def build(record, target):
    raw = regular(record, 48 * 1024**2)
    study = json.loads(raw)
    validate(study)
    expected = next(line.split()[0] for line in
                    (HERE.parent / 'reference.sha256').read_text(encoding='utf-8').splitlines()
                    if line.endswith('  Main/view.json'))
    digest = hashlib.sha256(raw).hexdigest()
    status = ('Record matches the Lipids VI reference.' if digest == expected else
              'Local record differs from the Lipids VI reference. Check its inputs and runtime.')
    page = (HERE / 'page.html').read_text(encoding='utf-8')
    logic = '\n' + '\n'.join((HERE / f).read_text(encoding='utf-8') for f in ('branches.js', 'desk.js'))
    code_hash = base64.b64encode(hashlib.sha256(logic.encode()).digest()).decode()
    page = page.replace('@@SCRIPT@@', code_hash).replace('@@LOGIC@@', logic)
    page = page.replace('@@SHA256@@', digest).replace('@@STATUS@@', status)
    payload = base64.b64encode(zlib.compress(raw, level=6)).decode('ascii')
    with target.open('xb') as stream:
        stream.write(page.replace('@@RECORD@@', payload).encode('utf-8'))
    print(status, digest)
    return study['cases'][0]['frames']


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('record', type=Path)
    cli.add_argument('html', type=Path)
    args = cli.parse_args()
    build(args.record, args.html)
