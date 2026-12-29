#!/bin/sh
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
shift
export TMPDIR="$out"
cd "$(dirname "$0")"
"${CXX:-c++}" -std=c++17 -O3 -ffp-contract=off -Wall -Wextra -Werror ../../lipids-ix/adaptive/Conveyor.cpp -o "$out/Conveyor"
python3 -IB search.py "$out" "$@"
