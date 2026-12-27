#!/bin/bash
set -eu
cd "$(dirname "$0")"
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path cache cache/{Geometry,FilmRenderer}.swift Reading.swift Titles.swift Cover.swift -o cache/cover
cache/cover "${1:?provide a JPEG path}" 0 0.44 211 36 full natural
