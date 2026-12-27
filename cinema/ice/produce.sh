#!/bin/bash
# Require an empty target, a checked original chapter cache, new credit reel and stereo mix.
set -euo pipefail
cd "$(dirname "$0")"
base=Fire-and-Ice-Musical-4K60
out="$1"
chapters="$2/.native-shots"
test -d "$out"
test -f "$chapters/join.ffconcat"; test -f credits.mov; test -f mix.wav
master="$out/$base-Master.mov"
delivery="$out/$base.mp4"
for p in "$master" "$delivery" "$out/.assemble.mov" "$out/.encode.mp4"; do test ! -e "$p"; done
export chapters
python3 -B - <<'PY'
from pathlib import Path
from os import environ
import subprocess,shlex
root=Path(environ['chapters'])
ls=(root/'join.ffconcat').read_text().splitlines()
assert ls[0]=='ffconcat version 1.0' and len(ls)==8
parts=[(root/shlex.split(l)[1]).resolve() for l in ls[1:-1]]+[Path('credits.mov').resolve()]
with open('assemble.ffconcat','w') as f:
 print(ls[0],file=f)
 for p,expected in zip(parts,[1410,1110,900,1110,900,1290,480]):
  assert p.is_file() and "'" not in str(p)
  count=int(subprocess.check_output(['ffprobe','-v','error','-select_streams','v:0','-show_entries','stream=nb_frames','-of','csv=p=0',p]))
  assert count==expected
  print(f"file '{p}'",file=f)
PY
date -u
ffmpeg -nostdin -n -loglevel error -xerror -f concat -safe 0 -i assemble.ffconcat -i mix.wav \
 -map 0:v:0 -map 1:a:0 -map_metadata -1 -map_chapters -1 -c:v copy -c:a pcm_s24le \
 -video_track_timescale 60000 -metadata title="Gastronomica — Fire and Ice | Musical Edition" \
 -metadata artist="Alex Nicholson" -metadata composer="Frédéric Chopin" \
 -metadata comment="Prelude in E minor, Op. 28, No. 4 · Jeannette Fang, piano · Musopen · CC0 1.0 Universal. Developed and produced with AI assistance. Experimental simulation. No food safety assessment." \
 -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -movflags +write_colr "$out/.assemble.mov"
test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$out/.assemble.mov")" = 7200
mv "$out/.assemble.mov" "$master"
echo "Master assembled"
date -u
ffmpeg -hide_banner -nostdin -n -xerror -stats_period 15 -hwaccel videotoolbox -i "$master" \
 -map 0:v:0 -map 0:a:0 -fps_mode passthrough -pix_fmt nv12 -c:v h264_videotoolbox \
 -profile:v high -level:v 5.2 -coder cabac -b:v 96M -maxrate 135M -bufsize 170M -g 120 \
 -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -video_track_timescale 60000 \
 -c:a aac -b:a 320k -ar 48000 -ac 2 -movflags +faststart+write_colr "$out/.encode.mp4"
test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$out/.encode.mp4")" = 7200
mv "$out/.encode.mp4" "$delivery"
date -u
echo 'Master and delivery complete'
