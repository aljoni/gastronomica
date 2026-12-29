#!/bin/sh
set -eu
umask 077
[ "$#" = 1 ] || { echo "usage: sh run.sh NEW_DIRECTORY" >&2; exit 2; }
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
mkdir "$out"
export TMPDIR="$out"
cd "$(dirname "$0")"
"${CXX:-c++}" -std=c++17 -O3 -ffp-contract=off -Wall -Wextra -Werror Pulse.cpp -o "$out/Pulse"
python3 -IB audit.py "$out"
python3 -IB inspect_pulse.py "$out"
