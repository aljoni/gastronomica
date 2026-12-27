#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
root=$1
export CACHE="$root/build/covers" STATES="$root/states" EDIT="$root/build/posters.csv" SAMPLES=4
python3 posters.py "$root/build"
bash build.sh
for kind in Original Musical;do
    if [[ "$kind" == Musical ]];then export SCORE=1;index=3;else export SCORE=0;index=2;fi
    file="$root/deliverables/$kind/Thumbnail-$kind.jpg"
    "$CACHE/film" 3840 "$index" "$((index+1))" 1 |
      ffmpeg -v error -xerror -n -f rawvideo -pix_fmt p210le -s 3840x2160 -framerate 60 -i - \
      -vf "scale=2560:1440:in_color_matrix=bt709:out_color_matrix=bt601:in_range=tv:out_range=pc:flags=lanczos,format=yuvj444p" \
      -q:v 2 -frames:v 1 -update 1 "$file"
    test "$(stat -f %z "$file")" -lt 2000000
done
