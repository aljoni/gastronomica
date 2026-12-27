#!/bin/bash
# Feed the native frames to both encoders. Share just the pre-credit sequence.
set -euo pipefail
cd "$(dirname "$0")"
root="${1:?Absolute production directory}"
export CACHE="$root/build/metal" STATES="$root/states" EDIT="$root/build/edit.csv" SAMPLES=4
mkdir -p "$root/build" "$root/verification"
python3 edit.py "$root/build"
bash build.sh
render() {
    local p="$root/build/$1" log="$root/verification/$1"
    local common=(-map 0:v:0 -an -fps_mode passthrough -video_track_timescale 60000
        -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -movflags +write_colr)
    test ! -e "$p.mov" && test ! -e "$p.mp4" || exit 2
    SCORE="$4" "$CACHE/film" 3840 "$2" "$3" 1 2>"$log-metal.log" |
      ffmpeg -nostdin -hide_banner -n -xerror -stats_period 15 -f rawvideo -pix_fmt p210le \
       -s 3840x2160 -framerate 60 -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -i pipe:0 \
       "${common[@]}" -c:v prores_videotoolbox -profile:v hq -pix_fmt p210le "$p.mov" \
       "${common[@]}" -c:v h264_videotoolbox -profile:v high -level:v 5.2 -pix_fmt nv12 -coder cabac \
       -g 120 -bf 0 -b:v 96M -maxrate 135M -bufsize 170M "$p.mp4" 2>"$log-encode.log"
    for f in "$p.mov" "$p.mp4"; do
        test "$(ffprobe -v error -select_streams v:0 -show_entries stream=nb_frames -of csv=p=0 "$f")" = "$(($3-$2))"
    done
    tail -1 "$log-metal.log"
}
render body 0 6060 0
render Original 6060 6600 0
render Musical 6060 6600 1
