#!/bin/bash
set -euo pipefail
out="${1:?path to folder containing the verified master}"
name=Gastronomica-Cinematic-4K60
src="$out/$name-Master.mov"
test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$src")" = 12288
test ! -e "$out/$name.mp4"
stamp(){ date -u +"%Y-%m-%dT%H:%M:%SZ"; }
stamp
ffmpeg -hide_banner -loglevel info -nostdin -xerror -y -stats_period 10 -hwaccel videotoolbox -i "$src" \
   -map 0:v:0 -map 0:a:0 -fps_mode passthrough -pix_fmt nv12 -c:v h264_videotoolbox \
   -profile:v high -level:v 5.2 -coder cabac -b:v 96M -maxrate 135M -bufsize 170M -g 120 \
   -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -video_track_timescale 60000 \
   -c:a aac -b:a 320k -ar 48000 -ac 2 -movflags +faststart+write_colr "$out/encoding.mp4"
test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$out/encoding.mp4")" = 12288
mv "$out/encoding.mp4" "$out/$name.mp4"
stamp
ls -l "$out/$name.mp4"
