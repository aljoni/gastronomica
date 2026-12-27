#!/bin/bash
# Join at frame 6060, the first frame of the nine-second credit card.
set -euo pipefail
root=$1
cd "$root/build"
for kind in Original Musical; do
    title='Gastronomica — Breath of the Wok'
    base=Breath-of-the-Wok
    credit='Procedural cooking audio.'
    if [[ $kind == Musical ]]; then
        title="$title | Musical Edition"
        base=$base-Musical
        credit='MM3023 Incidental Tune, The Gong Strikes One, Hong Kong Music Miniatures. CC0 composition, project demo recording permission.'
    fi
    dest="$root/deliverables/$kind/$base"
    test -f "$dest.wav" || continue
    for ext in mp4 mov;do
        target="$dest-4K60.mp4"; audio=(-c:a aac -b:a 320k -ar 48000 -ac 2 -movflags +faststart+write_colr)
        if [[ $ext == mov ]];then
            target="$dest-4K60-Master.mov"; audio=(-c:a pcm_s24le -movflags +write_colr)
        fi
        test ! -e "$target"
        probe() { ffprobe -v error -select_streams v -show_entries stream=nb_frames,avg_frame_rate,extradata_hash -show_data_hash sha256 -of csv=p=0 "$1"; }
        body=$(probe "body.$ext")
        tail=$(probe "$kind.$ext")
        echo "$kind $ext $body $tail"
        test "$body" = "60/1,6060,${tail##*,}" || test "$body" = "60/1,6060"
        test "$tail" = "60/1,540,${body##*,}" || test "$tail" = "60/1,540"
        printf "file 'body.%s'\nduration 101\nfile '%s.%s'\n" "$ext" "$kind" "$ext" > "$kind-$ext.ffconcat"
        ffmpeg -v error -xerror -nostdin -n -f concat -safe 1 -auto_convert 0 -i "$kind-$ext.ffconcat" \
          -i "$dest.wav" -map 0:v:0 -map 1:a:0 -map_metadata -1 -c:v copy "${audio[@]}" \
          -metadata title="$title" -metadata artist='Alex Nicholson' \
          -metadata comment="$credit Unvalidated virtual experiment. No food safety assessment. AI assistance from ChatGPT and OpenAI Codex." \
          -video_track_timescale 60000 "$kind-output.$ext"
        test "$(ffprobe -v error -select_streams v -show_entries stream=nb_frames -of csv=p=0 "$kind-output.$ext")" = 6600
        mv "$kind-output.$ext" "$target"
    done
done
