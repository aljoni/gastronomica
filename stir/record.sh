#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
d=../engine/core/src/main
mkdir -p build
javac --source-path "$d"/java -encoding UTF-8 --release 21 -Xlint:all -Werror -d build "$d"/java/org/gastronomica/*.java Study.java
if [ $# -gt 0 ]; then exec java -Xmx512m -cp "build:$d/resources" org.gastronomica.Study "$@"; fi
out="${STATES:-film/states}"
for mode in often pulse still; do
  for food in egg mince; do
    java -Xmx512m -cp "build:$d/resources" org.gastronomica.Study "$out" "$food-$mode" 7 6 1 .20 1 full &
    jobspec=$!
    if [ "$food" = egg ]; then other=$jobspec; fi
  done
  wait "$other"
  wait "$jobspec"
done
