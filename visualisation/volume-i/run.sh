#!/bin/sh
# One job per invocation. All scientific output lives under the chosen directory.
set -eu
if [ "$#" -ne 2 ]; then echo 'Usage: sh run.sh JOB ABSOLUTE_OUTPUT' >&2; exit 2; fi
case "$2" in /*) ;; *) echo 'Choose an absolute output root' >&2; exit 2 ;; esac
work=$2
cd "$(dirname "$0")"
P=${PYTHON:-python3}
B=${BLENDER:-blender}
# Paths to custom executables must be absolute, or commands on PATH.
export PYTHON="$P" PYTHONDONTWRITEBYTECODE=1
mkdir -p "$work/tmp" "$work/raw"
export TMPDIR="$work/tmp" XDG_CACHE_HOME="$work/tmp" BLENDER_USER_CONFIG="$work/tmp/prefs" BLENDER_USER_SCRIPTS="$work/tmp/scripts"
case "$1" in
  columns) sh ../../research/lipids-vii/columns.sh "$work/columns" ;;
  butter-data) sh ../../research/lipids/run.sh "$work/butter" ;;
  fine) sh ../../research/lipids-vii/thermal/run.sh "$work/fine" fine ;;
  fields) sh fields/run.sh "$work/fine" "$work/fields" ;;
  audit)
    "$P" -IB geometry.py "$work/fields"
    "$P" -B audit.py "$work" ;;
  tracer)
    "$P" -IB tracer/extract.py "$work/traces"
    "$P" -IB tracer/render.py "$work/traces" "$work/raw/tracer.png"
    "$P" -IB tracer/verify.py "$work/traces" "$work/raw/tracer.png" ;;
  contact)
    "$P" -IB contact/atlas.py "$work/raw/contact.png" --width 6144 --table "$work/sweep.csv"
    "$P" -IB contact/atlas.py "$work/raw/control.png" --true-scale ;;
  histories) "$P" -IB histories/render.py "$work/fields" "$work/raw/histories.png" ;;
  heat|graph|column|surface|half|butter)
    w=3840
    s=48
    if [ "$1" = heat ]; then w=6144; s=56; fi
    if [ "$1" = graph ]; then s=56; fi
    test ! -e "$work/raw/$1.png" || { echo "Existing $1 result" >&2; exit 2; }
    "$B" -b -t 6 -noaudio --factory-startup --python-exit-code 1 -P studio.py -- "$1" "$work" "$work/$1.pending.png" --device "${DEVICE:-CPU}" --width "$w" --spp "$s"
    mv "$work/$1.pending.png" "$work/raw/$1.png" ;;
  plates)
    "$P" -B edition.py "$work/raw"
    "$P" -B prints.py "$work/raw" "$work/prints" "$work/previews" ;;
  orbit)
    (cd contact/film && bash make.sh "$work/Orbit.mov" "$work/render")
    "$P" -IB contact/film/verify.py "$work/Orbit.mov" ;;
  master)
    "$P" -IB film.py "$work/Orbit.mov" "$work/Beneath-the-Surface.mov"
    "$P" -IB contact/film/verify.py "$work/Beneath-the-Surface.mov" ;;
  movie)
    mkdir -p "$work/prints"
    "$P" -IB film.py --encode "$work/Beneath-the-Surface.mov" "$work/prints/Beneath-the-Surface.mp4"
    "$P" -IB contact/film/verify.py "$work/prints/Beneath-the-Surface.mp4" ;;
  *) echo 'Unknown job. See README.md.' >&2; exit 2 ;;
esac
