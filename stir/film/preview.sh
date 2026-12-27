#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
out="$1"
mkdir -p "$out"
for food in mince egg; do
  fn="$out/$food"
  # Shot midpoints, frame numbers from shots CSV. Each input is rendered on the GPU.
  ids=$(awk -F, 'NR>1{printf "%s%d", (NR==2?"":","),($2+$3)/2}' "shots-$food.csv")
  cache/film 1280 "$ids" 0 1 "$food" 2>"$fn-stills.log" |
   ffmpeg -n -v error -f rawvideo -pix_fmt p210le -s 1280x720 -color_range tv -colorspace bt709 -i - -filter_complex "scale=640:360,tile=3x5:margin=4:padding=4" -frames:v 1 -q:v 2 "$fn-contact.jpg"
done
for food in mince egg; do
  fn="$out/$food"
  frames=$(awk 'END{print NR-1}' "edit-$food.csv")
  cache/film 960 0 "$frames" 4 "$food" 2>"$fn-preview.log" |
    ffmpeg -n -v error -f rawvideo -pix_fmt p210le -s 960x540 -framerate 15 -color_range tv -colorspace bt709 -i - -i "sound/$food.wav" -pix_fmt yuv420p -c:v libx264 -preset veryfast -crf 17 -c:a aac -b:a 256k -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -movflags +faststart "$fn-preview.mp4"
done
