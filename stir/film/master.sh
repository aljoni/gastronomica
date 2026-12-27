#!/bin/bash
# Native P210 picture feeds BOTH encoders in the same pass. Never transcode a preview.
set -euo pipefail
cd "$(dirname "$0")"
out="$1"
logs="$2"
mkdir -p "$out" "$logs"
for food in "${@:3}"; do
  case "$food" in
    mince) title="Breaking Apart"; base=Breaking-Apart;;
    egg) title="The Art of Scrambling"; base=The-Art-of-Scrambling;;
    *) exit 2;;
  esac
  frames=$(awk 'END{print NR-1}' "edit-$food.csv")
  test "$frames" -eq 5160
  master="$out/$base-4K60-Master.mov"
  video="$out/$base-4K60.mp4"
  for f in "$master" "$video" "$master.temp.mov" "$video.temp.mp4";do test ! -e "$f";done
  common=(-map 0:v:0 -map 1:a:0 -fps_mode passthrough -video_track_timescale 60000
    -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709
    -metadata title="Gastronomica — $title" -metadata artist="Alex Nicholson"
    -metadata comment="Virtual experiment. Unvalidated models. No food safety assessment. Substantial AI assistance from ChatGPT and OpenAI Codex.")
  date -u
  SAMPLES=4 cache/film 3840 0 "$frames" 1 "$food" 2>"$logs/$food-metal.log" |
   ffmpeg -nostdin -hide_banner -n -xerror -stats_period 20 -f rawvideo -pix_fmt p210le -s 3840x2160 -framerate 60 \
    -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -i pipe:0 -i "sound/$food.wav" \
    "${common[@]}" -c:v prores_videotoolbox -profile:v hq -pix_fmt p210le -c:a pcm_s24le -movflags +write_colr "$master.temp.mov" \
    "${common[@]}" -c:v h264_videotoolbox -profile:v high -level:v 5.2 -pix_fmt nv12 -coder cabac -g 120 -b:v 96M -maxrate 135M -bufsize 170M \
      -c:a aac -b:a 320k -ar 48000 -ac 2 -movflags +faststart+write_colr "$video.temp.mp4" 2>"$logs/$food-encode.log"
  for f in "$master.temp.mov" "$video.temp.mp4"; do
    test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$f")" = "$frames"
  done
  mv "$master.temp.mov" "$master"
  mv "$video.temp.mp4" "$video"
  echo "$base rendered"
  date -u
done
