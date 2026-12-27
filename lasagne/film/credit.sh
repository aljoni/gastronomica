#!/bin/bash
# Reuse the sealed Metal client, edit and cells. Video only. No music input.
# Usage: bash credit.sh /absolute/path/to/production/render
set -euo pipefail
cd "$1"
export CACHE="$PWD/build/metal" EDIT="$PWD/build/edit.csv"
shasum -a 256 -c build/locked.sha256
test -s segments/00/SHA256SUMS
if [[ -d scored-tail ]];then
    (cd scored-tail && shasum -a 256 -c SHA256SUMS)
    exit 0
fi
test "$(df -k . | awk 'END{print $4}')" -gt 52428800
mkdir -p ../diagnostics
stage=$(mktemp -d ../diagnostics/scored-tail.XXXXXX)
path=$(cd "$stage" && pwd)
export MUSIC_CREDITS="$path/credits.txt"
cat > "$MUSIC_CREDITS" <<'CREDITS'
Domenico Scarlatti · Sonatas in F minor, K.466 and B minor, K.87
Membeth · Digital harpsichord · CC0 1.0
Luigi Boccherini · Minuet, Op. 11 No. 5, G.275
Rafael Krux · CC0 1.0
CREDITS
# Deliberately match picture.sh. Both encoders see the original P210 stream.
common=(-map 0:v:0 -an -fps_mode passthrough -video_track_timescale 60000
    -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -movflags +write_colr)
"$CACHE/film" 3840 52800 54000 1 2>"$path/metal.log" |
  ffmpeg -nostdin -hide_banner -n -xerror -stats_period 15 -f rawvideo -pix_fmt p210le \
   -s 3840x2160 -framerate 60 -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -i pipe:0 \
   "${common[@]}" -c:v prores_videotoolbox -profile:v hq -pix_fmt p210le "$path/shot.mov" \
   "${common[@]}" -c:v h264_videotoolbox -profile:v high -level:v 5.2 -pix_fmt nv12 -coder cabac \
   -g 120 -bf 0 -b:v 96M -maxrate 135M -bufsize 170M "$path/shot.mp4" 2>"$path/encode.log"
python3 -B - "$path" <<'PY'
import json, subprocess as sp, sys
from pathlib import Path
out=Path(sys.argv[1])
if __debug__ is False:raise RuntimeError('Require Python assertions')
def media_info(f):
    args=['ffprobe','-v','error','-show_entries',
          'stream=codec_name,profile,level,width,height,pix_fmt,r_frame_rate,avg_frame_rate,time_base,duration_ts,color_range,color_space,color_primaries,color_transfer,nb_frames,extradata_hash',
          '-show_data_hash','sha256','-of','json',f]
    stream,=json.loads(sp.check_output(args))['streams']
    return stream
result={}
for ext in ('mov','mp4'):
    name='shot.'+ext
    path=out/name
    profile=media_info(path)
    base=media_info(Path('segments/00')/name)
    for k,v in base.items():
        if k not in ('duration_ts','nb_frames'):assert profile[k]==v,(name,k,v,profile[k])
    assert profile['nb_frames']=='1200' and profile['duration_ts']==1200000
    assert profile['time_base']=='1/60000' and profile['avg_frame_rate']=='60/1'
    assert (profile['width'],profile['height'])==(3840,2160)
    pts=sp.check_output(['ffprobe','-v','error','-show_entries','packet=pts','-of','csv=p=0',path])
    assert list(map(int,pts.split()))==list(range(0,1200000,1000))
    sp.run(['ffmpeg','-v','error','-xerror','-nostdin','-i',path,'-f','null','-'],check=True)
    profile.update(completeDecode=True,exactPTS=True,bodyCodecMatch=True)
    result[name]=profile
(out/'technical.json').write_text(json.dumps(result,indent=2)+'\n')
PY
ffmpeg -v error -xerror -nostdin -n -ss 10 -i "$path/shot.mp4" \
    -vf 'scale=3840:2160:in_color_matrix=bt709:in_range=tv:out_range=pc,format=rgb24' -frames:v 1 "$path/credits.png" \
    -vf 'scale=1440:810:flags=lanczos:in_color_matrix=bt709:in_range=tv:out_range=pc,format=rgb24' -frames:v 1 "$path/preview.png"
(cd "$path" && shasum -a 256 shot.mov shot.mp4 credits.txt technical.json credits.png preview.png > SHA256SUMS)
test ! -e scored-tail
mv "$path" scored-tail
(cd scored-tail && shasum -a 256 -c SHA256SUMS)
