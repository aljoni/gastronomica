#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
d=../engine/core/src/main
mkdir -p build
javac --source-path "$d"/java -encoding UTF-8 --release 21 -Xlint:all -Werror -d build "$d"/java/org/gastronomica/*.java Trial.java
if [[ $# == 0 ]]; then
 set -- control:32:40:0.25:4:1:0.5:1 split:32:40:0.25:-18:1:0.5:1 mild:32:40:0.25:-5:1:0.5:0 deep:32:40:0.25:-35:1:0.5:0 insulated:32:40:0.25:-18:0:0.5:0 fixed:32:40:0.25:-18:1:0:0 coarse:16:20:0.25:-18:1:0.5:0 fine:48:60:0.25:-18:1:0.5:0 halfstep:32:40:0.125:-18:1:0.5:0 xfine:64:40:0.25:-18:1:0.5:0 zfine:32:80:0.25:-18:1:0.5:0
fi
java -Xmx512m -cp "build:$d/resources" org.gastronomica.Trial "${STATES:-film/states}" "$@"
