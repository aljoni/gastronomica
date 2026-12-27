#!/bin/bash
# Assemble complete, checked segments. Video is copied directly. Render music-free independently.
set -euo pipefail
cd "$1"
kind=$2
case "$kind" in
    original) stem=Kitchen; suffix=''; credit='Cooking audio only.';;
    musical) stem=Scored; suffix='-Musical'; credit='Scarlatti K.466 and K.87, Membeth. Boccherini G.275, Rafael Krux. CC0 1.0.';;
    *) exit 2;;
esac
for f in mp4 mov; do
    if [[ $# -gt 2 && "$3" != "$f" ]]; then continue; fi
    out="$kind/The-Art-of-Lasagne$suffix-4K60.$f"
    test ! -e "$out" || { echo "Already present. Check separately: $out"; continue; }
    list="list-$kind-$f.ffconcat"
    : > "$list"
    first=''
    for i in $(seq 0 22); do
        group="segments/$(printf "%02d" "$i")"
        if [[ "$kind" == musical && $i == 22 ]]; then group=scored-tail; fi
        name="$group/shot.$f"
        test -f "$group/SHA256SUMS"
        hash=$(ffprobe -v error -select_streams v -show_entries stream=extradata_hash -show_data_hash sha256 -of csv=p=0 "$name")
        if [[ $i == 0 ]];then first="$hash";fi
        test "$hash" = "$first"
        seconds=40
        if [[ $i == 22 ]];then seconds=20;fi
        printf "file '%s'\nduration %d\n" "$name" "$seconds" >> "$list"
    done
    target="$kind/assembling-$$.$f"
    if [[ "$f" == mp4 ]]; then
        audio=(-c:a aac -b:a 320k -ar 48000 -ac 2 -movflags +faststart+write_colr)
    else
        audio=(-c:a pcm_s24le -movflags +write_colr)
    fi
    ffmpeg -v error -xerror -nostdin -n -f concat -safe 1 -auto_convert 0 -i "$list" \
          -i "$kind/$stem.wav" -map 0:v:0 -map 1:a:0 -map_metadata -1 -c:v copy "${audio[@]}" \
          -metadata title='Gastronomica — The Art of Lasagne' -metadata artist='Alex Nicholson' \
          -metadata comment="$credit Illustrative sound. Experimental study. No food safety assessment. Developed with substantial AI assistance from OpenAI Codex and ChatGPT." \
          -video_track_timescale 60000 "$target"
    test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$target")" = 54000
    mv "$target" "$out"
done
