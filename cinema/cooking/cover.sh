#!/bin/bash
set -euo pipefail
mkdir -p cache
sed '/^@main enum Film/,$d' Camera.swift >cache/Reader.swift
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path cache "$LAB"/Sources/{LabBridge,StripView,Geometry}.swift cache/FilmRenderer.swift Titles.swift cache/Reader.swift Thumbnail.swift -o cache/cover
cache/cover "$1"
