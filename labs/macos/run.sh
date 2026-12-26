#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
app="build/Gastronomica Lab.app"
if [[ ! -x "$app/Contents/MacOS/Lab" ]]; then ./build.sh; fi
exec "$app/Contents/MacOS/Lab" "$@"
