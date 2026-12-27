#!/bin/bash
# Use separate scratch buffers even if both movies are rendering.
set -euo pipefail
src="$(cd "$(dirname "$0")" && pwd)"
film="$src/../../film"
export LAB="${LAB:-$(cd "$src/../../../labs/macos" && pwd)}"
out="$1"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/.build.XXXXXXXX")"
cd "$scratch"
mkdir cache
cp "$film"/{adapt.py,Parcels.metal,Coating.metal,Pieces.swift,Reading.swift,Titles.swift,Cue.swift,Finish.metal} .
ln -s "${STATES:-$film/states}" states
python3 -B adapt.py
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path cache cache/{Geometry,FilmRenderer}.swift Reading.swift Pieces.swift Cue.swift Titles.swift "$src/Poster.swift" -o cache/poster
cache/poster "$out"
