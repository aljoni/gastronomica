#!/bin/bash
# Optional offline renderer. FFmpeg is used only by this script.
# LAB_BAKING=1 selects the continuous oven, baking and cooling experiment.
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || "$1" != *.mp4 || ( $# -eq 2 && "$2" != --preview ) ]]; then
    echo 'Usage: ./tools/movie.sh OUTPUT.mp4 [--preview]' >&2
    echo 'Optional mode: LAB_BAKING=1, LAB_STRIP=1 or LAB_MEDIUM=1.' >&2
    exit 2
fi
out="$1"
if [[ "$out" != /* ]]; then out="$PWD/$out"; fi
if [[ -e "$out" || ! -d "$(dirname "$out")" ]]; then
    echo 'Choose a new MP4 path in an existing directory.' >&2
    exit 1
fi
cd "$(dirname "${BASH_SOURCE[0]}")/.."
source ./build.sh
select_jdk
command -v ffmpeg >/dev/null || { echo 'Install FFmpeg with libx264 and AAC first.' >&2; exit 1; }
width=1440 height=900 fps=30
if [[ "${2:-}" == --preview ]]; then width=640 height=400 fps=12; fi
tmp="$(mktemp -d "${TMPDIR:-/tmp}/lab-movie.XXXXXXXX")"
tmp="$(cd "$tmp" && pwd)"
trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$tmp/classes" "$tmp/cache"
"$JAVA_HOME/bin/javac" --release 21 -encoding UTF-8 -cp "lib/$CORE" -d "$tmp/classes" Engine/*.java
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path "$tmp/cache" \
    Sources/{LabBridge,StripView,Geometry,Renderer,FryingAudio}.swift Tests/DemoMovie.swift -o "$tmp/movie"
"$tmp/movie" "$JAVA_HOME/bin/java" "$tmp/classes:lib/$CORE" "$tmp/mix.f32le" "$width" "$height" "$fps" |
    ffmpeg -hide_banner -loglevel error -f rawvideo -pix_fmt bgra -s:v "${width}x${height}" \
        -framerate "$fps" -i pipe:0 -an -vf 'scale=out_color_matrix=bt709:out_range=tv,format=yuv420p' \
        -c:v libx264 -preset veryfast -crf 16 -colorspace bt709 -color_primaries bt709 \
        -color_trc bt709 "$tmp/picture.mp4"
ffmpeg -hide_banner -loglevel error -n -i "$tmp/picture.mp4" -f f32le -ar 48000 -ac 2 \
    -i "$tmp/mix.f32le" -c:v copy -c:a aac -b:a 192k -movflags +faststart "$out"
echo "Wrote $out"
