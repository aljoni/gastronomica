#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/studio"
test ! -e ../credits.mov
SAMPLES=4 cache/film 3840 6720 7200 1 |
  ffmpeg -nostdin -n -loglevel warning -f rawvideo -pix_fmt p210le -s 3840x2160 -framerate 60 \
    -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -i pipe:0 \
    -an -c:v prores_videotoolbox -profile:v hq -pix_fmt p210le -color_range tv \
    -colorspace bt709 -color_primaries bt709 -color_trc bt709 -video_track_timescale 60000 ../credits.mov
test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 ../credits.mov)" = 480
