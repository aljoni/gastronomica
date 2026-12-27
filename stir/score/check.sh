#!/bin/bash
# Run from stir. Use a fresh workspace for a new edition.
set -euo pipefail
name=$1
workspace=$2
dest=$3
mode=$4
test -n "$PY"
qa="$workspace/qa-$name"
cd "$(dirname "$0")/.."
case $name in
  mince) title=Breaking-Apart; duration=120;;
  egg) title=The-Art-of-Scrambling; duration=112;;
  *) exit 2;;
esac
prefix="$dest/$title-Musical-4K60"
master="$prefix-Master.mov"
delivery="$prefix.mp4"
case $mode in
  play-master) video="$master";;
  play-mp4) video="$delivery";;
  decode-master) video="$master";;
  decode-mp4) video="$delivery";;
  native) video="$delivery";;
  *) exit 2;;
esac
test -s "$video"
case $mode in
  play-*) "$workspace/studio/cache/play" "$video" "$duration";;
  native) film/cache/seek "$workspace/studio/edit-$name.csv" "$qa/native" "$master" "$delivery";;
  decode-*) "$PY" -B film/sound/check_av.py "$workspace/mix/$name.wav" "$video" "$qa";;
esac >"$qa/$mode.txt" 2>&1 || { tail -c 700 "$qa/$mode.txt"; exit 1; }
echo "$title $mode passed"
