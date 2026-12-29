#!/bin/bash
# Usage: bash lab/movie.sh classes recordings shots new.mp4
# Each recording directory contains e.g. Island.gisland. Each shot directory contains Island.mshot.
set -euo pipefail
test $# = 4 && test ! -e "$4" || exit 2
(
 for item in Island Gate Turn Again; do
    java -Xmx1g -Djava.awt.headless=true -cp "$1" org.gastronomica.research.IslandPlate "$2/$item.gisland" "$3/$item.mshot" 3840 60 -
 done
) | ffmpeg -nostdin -n -hide_banner -loglevel error -f rawvideo -pixel_format bgr24 -video_size 3840x2160 -framerate 60 -i - -an \
 -vf "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p" -threads 6 -c:v libx264 -x264-params colorprim=bt709:transfer=iec61966-2-1:colormatrix=bt709 -preset veryfast -crf 13 \
 -color_primaries bt709 -color_trc iec61966-2-1 -colorspace bt709 -movflags +faststart "$4"
total=0
for item in Island Gate Turn Again;do
 frames=$(awk 'NF && !/^#/ {s=$1} END {print int(s*60+.5)}' "$3/$item.mshot")
 total=$((total+frames))
done
test "$(ffprobe -v error -count_frames -select_streams v -show_entries stream=nb_read_frames -of csv=p=0 "$4")" = "$total"
echo "Verified $total frames"
