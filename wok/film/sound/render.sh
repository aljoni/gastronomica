#!/bin/bash
set -euo pipefail
python3 -B "$(dirname "$0")/finish.py" "$@"
