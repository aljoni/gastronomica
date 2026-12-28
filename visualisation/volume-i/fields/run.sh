#!/bin/sh
# Extract and audit the volume-I fine fields in a fresh directory.
set -eu
umask 077
if [ "$#" -ne 2 ]; then
  echo 'Usage: sh run.sh FINE_RESULTS NEW_OUTPUT' >&2
  exit 2
fi
fine=$(cd "$1" && pwd -P)
mkdir "$2"
out=$(cd "$2" && pwd -P)
cd "$(dirname "$0")"
src=${LIPIDS_VII:-../../../research/lipids-vii}
mkdir "$out/tmp"
export TMPDIR="$out/tmp"
c="$out/Classes"
sh "$src/../lipids-vi/compile.sh" "$c"
javac -encoding UTF-8 --release 21 -Xlint:all -Werror -cp "$c" -d "$c" \
  "$src/thermal/EvaporatingFace.java" "$src/thermal/ThermalVII.java" Fields.java
for case_id in step ramp half; do
  java -XX:-UsePerfData -Xmx160m -cp "$c" Fields "$fine/history.csv" \
    "$src/thermal/reference.sha256" "$out" "$case_id" &
  case "$case_id" in
    step) pid_step=$! ;;
    ramp) pid_ramp=$! ;;
    half) pid_half=$! ;;
  esac
done
failed=0
for pid in "$pid_step" "$pid_ramp" "$pid_half"; do
  wait "$pid" || failed=1
done
if [ "$failed" -ne 0 ]; then
  echo 'Incomplete field extraction. Retain partial results for diagnosis.' >&2
  exit 1
fi
python3 -IB check.py "$fine" "$out"
