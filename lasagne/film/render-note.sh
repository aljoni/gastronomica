#!/bin/bash
# Only segment 13 crosses the graph. Same 4K60 configuration as picture.sh.
set -euo pipefail
export CACHE="$1/build/metal" EDIT="$2/build/edit.csv"
(cd "$1"; shasum -a 256 -c build/locked.sha256)
(cd "$2/build"; shasum -a 256 -c cue.sha256)
cd "$2"
test ! -e segments/13
k=13; start=31200; end=33600
    path=$(mktemp -d "segments/$k.taking.XXXXXX")
    common=(-map 0:v:0 -an -fps_mode passthrough -video_track_timescale 60000
        -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -movflags +write_colr)
    echo "$k $start $end $(date -u)"
    "$CACHE/film" 3840 "$start" "$end" 1 2>"$path/metal.log" |
      ffmpeg -nostdin -hide_banner -n -xerror -stats_period 15 -f rawvideo -pix_fmt p210le \
       -s 3840x2160 -framerate 60 -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -i pipe:0 \
       "${common[@]}" -c:v prores_videotoolbox -profile:v hq -pix_fmt p210le "$path/shot.mov" \
       "${common[@]}" -c:v h264_videotoolbox -profile:v high -level:v 5.2 -pix_fmt nv12 -coder cabac \
       -g 120 -bf 0 -b:v 96M -maxrate 135M -bufsize 170M "$path/shot.mp4" 2>"$path/encode.log"
    (
       cd "$path"
       for f in shot.mov shot.mp4; do
           test "$(ffprobe -v error -select_streams v -show_entries stream=avg_frame_rate,nb_frames -of csv=p=0 "$f")" = "60/1,$((end-start))"
       done
       tail -1 metal.log
       shasum -a 256 shot.mov shot.mp4 > SHA256SUMS
    )
    mv "$path" "segments/$k"
