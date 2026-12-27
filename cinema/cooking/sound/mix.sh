#!/bin/bash
# The recording remains at its original speed. No alternate music is fetched.
set -euo pipefail
if [[ $# != 3 ]]; then
  printf '%s\n' "usage: $0 /local/path/Gymnopedie_No._1..ogg bed.wav mix.wav" >&2
  exit 2
fi
test "$(shasum -a 256 "$1" | cut -c1-64)" = 13e4e03797169392166b9f11d9bf9c421c022b48ad87d9b10bd441ce068502da || {
  echo "The supplied Ogg differs from the documented recording." >&2
  exit 1
}
test "$(ffprobe -v error -select_streams a:0 -show_entries stream=duration_ts -of csv=p=0 "$2")" = 9830400
ffmpeg -nostdin -n -loglevel error -i "$1" -i "$2" \
  -filter_complex '[0:a]aresample=48000:filter_size=64:cutoff=0.97:osf=fltp,apad=whole_len=9830400[p];[p][1:a]amix=inputs=2:normalize=0:duration=first,volume=-1.5dB[m]' \
  -map '[m]' -map_metadata -1 -c:a pcm_s24le -ar 48000 -ac 2 "$3"
test "$(ffprobe -v error -select_streams a:0 -show_entries stream=duration_ts -of csv=p=0 "$3")" = 9830400
