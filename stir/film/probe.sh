#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export LAB="${LAB:-$(cd ../../labs/macos && pwd)}"
mkdir -p cache
python3 -B adapt.py
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path cache cache/{Geometry,FilmRenderer}.swift Reading.swift Pieces.swift Probe.swift -o cache/probe
cache/probe "${1:-cache/probes}"
