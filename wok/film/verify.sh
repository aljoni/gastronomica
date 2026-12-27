#!/bin/bash
set -euo pipefail
root=$1
kind=$2
mode=$3
cd "$(dirname "$0")/../../stir"
case "$kind" in
    Musical) base=Breath-of-the-Wok-Musical;;
    Original) base=Breath-of-the-Wok;;
    *) exit 2;;
esac
dest="$root/deliverables/$kind/$base"
qa="$root/verification/$kind"
mkdir -p "$qa"
master="$dest-4K60-Master.mov"
delivery="$dest-4K60.mp4"
case "$mode" in
    seek) "$root/build/Seek" "$root/build/edit.csv" "$qa/native" "$master" "$delivery";;
    play-master) "$root/build/Player" "$master" 110;;
    play-mp4) "$root/build/Player" "$delivery" 110;;
    master) "$PY" -B film/sound/check_av.py "$dest.wav" "$master" "$qa";;
    mp4) "$PY" -B film/sound/check_av.py "$dest.wav" "$delivery" "$qa";;
    *) exit 2;;
esac >"$qa/$mode.txt" 2>&1 || { tail -c 700 "$qa/$mode.txt"; exit 1; }
echo "$kind $mode passed"
