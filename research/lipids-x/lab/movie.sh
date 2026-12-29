#!/bin/sh
# Usage: sh movie.sh class-directory new-film.mp4
set -eu
test ! -e "$2"
test "$#" = 2 || test "$#" = 4
d=$1;film=$2;fps=${4:-24}
case "$fps" in ''|0*|*[!0-9]*) exit 1;; esac
shift 2
# POSIX sh cannot detect a failed producer in a pipe. Verify complete decoded output.
java -Xmx512m -Djava.awt.headless=true -cp "$d" org.gastronomica.research.Capture movie "$@" |
ffmpeg -hide_banner -loglevel error -nostdin -n -f rawvideo -pixel_format bgr24 -video_size 3840x2160 -framerate "$fps" -i - -an \
 -vf "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p" -threads 5 -c:v libx264 -x264-params colorprim=bt709:transfer=iec61966-2-1:colormatrix=bt709 -preset veryfast -crf 14 \
 -color_primaries bt709 -colorspace bt709 -color_trc iec61966-2-1 -movflags +faststart "$film"
test "$(ffprobe -v error -count_frames -select_streams v -show_entries stream=nb_read_frames -of csv=p=0 "$film")" = "$((18*fps))"
