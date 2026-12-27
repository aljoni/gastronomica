#!/bin/bash
# A separate scientific caption revision. The original cut remains read-only.
# Usage: bash rolling-note.sh RENDER NEW_RENDER REFERENCE
# Reuse unchanged sealed segments with relative symlinks. Keep both folders together.
set -euo pipefail
r=$1
candidate=$2
preview="$candidate/build"
export STATES=$3
d="$(cd "$(dirname "$0")" && pwd)"
[[ $r = /* && $preview = /* ]]
(cd "$r"; shasum -a 256 -c build/locked.sha256)
mkdir "$candidate"
mkdir "$preview" "$candidate/segments" "$candidate/original" "$candidate/musical"
test -s "$r/segments/22/SHA256SUMS"
export CACHE="$r/build/metal" EDIT="$preview/edit.csv"
python3 -B - "$r/build" "$preview" <<'PY'
import hashlib, sys, shutil
from pathlib import Path
src,dst=map(Path,sys.argv[1:])
for item in src.iterdir():
    if item.suffix in ('.csv','.f32') or item.name=='inputs.sha256':
        shutil.copyfile(item,dst/item.name)
for group in list((src.parent/'segments').iterdir())+[src.parent/'scored-tail',
        src.parent/'original/Kitchen.wav',src.parent/'musical/Scored.wav']:
    if group.parent.name=='segments' and (not group.name.isdigit() or group.name=='13'):continue
    # A music-free build has no recorded score or alternate title card.
    if group.name in ('scored-tail','Scored.wav') and not group.exists():continue
    link=dst.parent/group.relative_to(src.parent)
    import os
    link.symlink_to(os.path.relpath(group,link.parent))
edit=(src/'edit.csv').read_bytes()
if hashlib.sha256(edit).hexdigest()!='d38806ec4304c1445136e5dc2ce78bc1762ffbd01adc6ebac373942a1a3a78b6':
    raise SystemExit('Unexpected source edit')
lines=edit.decode().splitlines(keepends=True)
for i in range(31560,32460):
    fields=lines[i+1].split(',')
    if fields[1]!='roll' or fields[29]!='roll' or len(fields)!=63:raise ValueError(i)
    fields[30:34]=['RELAXATION BETWEEN PASSES','A single time scale falls short',
                   'Single-mode model    ·    Dimensionless measures',
                   'This model misses the measured shear response. The roller gaps are imposed.']
    lines[i+1]=','.join(fields)
(dst/'edit.csv').write_text(''.join(lines),encoding='utf-8')
PY

python3 -B "$d/audit.py" > "$candidate/audit.txt"
"$CACHE/film" 3840 32010 32011 1 2>"$candidate/proof.log" |
    ffmpeg -v error -nostdin -xerror -n -f rawvideo -pix_fmt p210le -s 3840x2160 -framerate 60 -i pipe:0 -frames:v 1 -vf scale=1280:720 "$candidate/proof.png"
(cd "$preview"; shasum -a 256 *.csv *.f32 > cue.sha256)
