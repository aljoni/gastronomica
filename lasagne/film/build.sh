#!/bin/bash
# Run with CACHE set to a writable directory outside the checkout.
set -euo pipefail
cd "$(dirname "$0")"
: "${CACHE:?Choose a new build folder}"
mkdir -p "$CACHE"
python3 -B share.py "$CACHE"
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path "$CACHE" \
  "$CACHE/Lab.swift" "$CACHE/Title.swift" Frame.swift Scene.swift Shapes.swift -o "$CACHE/film"
