#!/bin/bash
# In stir/film, bash sound/render.sh mince [optional-film-directory]
set -euo pipefail
python3 -B "$(dirname "$0")/finish.py" "$@"
