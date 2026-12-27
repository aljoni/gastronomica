#!/bin/bash
# macOS 14+, Apple silicon. One sealed edit, 22 x 40 s plus 20 s credits.
set -euo pipefail
d="$(cd "$(dirname "$0")" && pwd)"
export STATES="$1" prod="$2"
export CACHE="$prod/build/metal" EDIT="$prod/build/edit.csv"
case "$STATES:$prod" in /*:/*) ;; *) exit 2;; esac
mkdir -p "$prod"/{segments,logs,build}
cd "$prod"
if [[ ! -e build/locked.sha256 ]]; then
    test ! -e segments/00
    (cd "$STATES" && shasum -a 256 -c SHA256SUMS)
    python3 -B "$d/edit.py" "$prod/build"
    bash "$d/build.sh"
    test "$(wc -l < "$EDIT")" -eq 54001
    shasum -a 256 build/*.csv build/*.f32 build/metal/{film,Scene.metal} > build/locked.sha256
fi
shasum -a 256 -c build/locked.sha256
for ((n=0; n<=22; n++)); do
    k=$(printf "%02d" "$n")
    start=$((2400*n))
    end=$((2400+start))
    if [[ $n == 22 ]]; then end=54000; fi
    (( n <= $3 )) || break
    if [[ -d "segments/$k" ]]; then
        (cd "segments/$k"; shasum -a 256 -c SHA256SUMS)
        continue
    fi
    free=$(df -k .|awk 'END{print $4}')
    # Reserve enough for the second copy at assembly and 50 GiB beyond it.
    test "$free" -gt 52428800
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
done
