#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
source ./build.sh
res="$APP/Contents/Resources"
if [[ ! -x "$res/runtime/bin/java" ]]; then ./build.sh; fi
cmp Shaders/Kitchen.metal "$res/Kitchen.metal" || { echo "Rebuild with ./build.sh first."; exit 1; }
"${SWIFT[@]}" Sources/{Geometry,Renderer,StripView,LabBridge}.swift Tests/RenderTests.swift -o build/render-tests
build/render-tests "$res/runtime/bin/java" "$res/engine.jar:$res/$CORE" "$PWD/build/frames"
./run.sh --gallery "$PWD/build/gallery"
