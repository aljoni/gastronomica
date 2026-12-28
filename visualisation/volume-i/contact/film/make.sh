#!/usr/bin/env bash
# Run from this directory. Choose a new .mov file and a private build directory.
set -eu -o pipefail
out="${1:?output MOV path}"
work="${2:?build directory}"
python="${PYTHON:-python3}"
if [[ -e "$out" || "$out" != *.mov || -e "$work/work.mov" || -e "$work/render" ]]; then
    echo "Use a new .mov destination and unused build directory." >&2
    exit 2
fi
mkdir -p "$work"
export TMPDIR="$(cd "$work" && pwd)"
"${CXX:-c++}" -std=c++17 -O3 -fno-math-errno -Wall -Wextra orbit.cpp -o "$work/render"
"$python" -IB orbit.py "$work/render" |
    ffmpeg -nostdin -v warning -n -f rawvideo -pixel_format rgb48le \
        -video_size 3840x2160 -framerate 24 -i pipe:0 \
        -filter_threads 1 -vf 'scale=in_range=full:out_range=limited:out_color_matrix=bt709:flags=accurate_rnd+full_chroma_int+lanczos,format=yuv422p10le,setparams=range=limited:color_primaries=bt709:color_trc=bt709:colorspace=bt709' \
        -an -map_metadata -1 -c:v prores_ks -profile:v hq -threads 2 \
        -color_primaries bt709 -color_trc bt709 -colorspace bt709 -color_range tv \
        -movflags +write_colr "$work/work.mov"
frames="$(ffprobe -v error -select_streams v:0 -show_entries stream=nb_frames -of csv=p=0 "$work/work.mov")"
[[ "$frames" = 456 ]] || { echo "Incomplete sequence" >&2; exit 1; }
mv -n "$work/work.mov" "$out"
