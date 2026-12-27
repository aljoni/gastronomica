#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export LAB="${LAB:-$(cd ../../labs/macos && pwd)}"
mkdir -p cache
python3 -B adapt.py
swift=(xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path cache)
"${swift[@]}" cache/{Geometry,FilmRenderer}.swift Reading.swift Pieces.swift Cue.swift Titles.swift Camera.swift -o cache/film
