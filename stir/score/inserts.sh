#!/bin/bash
set -euo pipefail
cd "$1"
out="$2"
food="$3"
mkdir -p "$out"
# Only additional frames are rendered. Original packets come from the 86 s master.
ids=$(awk -F, '$26==-1 {printf "%s%d",(k++?",":""),$1}' "edit-$food.csv")
num=$(awk -F, '$26==-1 {k++}END{print k}' "edit-$food.csv")
test "$num" -ge 1
test ! -e "$out/inserts.mov"
SAMPLES=4 cache/film 3840 "$ids" 0 1 "$food" 2>"$out/inserts.log" |
 ffmpeg -nostdin -n -loglevel error -xerror -f rawvideo -s 3840x2160 -framerate 60 -pix_fmt p210le \
 -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -i pipe:0 -an \
 -c:v prores_videotoolbox -profile:v hq -pix_fmt p210le -color_range tv -colorspace bt709 \
 -color_primaries bt709 -color_trc bt709 -video_track_timescale 60000 "$out/drawing.mov"
test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$out/drawing.mov")" = "$num"
mv "$out/drawing.mov" "$out/inserts.mov"
echo "New frames $food $num"
