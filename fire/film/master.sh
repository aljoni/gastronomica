#!/bin/bash
# Usage: LAB=/.../labs/macos bash master.sh /destination
# Interruptible at chapter boundaries. Only reuse chunks if their audit record matches.
set -euo pipefail
cd "$(dirname "$0")"
: "${LAB:?point LAB at the macOS Lab 0.5.0 sources}"
out="${1:?choose an existing directory with 100 GB available}"
test -d "$out"; test "$(wc -l <edit.csv)" -eq 7201; test -x cache/film; test -f sound/mix.wav
dest="$out/Fire-and-Ice-4K60-Master.mov"
test ! -e "$dest"
tmp="$out/.native-shots"
mkdir -p "$tmp"
sha=$(shasum -a 256 edit.csv Camera.swift Finish.metal Titles.swift build.sh Reading.swift adapt.py states/{control,split}.{csv,f32} sound/mix.wav cache/Ice.metal "$LAB/Shaders/Kitchen.metal" "$LAB"/Sources/{LabBridge,StripView,Geometry,Renderer}.swift | cut -c1-64 | shasum -a 256 | cut -c1-64)
stamp(){ date -u +"%Y-%m-%dT%H:%M:%SZ"; }
stamp
echo "Timeline, render and state digest $sha"
echo "ffconcat version 1.0" > "$tmp/join.ffconcat"
start=0
for end in 1410 2520 3420 4530 5430 6720 7200; do
    part="$tmp/$sha-$start.mov"
    if test ! -e "$part"; then
        stamp
        echo "Native frames [$start, $end)"
        SAMPLES=4 cache/film 3840 "$start" "$end" 1 |
          ffmpeg -nostdin -y -loglevel warning -f rawvideo -pix_fmt p210le -s 3840x2160 -framerate 60 \
           -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -i pipe:0 \
           -an -c:v prores_videotoolbox -profile:v hq -pix_fmt p210le -color_range tv \
           -colorspace bt709 -color_primaries bt709 -color_trc bt709 -video_track_timescale 60000 "$tmp/work.mov"
        test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$tmp/work.mov")" = "$((end-start))"
        mv "$tmp/work.mov" "$part"
    fi
    test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$part")" = "$((end-start))"
    echo "file '$sha-$start.mov'" >> "$tmp/join.ffconcat"
    start=$end
done
stamp
echo 'Joining intra-only chapters without re-encoding'
ffmpeg -nostdin -loglevel warning -y -f concat -safe 1 -i "$tmp/join.ffconcat" -i sound/mix.wav \
 -map 0:v -map 1:a -map_metadata -1 -c:v copy -c:a pcm_s24le -video_track_timescale 60000 \
 -metadata title="Gastronomica — Fire and Ice" -metadata artist="Alex Nicholson" \
 -metadata comment="Experimental simulation, procedural visualisation. Original procedural sound. Developed and produced with AI assistance. No food safety assessment." \
 -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -movflags +write_colr "$tmp/assembled.mov"
test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$tmp/assembled.mov")" = 7200
mv "$tmp/assembled.mov" "$dest"
stamp
ls -l "$dest"
