#!/bin/bash
# Non-destructive review graphics directly from uncompressed 4K samples.
set -euo pipefail
: "${CACHE:?Set the renderer cache}"
: "${EDIT:?Set the absolute edit.csv path}"
DIR=$(dirname "$EDIT")
OUT=$1
mkdir "$OUT"
read -r all hero < <(python3 - "$DIR/shots.csv" <<'PY'
import csv,sys
with open(sys.argv[1]) as f:
    frames={r['shot']:str((int(r['firstFrame'])+int(r['endExclusive']))//2) for r in csv.DictReader(f)}
selection='opening table vegetables press simmer butter flour gel eggWell rollFirst explode drying inner migration last outcome'.split()
print(','.join(frames.values()),','.join(frames[k] for k in selection))
PY
)
function sheet {
    "$CACHE/film" 3840 "$1" 0 1 | ffmpeg -v error -xerror -nostdin -n -f rawvideo -pix_fmt p210le -s 3840x2160 -framerate 60 -i pipe:0 \
        -vf "scale=$2:flags=lanczos:in_color_matrix=bt709:in_range=tv:out_range=pc,format=rgb24,tile=$3:padding=8:margin=8:color=0x1f1b19" \
        -fps_mode passthrough "$4"
}
sheet "$all" 800:450 4x3 "$OUT/board-%02d.png"
sheet "$hero" 800:450 4x4 "$OUT/contact.png"
EDIT="$DIR/thumbnail.csv" "$CACHE/film" 3840 0 1 1 | ffmpeg -v error -xerror -nostdin -n -f rawvideo -pix_fmt p210le -s 3840x2160 -framerate 60 -i pipe:0 \
    -vf 'scale=3840:2160:in_color_matrix=bt709:in_range=tv:out_range=pc,format=rgb24' -frames:v 1 "$OUT/thumbnail.png" \
    -vf 'scale=1920:1080:flags=lanczos:in_color_matrix=bt709:out_color_matrix=bt601:in_range=tv:out_range=pc,format=yuvj444p' -q:v 2 -frames:v 1 "$OUT/thumbnail.jpg"
(cd "$OUT" && shasum -a 256 *.png *.jpg > SHA256SUMS)
