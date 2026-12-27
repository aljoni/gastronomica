#!/bin/bash
# Run from here with EDIT and STATES. Optional CACHE redirects generated sources and module cache.
set -euo pipefail
cd "$(dirname "$0")"
cache=${CACHE:-cache}
mkdir -p "$cache"
python3 -B SceneLab.py "$cache"
extras=()
if [[ ${NO_TITLES:-0} != 1 ]]; then
  [[ -s Titles.swift ]] || { echo 'Missing Titles.swift. For bare shader checks only, set NO_TITLES=1.' >&2; exit 1; }
  extras=(-D TITLES Titles.swift)
fi
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path "$cache" \
  "$cache/Lab.swift" Scene*.swift Cue.swift ${extras[@]+"${extras[@]}"} -o "$cache/film"
