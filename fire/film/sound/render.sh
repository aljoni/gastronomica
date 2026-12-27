#!/bin/bash
# From fire/film, bash sound/render.sh. No audio device or network required.
set -euo pipefail
python3 -B "$(dirname "$0")/finish.py" "$@"
