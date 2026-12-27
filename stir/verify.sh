#!/bin/bash
# Run after record.sh in the same copy. Check input histories, then one factor at a time.
set -euo pipefail
cd "$(dirname "$0")"
states="${STATES:-film/states}"
d=../engine/core/src/main
mkdir -p build "$states/replay" "$states/check"
cmd=(java -Xmx512m -cp "build:$d/resources" org.gastronomica.Study)
run() {
  local food="$1" mode trial
  for mode in still pulse often; do
    trial="$food-$mode"
    "${cmd[@]}" "$states/replay" "$trial" 7 6 1 .20 1 full "$states/$trial-tool.csv"
    for ext in .csv .f32 -depth.f32 -groups.csv -tool.csv; do
      cmp "$states/$trial$ext" "$states/replay/$trial$ext"
    done
    echo "Byte replay verified $trial"
  done
  for trial in "step 7 6 2 .20 1" "depth 7 12 1 .20 1" "plan 9 6 1 .20 1" "motion 7 6 1 .20 2" "weak 7 6 1 .10 1" "strong 7 6 1 .40 1"; do
    read -r key rings levels ref strain speed <<< "$trial"
    for mode in still often; do
      if [[ $mode = still && ( $key = weak || $key = strong || $key = motion ) ]]; then continue; fi
      "${cmd[@]}" "$states/check" "$food-$mode-$key" "$rings" "$levels" "$ref" "$strain" "$speed" summary
    done
  done
}
run egg & pid=$!
run mince
wait "$pid"
echo "Matched controls, replay and sensitivity complete"
