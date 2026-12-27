#!/bin/bash
# Use the shared Lab sources, without modifying them or the installed app.
set -euo pipefail
if [[ $# != 4 ]]; then
  printf '%s\n' "usage: $0 /path/to/gastronomica/labs/macos edit.csv states bed.wav" >&2
  exit 2
fi
here="$(cd "$(dirname "$0")" && pwd)"
src="$1/Sources"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/gastronomica-audio.XXXXXXXX")"
trap 'rm -rf -- "$scratch"' EXIT
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O \
  -module-cache-path "$scratch/cache" \
  "$src"/{LabBridge,StripView,FryingAudio,Geometry,Renderer}.swift \
  "$here/FilmSound.swift" -o "$scratch/bed"
"$scratch/bed" "$2" "$3" "$4"
