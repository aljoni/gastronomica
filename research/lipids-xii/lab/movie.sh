#!/bin/bash
# Usage: bash movie.sh classes record.gtape Shape.mcam 60 new.mp4
set -euo pipefail
test $# = 5 && test ! -e "$5" || exit 2
[[ "$4" =~ ^[1-9][0-9]*$ ]] || exit 2
total=$(awk -v fps="$4" 'NF && !/^#/ {s=$1} END {print int(s*fps+.5)}' "$3")
java -Xmx1g -Djava.awt.headless=true -cp "$1" org.gastronomica.research.MaterialPlate "$2" "$3" 3840 "$4" - |
ffmpeg -hide_banner -loglevel error -nostdin -n -f rawvideo -pixel_format bgr24 -video_size 3840x2160 -framerate "$4" -i - -an \
 -vf "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p" -threads 5 -c:v libx264 -x264-params colorprim=bt709:transfer=iec61966-2-1:colormatrix=bt709 -preset veryfast -crf 14 \
 -color_primaries bt709 -colorspace bt709 -color_trc iec61966-2-1 -movflags +faststart "$5"
test "$(ffprobe -v error -count_frames -select_streams v -show_entries stream=nb_read_frames -of csv=p=0 "$5")" = "$total"
echo "Verified $total frames"
