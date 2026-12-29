#!/bin/sh
set -eu
cd "$(dirname "$0")"
python3 -IB compare.py --check
